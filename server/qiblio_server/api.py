"""Mobile API v1 (JSON). Only published content is ever returned. Personal worship data
is accepted only through the authenticated, encrypted /sync endpoint; anonymous daily
totals are accepted only from devices whose user opted in (enforced in the app)."""
from __future__ import annotations

import hashlib
import hmac
import json
import os
import re
from datetime import date
from functools import wraps
from typing import Any, Callable, Optional

import requests
from flask import Blueprint, Response, current_app, g, jsonify, request, send_file
from pydantic import BaseModel, Field, ValidationError, field_validator

from . import access, db, security
from .content import api_item
from .services import (ServiceError, interpret_subscription, play_acknowledge, play_get_subscription, qf_verse_words,
                       reverify_purchase)

bp = Blueprint("api", __name__, url_prefix="/api/v1")

EMAIL = re.compile(r"^[^@\s]{1,64}@[^@\s]{1,190}\.[^@\s]{2,24}$")
MAX_SYNC_BYTES = 1_000_000

DEFAULT_FEATURES = {"mosque_map": True, "word_meanings": True, "education": True, "quiz": True,
                    "account_sync": True, "announcements": True}
DEFAULT_PREMIUM_FEATURES = ["cloud_sync", "advanced_stats", "multi_hatim", "word_meanings"]
DEFAULT_PRODUCTS = [{"id": "qiblio_premium_monthly", "period": "P1M"}, {"id": "qiblio_premium_yearly", "period": "P1Y"}]
DEFAULT_ZAKAT = {"nisab_gold_grams": 80.18, "nisab_silver_grams": 561.0, "basis": "gold",
                 "source": "Diyanet İşleri Başkanlığı, Din İşleri Yüksek Kurulu (20 miskal altın = 80,18 g; "
                           "200 dirhem gümüş = 561 g)"}


def error(code: str, message: str, status: int) -> tuple[Response, int]:
    return jsonify({"error": code, "message": message}), status


@bp.errorhandler(ServiceError)
def _service_error(exc: ServiceError):
    return error(exc.code, exc.message, exc.status)


@bp.before_request
def _api_rate_limit():
    if security.rate_limited("api:ip", 120, 60):
        return error("rate_limited", "Çok fazla istek. Lütfen biraz sonra tekrar deneyin.", 429)
    return None


def parse(model: type[BaseModel]) -> Any:
    # model_validate rejects a missing/non-object body with a ValidationError as well.
    return model.model_validate(request.get_json(silent=True))


@bp.errorhandler(ValidationError)
def _validation_error(exc: ValidationError):
    return error("invalid_request", "İstek verisi geçersiz.", 400)


def app_user_required(view: Callable) -> Callable:
    @wraps(view)
    def wrapped(*args: Any, **kwargs: Any):
        header = request.headers.get("Authorization", "")
        if not header.startswith("Bearer "):
            return error("unauthorized", "Oturum gerekli.", 401)
        row = db.one(
            "SELECT t.token_hash, t.expires_at, t.last_used_at, u.* FROM app_tokens t JOIN app_users u ON u.id = t.user_id "
            "WHERE t.token_hash = ?", (security.token_hash(header[7:].strip()),))
        if row is None or row["expires_at"] < db.now() or not row["is_active"]:
            return error("unauthorized", "Oturum geçersiz veya süresi dolmuş.", 401)
        if (row["last_used_at"] or 0) < db.now() - 3600:
            db.execute("UPDATE app_tokens SET last_used_at = ? WHERE token_hash = ?", (db.now(), row["token_hash"]))
        g.app_user = row
        return view(*args, **kwargs)

    return wrapped


