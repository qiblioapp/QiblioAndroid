"""Security primitives: password hashing, tokens, TOTP (RFC 6238), encryption at rest,
rate limiting, admin sessions, CSRF and HTTP security headers."""
from __future__ import annotations

import base64
import hashlib
import hmac
import re
import secrets
import struct
import time
from dataclasses import dataclass
from typing import Optional
from urllib.parse import quote

from cryptography.fernet import Fernet, InvalidToken
from flask import Flask, Response, abort, current_app, g, request

from . import db

# ---------------------------------------------------------------- passwords (scrypt)
_SCRYPT_N, _SCRYPT_R, _SCRYPT_P = 2 ** 14, 8, 1


def hash_password(password: str) -> str:
    salt = secrets.token_bytes(16)
    digest = hashlib.scrypt(password.encode("utf-8"), salt=salt, n=_SCRYPT_N, r=_SCRYPT_R, p=_SCRYPT_P, dklen=64)
    return "scrypt${}${}${}${}${}".format(
        _SCRYPT_N, _SCRYPT_R, _SCRYPT_P,
        base64.b64encode(salt).decode(), base64.b64encode(digest).decode(),
    )


def verify_password(password: str, stored: str) -> bool:
    try:
        scheme, n, r, p, salt_b64, hash_b64 = stored.split("$")
        if scheme != "scrypt":
            return False
        expected = base64.b64decode(hash_b64)
        digest = hashlib.scrypt(password.encode("utf-8"), salt=base64.b64decode(salt_b64),
                                n=int(n), r=int(r), p=int(p), dklen=len(expected))
        return hmac.compare_digest(digest, expected)
    except (ValueError, TypeError):
        return False


# A fixed dummy hash so that "unknown user" takes as long as "wrong password" (no user enumeration by timing).
_DUMMY_HASH: Optional[str] = None


def burn_password_check(password: str) -> None:
    global _DUMMY_HASH
    if _DUMMY_HASH is None:
        _DUMMY_HASH = hash_password(secrets.token_urlsafe(12))
    verify_password(password, _DUMMY_HASH)


def password_problems(password: str, min_length: int) -> list[str]:
    problems = []
    if len(password) < min_length:
        problems.append(f"Şifre en az {min_length} karakter olmalı.")
    if len(password) > 256:
        problems.append("Şifre en fazla 256 karakter olabilir.")
    if not re.search(r"[A-Za-zÇĞİÖŞÜçğıöşü]", password) or not re.search(r"\d", password):
        problems.append("Şifre en az bir harf ve bir rakam içermeli.")
    return problems


# ---------------------------------------------------------------- tokens & hashing
def new_token() -> str:
    return secrets.token_urlsafe(32)