# ----------------------------------------------------------------- public: config & content
@bp.get("/config")
def config():
    cfg = current_app.config["QIBLIO"]
    premium_enabled = bool(db.get_setting("premium_enabled", False))
    adhans = db.query("SELECT * FROM adhans WHERE status='published' ORDER BY id")
    return jsonify({
        "server_time": db.now(),
        "maintenance": db.get_setting("maintenance", {"active": False, "message": ""}),
        "features": {**DEFAULT_FEATURES, **db.get_setting("features", {})},
        "premium": {
            "enabled": premium_enabled and cfg.play_configured,
            "products": db.get_setting("premium_products", DEFAULT_PRODUCTS),
            "features": db.get_setting("premium_features", DEFAULT_PREMIUM_FEATURES),
            "verification_available": cfg.play_configured,
        },
        "word_meanings_available": cfg.qf_configured,
        "zakat": db.get_setting("zakat", DEFAULT_ZAKAT),
        "fitre": db.get_setting("fitre", None),
        "hijri_corrections": [
            {"region": r["region"], "year": r["hijri_year"], "month": r["hijri_month"], "start": r["gregorian_start"],
             "source": r["source"]}
            for r in db.query("SELECT * FROM hijri_corrections ORDER BY region, hijri_year, hijri_month")
        ],
        "prayer_rules": [
            {"country": r["country"], "city": r["city"], "method": r["method"], "asr": r["asr"],
             "offsets": json.loads(r["offsets_json"]), "note": r["note"]}
            for r in db.query("SELECT * FROM prayer_rules WHERE enabled = 1 ORDER BY country, city")
        ],
        "languages": [dict(r) for r in db.query(
            "SELECT code, name, native_name, rtl FROM languages WHERE enabled = 1 ORDER BY sort, code")],
        "adhans": [{
            "id": a["id"], "title": a["title"], "reciter": a["reciter"], "license": a["license"],
            "attribution": a["attribution"], "source_url": a["source_url"], "duration_sec": a["duration_sec"],
            "sha256": a["sha256"], "size": a["size"],
            "url": a["external_url"] or (f"/api/v1/adhans/{a['id']}/file" if a["filename"] else None),
        } for a in adhans],
        "content_version": db.scalar(
            "SELECT COALESCE(MAX(updated_at), 0) FROM content_items WHERE published_at IS NOT NULL") or 0,
    })


@bp.get("/content")
def content():
    try:
        since = max(0, int(request.args.get("since", "0")))
    except ValueError:
        return error("invalid_request", "since bir sayı olmalı.", 400)
    langs = [x for x in request.args.get("langs", "").split(",") if re.fullmatch(r"[a-z]{2,3}", x)]
    types = [x for x in request.args.get("types", "").split(",") if re.fullmatch(r"[a-z_]{2,20}", x)]
    sql = ("SELECT * FROM content_items WHERE published_snapshot IS NOT NULL AND deleted_at IS NULL "
           "AND published_at > ?")
    params: list[Any] = [since]
    if langs:
        sql += " AND lang IN (%s)" % ",".join("?" * len(langs))
        params += langs
    if types:
        sql += " AND type IN (%s)" % ",".join("?" * len(types))
        params += types
    rows = db.query(sql + " ORDER BY published_at LIMIT 2000", params)
    removed = [r["id"] for r in db.query(
        "SELECT id FROM content_items WHERE published_at IS NOT NULL AND updated_at > ? AND "
        "(published_snapshot IS NULL OR deleted_at IS NOT NULL)", (since,))]
    newest = max([since] + [r["published_at"] for r in rows])
    body = {"items": [api_item(r) for r in rows], "removed": removed, "next_since": newest,
            "complete": len(rows) < 2000, "server_time": db.now()}
    fingerprint = f"{since}:{newest}:{[r['id'] for r in rows]}:{removed}"
    etag = '"' + hashlib.sha256(fingerprint.encode()).hexdigest()[:32] + '"'
    if request.headers.get("If-None-Match") == etag:
        return Response(status=304)
    resp = jsonify(body)
    resp.headers["ETag"] = etag
    return resp


@bp.get("/announcements")
def announcements():
    lang = request.args.get("lang", "")
    now = db.now()
    rows = db.query(
        "SELECT id, lang, title, body, link, starts_at, ends_at, notify, updated_at FROM announcements "
        "WHERE status='published' AND (starts_at IS NULL OR starts_at <= ?) AND (ends_at IS NULL OR ends_at >= ?) "
        "AND (? = '' OR lang = ? OR lang = 'all') ORDER BY COALESCE(starts_at, created_at) DESC LIMIT 50",
        (now, now, lang, lang))
    return jsonify({"items": [dict(r) for r in rows], "server_time": now})


@bp.get("/adhans/<int:adhan_id>/file")
def adhan_file(adhan_id: int):
    row = db.one("SELECT * FROM adhans WHERE id = ? AND status='published' AND filename IS NOT NULL", (adhan_id,))
    if row is None:
        return error("not_found", "Bulunamadı.", 404)
    path = os.path.join(current_app.config["QIBLIO"].upload_dir, row["filename"])
    if not os.path.isfile(path):
        return error("not_found", "Dosya bulunamadı.", 404)
    return send_file(path, mimetype=row["mime"], conditional=True, max_age=86400)


# ----------------------------------------------------------------- accounts
class Credentials(BaseModel):
    email: str = Field(max_length=254)
    password: str = Field(min_length=1, max_length=256)
    display_name: Optional[str] = Field(default=None, max_length=80)
    device: Optional[str] = Field(default=None, max_length=80)

    @field_validator("email")
    @classmethod
    def _email(cls, v: str) -> str:
        v = v.strip().lower()
        if not EMAIL.match(v):
            raise ValueError("email")
        return v


def _issue_token(user_id: int, device: Optional[str]) -> dict:
    token = security.new_token()
    expires = db.now() + current_app.config["QIBLIO"].app_token_days * 86400
    db.execute("INSERT INTO app_tokens(token_hash, user_id, device, created_at, expires_at, last_used_at) "
               "VALUES(?,?,?,?,?,?)", (security.token_hash(token), user_id, device, db.now(), expires, db.now()))
    return {"token": token, "expires_at": expires}


@bp.post("/auth/register")
def register():
    if security.rate_limited("register:ip", 5, 3600):
        return error("rate_limited", "Çok fazla kayıt denemesi.", 429)
    body = parse(Credentials)
    problems = security.password_problems(body.password, 8)
    if problems:
        return error("weak_password", " ".join(problems), 400)
    if db.one("SELECT 1 FROM app_users WHERE email = ?", (body.email,)):
        return error("email_taken", "Bu e-posta ile kayıtlı bir hesap var.", 409)
    cur = db.execute("INSERT INTO app_users(email, password_hash, display_name, created_at, last_login_at) "
                     "VALUES(?,?,?,?,?)", (body.email, security.hash_password(body.password),
                                           (body.display_name or "").strip() or None, db.now(), db.now()))
    return jsonify({"user": {"id": cur.lastrowid, "email": body.email}, **_issue_token(cur.lastrowid, body.device)}), 201


@bp.post("/auth/login")
def login():
    if security.rate_limited("applogin:ip", 10, 60):
        return error("rate_limited", "Çok fazla giriş denemesi.", 429)
    body = parse(Credentials)
    user = db.one("SELECT * FROM app_users WHERE email = ?", (body.email,))
    if user is None:
        security.burn_password_check(body.password)
        return error("invalid_credentials", "E-posta veya şifre hatalı.", 401)
    if user["locked_until"] and user["locked_until"] > db.now():
        return error("locked", "Çok fazla hatalı deneme. 15 dakika sonra tekrar deneyin.", 423)
    if not security.verify_password(body.password, user["password_hash"]):
        fails = user["failed_logins"] + 1
        db.execute("UPDATE app_users SET failed_logins = ?, locked_until = ? WHERE id = ?",
                   (0 if fails >= 10 else fails, db.now() + 900 if fails >= 10 else None, user["id"]))
        return error("invalid_credentials", "E-posta veya şifre hatalı.", 401)
    if not user["is_active"]:
        return error("disabled", "Bu hesap devre dışı bırakılmış.", 403)
    db.execute("UPDATE app_users SET failed_logins = 0, locked_until = NULL, last_login_at = ? WHERE id = ?",
               (db.now(), user["id"]))
    return jsonify({"user": {"id": user["id"], "email": user["email"]}, **_issue_token(user["id"], body.device)})


@bp.post("/auth/logout")
@app_user_required
def logout():
    db.execute("DELETE FROM app_tokens WHERE token_hash = ?", (g.app_user["token_hash"],))
    return jsonify({"ok": True})


class PasswordOnly(BaseModel):
    password: str = Field(min_length=1, max_length=256)


@bp.post("/auth/delete")
@app_user_required
def delete_account():
    body = parse(PasswordOnly)
    if not security.verify_password(body.password, g.app_user["password_hash"]):
        return error("invalid_credentials", "Şifre hatalı.", 401)
    with db.transaction():
        db.execute("UPDATE purchases SET user_id = NULL WHERE user_id = ?", (g.app_user["id"],))
        db.execute("DELETE FROM app_users WHERE id = ?", (g.app_user["id"],))  # tokens & sync data cascade
    return jsonify({"ok": True})