def token_hash(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


def keyed_hash(value: str) -> str:
    """HMAC with the server secret — used for IP addresses in rate-limit buckets (raw IPs are not stored there)."""
    key = current_app.config["QIBLIO"].secret_key.encode()
    return hmac.new(key, value.encode("utf-8"), hashlib.sha256).hexdigest()[:32]


# ---------------------------------------------------------------- encryption at rest
def _fernet() -> Fernet:
    return Fernet(current_app.config["QIBLIO"].data_key.encode())


def encrypt(data: bytes) -> bytes:
    return _fernet().encrypt(data)


def decrypt(token: bytes) -> bytes:
    try:
        return _fernet().decrypt(token)
    except InvalidToken as exc:  # wrong QIBLIO_DATA_KEY or tampered data
        raise ValueError("Şifreli veri çözülemedi (QIBLIO_DATA_KEY değişmiş olabilir).") from exc


def encrypt_text(text: str) -> str:
    return encrypt(text.encode("utf-8")).decode("ascii")


def decrypt_text(token: str) -> str:
    return decrypt(token.encode("ascii")).decode("utf-8")


# ---------------------------------------------------------------- TOTP (RFC 6238, SHA1, 6 digits, 30 s)
def new_totp_secret() -> str:
    return base64.b32encode(secrets.token_bytes(20)).decode("ascii").rstrip("=")


def _hotp(secret_b32: str, counter: int) -> str:
    padded = secret_b32 + "=" * (-len(secret_b32) % 8)
    key = base64.b32decode(padded.upper())
    digest = hmac.new(key, struct.pack(">Q", counter), hashlib.sha1).digest()
    offset = digest[-1] & 0x0F
    code = (struct.unpack(">I", digest[offset:offset + 4])[0] & 0x7FFFFFFF) % 1_000_000
    return f"{code:06d}"


def totp_now(secret_b32: str, at: Optional[float] = None) -> str:
    return _hotp(secret_b32, int((at if at is not None else time.time()) // 30))


def totp_verify(secret_b32: str, code: str, last_step: int, at: Optional[float] = None) -> Optional[int]:
    """Returns the matched time step (to store, preventing replay) or None."""
    code = re.sub(r"\s", "", code or "")
    if not re.fullmatch(r"\d{6}", code):
        return None
    step = int((at if at is not None else time.time()) // 30)
    for candidate in (step - 1, step, step + 1):
        if candidate > last_step and hmac.compare_digest(_hotp(secret_b32, candidate), code):
            return candidate
    return None


def totp_uri(secret_b32: str, username: str, issuer: str = "Qiblio Admin") -> str:
    return "otpauth://totp/{}:{}?secret={}&issuer={}&digits=6&period=30".format(
        quote(issuer), quote(username), secret_b32, quote(issuer))


# ---------------------------------------------------------------- rate limiting (fixed window, stored in SQLite)
def client_ip() -> str:
    return request.remote_addr or "unknown"


def rate_limited(bucket: str, limit: int, window_seconds: int) -> bool:
    """Counts one hit; returns True when the limit for this window is exceeded."""
    key = f"{bucket}:{keyed_hash(client_ip())}" if ":ip" in bucket else bucket
    now = db.now()
    start = now - (now % window_seconds)
    conn = db.get_db()
    conn.execute(
        "INSERT INTO rate_limits(bucket, window_start, count) VALUES(?,?,1) "
        "ON CONFLICT(bucket) DO UPDATE SET count = CASE WHEN window_start = excluded.window_start "
        "THEN count + 1 ELSE 1 END, window_start = excluded.window_start",
        (key, start),
    )
    row = conn.execute("SELECT count FROM rate_limits WHERE bucket = ?", (key,)).fetchone()
    privacy_sweep()
    return row is not None and row["count"] > limit


RATE_LIMIT_RETENTION_SECONDS = 2 * 86400 - 3600
"""Rate-limit rows hold a keyed hash of the IP address. They are deleted once their window started this long
ago; with the hourly sweep no row outlives the last request that touched it by more than two days (the
privacy policy promises "at most two days"). Every window in use is at most one day long."""

PROCESSED_FEEDBACK_RETENTION_SECONDS = 30 * 86400
"""Feedback marked done or spam is deleted 30 days after it was sent (privacy policy: feedback is kept until it
has been handled). New and in-progress feedback is never deleted automatically."""

_last_sweep = {"at": 0}


def privacy_sweep(force: bool = False) -> dict[str, int]:
    """Deletes what the privacy policy promises not to keep: expired rate-limit rows (keyed IP hashes) and handled
    feedback. Runs at most once an hour per process unless forced. Requests, the container health check and the
    nightly cleanup all call it, so it depends neither on chance nor on the optional cron job."""
    now = db.now()
    if not force and now - _last_sweep["at"] < 3600:
        return {}
    _last_sweep["at"] = now
    conn = db.get_db()
    limits = conn.execute("DELETE FROM rate_limits WHERE window_start < ?",
                          (now - RATE_LIMIT_RETENTION_SECONDS,)).rowcount
    feedback = conn.execute("DELETE FROM feedback WHERE status IN ('done', 'spam') AND created_at < ?",
                            (now - PROCESSED_FEEDBACK_RETENTION_SECONDS,)).rowcount
    return {"rate_limits": limits or 0, "feedback": feedback or 0}


# ---------------------------------------------------------------- admin sessions
ADMIN_COOKIE = "qiblio_admin"
PRELOGIN_COOKIE = "qiblio_prelogin"


@dataclass
class AdminSession:
    id_hash: str
    admin_id: int
    csrf_token: str
    stage: str


def create_admin_session(admin_id: int, stage: str) -> tuple[str, str]:
    raw = new_token()
    csrf = new_token()
    now = db.now()
    db.execute(
        "INSERT INTO admin_sessions(id_hash, admin_id, csrf_token, stage, created_at, last_seen_at, ip, user_agent) "
        "VALUES(?,?,?,?,?,?,?,?)",
        (token_hash(raw), admin_id, csrf, stage, now, now, client_ip(), (request.user_agent.string or "")[:200]),
    )
    return raw, csrf


def load_admin_session() -> Optional[AdminSession]:
    raw = request.cookies.get(ADMIN_COOKIE)
    if not raw:
        return None
    cfg = current_app.config["QIBLIO"]
    row = db.one("SELECT * FROM admin_sessions WHERE id_hash = ?", (token_hash(raw),))
    if row is None:
        return None
    now = db.now()
    idle = cfg.session_idle_minutes * 60 if row["stage"] == "full" else 300
    if now - row["last_seen_at"] > idle or now - row["created_at"] > cfg.session_absolute_hours * 3600:
        db.execute("DELETE FROM admin_sessions WHERE id_hash = ?", (row["id_hash"],))
        return None
    if now - row["last_seen_at"] > 30:
        db.execute("UPDATE admin_sessions SET last_seen_at = ? WHERE id_hash = ?", (now, row["id_hash"]))
    return AdminSession(row["id_hash"], row["admin_id"], row["csrf_token"], row["stage"])


def destroy_admin_session(id_hash: str) -> None:
    db.execute("DELETE FROM admin_sessions WHERE id_hash = ?", (id_hash,))


def set_session_cookie(resp: Response, raw: str) -> None:
    cfg = current_app.config["QIBLIO"]
    resp.set_cookie(ADMIN_COOKIE, raw, httponly=True, secure=cfg.cookie_secure, samesite="Strict", path="/admin")


def clear_session_cookie(resp: Response) -> None:
    resp.delete_cookie(ADMIN_COOKIE, path="/admin")


# ---------------------------------------------------------------- CSRF
def csrf_token() -> str:
    sess: Optional[AdminSession] = g.get("admin_session")
    if sess is not None:
        return sess.csrf_token
    token = g.get("prelogin_token")
    if token is None:
        token = request.cookies.get(PRELOGIN_COOKIE) or new_token()
        g.prelogin_token = token
    return token


def check_csrf() -> None:
    if request.method not in {"POST", "PUT", "PATCH", "DELETE"}:
        return
    sent = request.form.get("csrf_token", "") or request.headers.get("X-CSRF-Token", "")
    sess: Optional[AdminSession] = g.get("admin_session")
    expected = sess.csrf_token if sess is not None else request.cookies.get(PRELOGIN_COOKIE, "")
    if not expected or not sent or not hmac.compare_digest(sent, expected):
        abort(400, description="Güvenlik doğrulaması (CSRF) başarısız. Sayfayı yenileyip tekrar deneyin.")


# ---------------------------------------------------------------- headers
CSP = ("default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; media-src 'self'; "
       "font-src 'self'; connect-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'; "
       "object-src 'none'")


def init_app(app: Flask) -> None:
    @app.after_request
    def _headers(resp: Response) -> Response:
        resp.headers.setdefault("X-Content-Type-Options", "nosniff")
        resp.headers.setdefault("X-Frame-Options", "DENY")
        resp.headers.setdefault("Referrer-Policy", "no-referrer")
        resp.headers.setdefault("Permissions-Policy", "geolocation=(), camera=(), microphone=(), payment=()")
        resp.headers.setdefault("Cross-Origin-Opener-Policy", "same-origin")
        if request.path.startswith("/admin"):
            resp.headers["Content-Security-Policy"] = CSP
            resp.headers["Cache-Control"] = "no-store"
            token = g.get("prelogin_token")
            if token is not None and g.get("admin_session") is None:
                cfg = current_app.config["QIBLIO"]
                resp.set_cookie(PRELOGIN_COOKIE, token, httponly=True, secure=cfg.cookie_secure,
                                samesite="Strict", path="/admin", max_age=3600)
        else:
            resp.headers.setdefault("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")
        if request.is_secure:
            resp.headers.setdefault("Strict-Transport-Security", "max-age=31536000; includeSubDomains")
        return resp