RENEWAL_CHECK_SECONDS = 3600        # expired but auto-renewing: has Google Play renewed it?
ACTIVE_CHECK_SECONDS = 86400        # still active: refunded, revoked or paused in the meantime?


def _refresh_subscriptions(user_id: int) -> None:
    """Keeps stored subscription states current without Play real-time developer notifications.

    Google Play renews (and can revoke or refund) subscriptions without telling the app, so when the app asks for
    the premium state, expired auto-renewing purchases are re-checked at most once an hour and active ones at most
    once a day. Failures keep the stored state and are retried later."""
    cfg = current_app.config["QIBLIO"]
    if not cfg.play_configured:
        return
    now = db.now()
    rows = db.query(
        "SELECT * FROM purchases WHERE user_id = ? AND state != 'TEST_PURCHASE_REJECTED' AND ("
        " (auto_renewing = 1 AND expires_at IS NOT NULL AND expires_at <= ? AND COALESCE(last_verified_at, 0) < ?)"
        " OR (state IN ('SUBSCRIPTION_STATE_ACTIVE','SUBSCRIPTION_STATE_IN_GRACE_PERIOD','SUBSCRIPTION_STATE_CANCELED')"
        "     AND (expires_at IS NULL OR expires_at > ?) AND COALESCE(last_verified_at, 0) < ?))",
        (user_id, now, now - RENEWAL_CHECK_SECONDS, now, now - ACTIVE_CHECK_SECONDS))
    for row in rows:
        try:
            reverify_purchase(cfg, row)
        except (ServiceError, requests.RequestException) as exc:
            db.execute("UPDATE purchases SET last_verified_at = ? WHERE id = ?", (now, row["id"]))
            current_app.logger.warning("Abonelik yenileme denetimi başarısız (purchase#%s): %s", row["id"], exc)


def _entitlement(user_id: int) -> dict:
    _refresh_subscriptions(user_id)
    now = db.now()
    purchase = db.one(
        "SELECT * FROM purchases WHERE user_id = ? AND state IN ('SUBSCRIPTION_STATE_ACTIVE',"
        "'SUBSCRIPTION_STATE_IN_GRACE_PERIOD','SUBSCRIPTION_STATE_CANCELED') AND (expires_at IS NULL OR expires_at > ?) "
        "ORDER BY expires_at DESC LIMIT 1", (user_id, now))
    grant = db.one("SELECT * FROM entitlement_grants WHERE user_id = ? AND revoked_at IS NULL AND "
                   "(expires_at IS NULL OR expires_at > ?) ORDER BY id DESC LIMIT 1", (user_id, now))
    if purchase is not None:
        return {"premium": True, "source": "google_play", "product_id": purchase["product_id"],
                "expires_at": purchase["expires_at"], "auto_renewing": bool(purchase["auto_renewing"]),
                "state": purchase["state"], "is_test": bool(purchase["is_test"])}
    if grant is not None:
        return {"premium": True, "source": "manual_grant", "product_id": None, "expires_at": grant["expires_at"],
                "auto_renewing": False, "state": "MANUAL_GRANT", "is_test": False}
    return {"premium": False, "source": None, "product_id": None, "expires_at": None, "auto_renewing": False,
            "state": None, "is_test": False}


@bp.get("/me")
@app_user_required
def me():
    u = g.app_user
    history = [dict(r) for r in db.query(
        "SELECT product_id, state, is_test, expires_at, auto_renewing, created_at, last_verified_at FROM purchases "
        "WHERE user_id = ? ORDER BY created_at DESC LIMIT 20", (u["id"],))]
    return jsonify({"id": u["id"], "email": u["email"], "display_name": u["display_name"],
                    "created_at": u["created_at"], "last_sync_at": u["last_sync_at"],
                    "entitlement": _entitlement(u["id"]), "purchases": history})


# ----------------------------------------------------------------- sync (encrypted at rest)
class SyncPut(BaseModel):
    base_version: int = Field(ge=0)
    payload: dict


@bp.get("/sync")
@app_user_required
def sync_get():
    row = db.one("SELECT * FROM sync_data WHERE user_id = ?", (g.app_user["id"],))
    if row is None:
        return jsonify({"version": 0, "payload": None, "updated_at": None})
    return jsonify({"version": row["version"], "updated_at": row["updated_at"],
                    "payload": json.loads(security.decrypt(row["payload_enc"]).decode("utf-8"))})


@bp.put("/sync")
@app_user_required
def sync_put():
    if request.content_length and request.content_length > MAX_SYNC_BYTES:
        return error("too_large", "Yedek verisi çok büyük.", 413)
    body = parse(SyncPut)
    raw = json.dumps(body.payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    if len(raw) > MAX_SYNC_BYTES:
        return error("too_large", "Yedek verisi çok büyük.", 413)
    uid = g.app_user["id"]
    with db.transaction():
        row = db.one("SELECT version FROM sync_data WHERE user_id = ?", (uid,))
        current = row["version"] if row else 0
        if body.base_version != current:
            return error("conflict", f"Sunucudaki sürüm farklı ({current}). Önce indirip birleştirin.", 409)
        db.execute(
            "INSERT INTO sync_data(user_id, version, payload_enc, size, updated_at) VALUES(?,?,?,?,?) "
            "ON CONFLICT(user_id) DO UPDATE SET version=excluded.version, payload_enc=excluded.payload_enc, "
            "size=excluded.size, updated_at=excluded.updated_at",
            (uid, current + 1, security.encrypt(raw), len(raw), db.now()))
        db.execute("UPDATE app_users SET last_sync_at = ? WHERE id = ?", (db.now(), uid))
    return jsonify({"version": current + 1})


# ----------------------------------------------------------------- purchases
class PurchaseVerify(BaseModel):
    product_id: str = Field(pattern=r"^[a-z0-9_.]{1,100}$")
    purchase_token: str = Field(min_length=10, max_length=4096)


@bp.post("/purchases/verify")
@app_user_required
def verify_purchase():
    if security.rate_limited("verify:ip", 30, 3600):
        return error("rate_limited", "Çok fazla doğrulama isteği.", 429)
    cfg = current_app.config["QIBLIO"]
    body = parse(PurchaseVerify)
    allowed = {p["id"] for p in db.get_setting("premium_products", DEFAULT_PRODUCTS)}
    if body.product_id not in allowed:
        return error("unknown_product", "Bu ürün tanımlı değil.", 400)
    info = interpret_subscription(play_get_subscription(cfg, body.purchase_token), body.product_id)
    test_rejected = info["is_test"] and not cfg.allow_test_purchases
    state = "TEST_PURCHASE_REJECTED" if test_rejected else info["state"]
    th = security.token_hash(body.purchase_token)
    existing = db.one("SELECT * FROM purchases WHERE token_hash = ?", (th,))
    if existing is not None and existing["user_id"] not in (None, g.app_user["id"]):
        return error("token_in_use", "Bu satın alma başka bir hesaba bağlı.", 409)
    if info["entitled"] and not info["acknowledged"] and not test_rejected:
        play_acknowledge(cfg, body.product_id, body.purchase_token)
        info["acknowledged"] = True
    now = db.now()
    db.execute(
        "INSERT INTO purchases(user_id, product_id, token_hash, token_enc, order_id, state, is_test, auto_renewing, "
        "expires_at, acknowledged, raw_json, last_verified_at, created_at, updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
        "ON CONFLICT(token_hash) DO UPDATE SET user_id=excluded.user_id, state=excluded.state, "
        "is_test=excluded.is_test, auto_renewing=excluded.auto_renewing, expires_at=excluded.expires_at, "
        "acknowledged=excluded.acknowledged, order_id=excluded.order_id, last_verified_at=excluded.last_verified_at, "
        "updated_at=excluded.updated_at",
        (g.app_user["id"], body.product_id, th, security.encrypt_text(body.purchase_token), info["order_id"], state,
         int(info["is_test"]), int(info["auto_renewing"]), info["expires_at"], int(info["acknowledged"]),
         json.dumps({k: v for k, v in info.items() if k != "entitled"}), now, now, now))
    if test_rejected:
        return error("test_purchase_rejected", "Test satın alımları bu sunucuda kabul edilmiyor.", 403)
    return jsonify({"entitlement": _entitlement(g.app_user["id"]), "verified": info})


@bp.get("/entitlement")
@app_user_required
def entitlement():
    return jsonify(_entitlement(g.app_user["id"]))


# ----------------------------------------------------------------- Mevlid-i Şerif (premium)
MEVLID_URL_SECONDS = 6 * 3600


def _optional_app_user() -> Optional[Any]:
    header = request.headers.get("Authorization", "")
    if not header.startswith("Bearer "):
        return None
    row = db.one("SELECT u.*, t.expires_at FROM app_tokens t JOIN app_users u ON u.id = t.user_id WHERE t.token_hash = ?",
                 (security.token_hash(header[7:].strip()),))
    if row is None or row["expires_at"] < db.now() or not row["is_active"]:
        return None
    return row


def _premium_system_active() -> bool:
    """Same rule as the app's PremiumGate: when premium is off on this server, nothing is locked."""
    return bool(db.get_setting("premium_enabled", False)) and current_app.config["QIBLIO"].play_configured


def _in_groups(user_id: int, groups: tuple[int, ...]) -> bool:
    marks = ",".join("?" * len(groups))
    return db.scalar(f"SELECT 1 FROM app_user_group_members WHERE user_id = ? AND group_id IN ({marks}) LIMIT 1",
                     (user_id, *groups)) is not None


def _viewer(user: Optional[Any]) -> access.Viewer:
    return access.Viewer(user["id"] if user is not None else None,
                         lambda uid: _entitlement(uid)["premium"], _in_groups)


def _mevlid_access(section: Any, viewer: access.Viewer, policy: access.Policy) -> tuple[bool, Optional[str]]:
    """Access to one section, decided only on the server (see access.py; fails closed)."""
    return access.decide(policy, bool(section["premium"]), _premium_system_active(), viewer)


def _mevlid_allowed(section: Any, user: Optional[Any]) -> bool:
    return _mevlid_access(section, _viewer(user), access.load_policy(db.get_setting))[0]


def _mevlid_signature(section_id: int, expires: int) -> str:
    key = current_app.config["QIBLIO"].secret_key.encode()
    return hmac.new(key, f"mevlid:{section_id}:{expires}".encode(), hashlib.sha256).hexdigest()[:40]


@bp.get("/mevlid")
def mevlid_list():
    """Published sections. Locked sections show only their title: text and audio need a verified subscription."""
    user = _optional_app_user()
    viewer = _viewer(user)
    policy = access.load_policy(db.get_setting)
    sections = []
    for r in db.query("SELECT * FROM mevlid_sections WHERE status='published' ORDER BY sort_order, id"):
        allowed, reason = _mevlid_access(r, viewer, policy)
        sections.append({
            "id": r["id"], "title": r["title"], "premium": bool(r["premium"]), "locked": not allowed,
            "lock_reason": reason,
            "text": r["text"] if allowed else None, "text_source": r["text_source"] if allowed else None,
            "performer": r["performer"], "rights_holder": r["rights_holder"], "license": r["license"],
            "attribution": r["attribution"], "source_url": r["source_url"],
            "has_audio": bool(r["filename"]), "duration_sec": r["duration_sec"],
        })
    return jsonify({"sections": sections, "premium_active": _premium_system_active(),
                    "entitled": _safe_entitled(viewer), "access_mode": policy.mode})


def _safe_entitled(viewer: access.Viewer) -> bool:
    try:
        return viewer.entitled()
    except Exception:  # noqa: BLE001 - informational field only; access itself is decided in access.decide
        return False


@bp.get("/mevlid/<int:section_id>/stream")
def mevlid_stream(section_id: int):
    row = db.one("SELECT * FROM mevlid_sections WHERE id = ? AND status='published' AND filename IS NOT NULL", (section_id,))
    if row is None:
        return error("not_found", "Bulunamadı.", 404)
    user = _optional_app_user()
    allowed, reason = _mevlid_access(row, _viewer(user), access.load_policy(db.get_setting))
    if not allowed:
        if user is None:
            return error("unauthorized", "Bu içerik için giriş yapmanız gerekir.", 401)
        if reason == access.REASON_GROUP:
            return error("group_required", "Bu içerik yalnızca yetkili kullanıcı gruplarına açık.", 403)
        if reason == access.REASON_ERROR:
            return error("access_unavailable", "Erişim şu anda doğrulanamadı; lütfen sonra tekrar deneyin.", 503)
        return error("premium_required", "Bu içerik Premium abonelik gerektirir.", 403)
    expires = db.now() + MEVLID_URL_SECONDS
    sig = _mevlid_signature(section_id, expires)
    return jsonify({"url": f"/api/v1/mevlid/{section_id}/audio?exp={expires}&sig={sig}", "expires_at": expires})


@bp.get("/mevlid/<int:section_id>/audio")
def mevlid_audio(section_id: int):
    try:
        expires = int(request.args.get("exp", "0"))
    except ValueError:
        expires = 0
    sig = request.args.get("sig", "")
    if expires < db.now() or not hmac.compare_digest(sig, _mevlid_signature(section_id, expires)):
        return error("forbidden", "Bağlantının süresi dolmuş veya geçersiz.", 403)
    row = db.one("SELECT * FROM mevlid_sections WHERE id = ? AND status='published' AND filename IS NOT NULL", (section_id,))
    if row is None:
        return error("not_found", "Bulunamadı.", 404)
    path = os.path.join(current_app.config["QIBLIO"].upload_dir, row["filename"])
    if not os.path.isfile(path):
        return error("not_found", "Dosya bulunamadı.", 404)
    return send_file(path, mimetype=row["mime"], conditional=True, max_age=0)


# ----------------------------------------------------------------- feedback & anonymous stats
FEEDBACK_KINDS = ("wish", "idea", "complaint", "bug", "content_error", "other")


class FeedbackIn(BaseModel):
    kind: str = Field(pattern=r"^(wish|idea|complaint|bug|content_error|other)$")
    message: str = Field(min_length=3, max_length=4000)
    contact: Optional[str] = Field(default=None, max_length=200)
    app_version: Optional[str] = Field(default=None, max_length=40)
    lang: Optional[str] = Field(default=None, max_length=10)
    device: Optional[str] = Field(default=None, max_length=120)


@bp.post("/feedback")
def feedback():
    if security.rate_limited("feedback:ip", 5, 3600):
        return error("rate_limited", "Çok fazla geri bildirim gönderildi.", 429)
    body = parse(FeedbackIn)
    db.execute("INSERT INTO feedback(kind, message, contact, app_version, lang, device, created_at) "
               "VALUES(?,?,?,?,?,?,?)", (body.kind, body.message.strip(), body.contact, body.app_version, body.lang,
                                          body.device, db.now()))
    return jsonify({"ok": True}), 201


class DailyStats(BaseModel):
    day: date
    prayers: int = Field(ge=0, le=5)
    dhikr: int = Field(ge=0, le=100_000)
    quran_pages: int = Field(ge=0, le=604)
    goals: int = Field(ge=0, le=50)
    kaza: int = Field(ge=0, le=50)


@bp.post("/stats/daily")
def daily_stats():
    body = parse(DailyStats)
    today = date.today()
    if abs((today - body.day).days) > 2:
        return error("invalid_request", "Tarih geçersiz.", 400)
    # One report per IP per day and UTC day window; the bucket stores only a keyed hash, never the IP or a
    # user id, and is deleted within two days (security.privacy_sweep).
    if security.rate_limited(f"stats:{body.day.isoformat()}:ip", 1, 86400):
        return jsonify({"ok": True, "counted": False})
    db.execute(
        "INSERT INTO stats_daily(day, reports, prayers, dhikr, quran_pages, goals, kaza) VALUES(?,1,?,?,?,?,?) "
        "ON CONFLICT(day) DO UPDATE SET reports=reports+1, prayers=prayers+excluded.prayers, dhikr=dhikr+excluded.dhikr, "
        "quran_pages=quran_pages+excluded.quran_pages, goals=goals+excluded.goals, kaza=kaza+excluded.kaza",
        (body.day.isoformat(), body.prayers, body.dhikr, body.quran_pages, body.goals, body.kaza))
    return jsonify({"ok": True, "counted": True})


# ----------------------------------------------------------------- Quran word meanings (proxy)
@bp.get("/quran/words/<verse_key>")
def quran_words(verse_key: str):
    if security.rate_limited("qf:ip", 60, 60):
        return error("rate_limited", "Çok fazla istek.", 429)
    lang = request.args.get("lang", "en")
    if not re.fullmatch(r"[a-z]{2,3}", lang):
        lang = "en"
    return jsonify(qf_verse_words(current_app.config["QIBLIO"], verse_key, lang))
