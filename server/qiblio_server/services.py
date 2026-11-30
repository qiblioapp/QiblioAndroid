"""External services: Google Play Developer API (subscription verification),
Quran Foundation Content API (word-by-word meanings) and SQLite backups."""
from __future__ import annotations

import json
import os
import re
import sqlite3
import time
from datetime import datetime
from typing import Any, Optional

import jwt
import requests

from . import db
from .config import Config

HTTP_TIMEOUT = 15


class ServiceError(Exception):
    def __init__(self, code: str, message: str, status: int = 502):
        super().__init__(message)
        self.code, self.message, self.status = code, message, status


# ======================================================================= Google Play
PLAY_TOKEN_URL = "https://oauth2.googleapis.com/token"
PLAY_SCOPE = "https://www.googleapis.com/auth/androidpublisher"
PLAY_API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"
ENTITLED_STATES = {"SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"}
_play_token: dict[str, Any] = {"value": None, "exp": 0}


def _play_http(method: str, url: str, **kwargs: Any) -> requests.Response:
    """Calls Google Play. A network error is re-raised as ServiceError without its text and without the chained
    exception: the request URL carries the purchase token, which must never reach the logs or the error table."""
    try:
        return getattr(requests, method)(url, timeout=HTTP_TIMEOUT, **kwargs)
    except requests.RequestException as exc:
        raise ServiceError("play_unreachable", f"Google Play'e ulaşılamadı ({type(exc).__name__}).") from None


def _play_access_token(cfg: Config) -> str:
    if _play_token["value"] and _play_token["exp"] - 60 > time.time():
        return _play_token["value"]
    if not cfg.play_configured:
        raise ServiceError("billing_not_configured", "Google Play doğrulaması yapılandırılmamış.", 503)
    with open(cfg.play_service_account_file, encoding="utf-8") as fh:
        account = json.load(fh)
    now = int(time.time())
    assertion = jwt.encode(
        {"iss": account["client_email"], "scope": PLAY_SCOPE, "aud": PLAY_TOKEN_URL, "iat": now, "exp": now + 3600},
        account["private_key"], algorithm="RS256",
    )
    resp = _play_http("post", PLAY_TOKEN_URL, data={
        "grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer", "assertion": assertion})
    if resp.status_code != 200:
        raise ServiceError("play_auth_failed", f"Google kimlik doğrulaması başarısız ({resp.status_code}).")
    body = resp.json()
    _play_token.update(value=body["access_token"], exp=now + int(body.get("expires_in", 3600)))
    return body["access_token"]


def play_get_subscription(cfg: Config, purchase_token: str) -> dict:
    url = f"{PLAY_API}/{cfg.play_package_name}/purchases/subscriptionsv2/tokens/{requests.utils.quote(purchase_token, safe='')}"
    resp = _play_http("get", url, headers={"Authorization": f"Bearer {_play_access_token(cfg)}"})
    if resp.status_code in (400, 404, 410):
        raise ServiceError("invalid_purchase", "Satın alma Google Play tarafından doğrulanamadı.", 400)
    if resp.status_code != 200:
        raise ServiceError("play_error", f"Google Play hatası ({resp.status_code}).")
    return resp.json()


def play_acknowledge(cfg: Config, product_id: str, purchase_token: str) -> None:
    url = (f"{PLAY_API}/{cfg.play_package_name}/purchases/subscriptions/{requests.utils.quote(product_id, safe='')}"
           f"/tokens/{requests.utils.quote(purchase_token, safe='')}:acknowledge")
    resp = _play_http("post", url, json={}, headers={"Authorization": f"Bearer {_play_access_token(cfg)}"})
    if resp.status_code not in (200, 204):
        raise ServiceError("play_ack_failed", f"Satın alma onaylanamadı ({resp.status_code}).")


def _rfc3339(value: Optional[str]) -> Optional[int]:
    if not value:
        return None
    try:
        return int(datetime.fromisoformat(value.replace("Z", "+00:00")).timestamp())
    except ValueError:
        return None


def interpret_subscription(resp: dict, product_id: str) -> dict:
    line = next((li for li in resp.get("lineItems", []) if li.get("productId") == product_id),
                (resp.get("lineItems") or [{}])[0])
    expires = _rfc3339(line.get("expiryTime"))
    state = resp.get("subscriptionState", "SUBSCRIPTION_STATE_UNSPECIFIED")
    entitled = state in ENTITLED_STATES or (
        state == "SUBSCRIPTION_STATE_CANCELED" and expires is not None and expires > time.time())
    return {
        "state": state,
        "product_id": line.get("productId", product_id),
        "expires_at": expires,
        "auto_renewing": bool((line.get("autoRenewingPlan") or {}).get("autoRenewEnabled", False)),
        "is_test": "testPurchase" in resp,
        "acknowledged": resp.get("acknowledgementState") == "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED",
        "order_id": resp.get("latestOrderId"),
        "entitled": entitled,
    }


def reverify_purchase(cfg: Config, row: Any) -> str:
    """Asks Google Play for the current state of a stored purchase and saves it. Returns the new state.

    Raises ServiceError for Play and network errors (never with the purchase token in its text)."""
    from . import security  # local import: security is not needed by the other services

    info = interpret_subscription(play_get_subscription(cfg, security.decrypt_text(row["token_enc"])), row["product_id"])
    state = "TEST_PURCHASE_REJECTED" if info["is_test"] and not cfg.allow_test_purchases else info["state"]
    now = db.now()
    db.execute("UPDATE purchases SET state=?, is_test=?, auto_renewing=?, expires_at=?, acknowledged=?, "
               "last_verified_at=?, updated_at=? WHERE id=?",
               (state, int(info["is_test"]), int(info["auto_renewing"]), info["expires_at"],
                int(info["acknowledged"]), now, now, row["id"]))
    return state


# ======================================================================= Quran Foundation
QF_AUTH = {"prelive": "https://prelive-oauth2.quran.foundation", "production": "https://oauth2.quran.foundation"}
QF_API = {"prelive": "https://apis-prelive.quran.foundation", "production": "https://apis.quran.foundation"}
_qf_token: dict[str, Any] = {"value": None, "exp": 0}
QF_CACHE_SECONDS = 7 * 86400
_VERSE_KEY = re.compile(r"^(\d{1,3}):(\d{1,3})$")


def _qf_access_token(cfg: Config) -> str:
    if _qf_token["value"] and _qf_token["exp"] - 60 > time.time():
        return _qf_token["value"]
    env = cfg.qf_env if cfg.qf_env in QF_AUTH else "production"
    resp = requests.post(f"{QF_AUTH[env]}/oauth2/token", auth=(cfg.qf_client_id, cfg.qf_client_secret),
                         data={"grant_type": "client_credentials", "scope": "content"}, timeout=HTTP_TIMEOUT)
    if resp.status_code != 200:
        raise ServiceError("qf_auth_failed", f"Quran Foundation kimlik doğrulaması başarısız ({resp.status_code}).")
    body = resp.json()
    _qf_token.update(value=body["access_token"], exp=time.time() + int(body.get("expires_in", 3600)))
    return body["access_token"]


def qf_verse_words(cfg: Config, verse_key: str, lang: str) -> dict:
    if not _VERSE_KEY.match(verse_key):
        raise ServiceError("bad_key", "Geçersiz ayet anahtarı.", 400)
    if not cfg.qf_configured:
        raise ServiceError("word_meanings_not_configured", "Kelime anlamları servisi yapılandırılmamış.", 503)
    cache_key = f"qf:{verse_key}:{lang}"
    row = db.one("SELECT value_json, fetched_at FROM remote_cache WHERE key = ?", (cache_key,))
    if row is not None and time.time() - row["fetched_at"] < QF_CACHE_SECONDS:
        return json.loads(row["value_json"])
    env = cfg.qf_env if cfg.qf_env in QF_API else "production"
    resp = requests.get(
        f"{QF_API[env]}/content/api/v4/verses/by_key/{verse_key}",
        params={"words": "true", "language": lang, "word_fields": "text_uthmani"},
        headers={"x-auth-token": _qf_access_token(cfg), "x-client-id": cfg.qf_client_id}, timeout=HTTP_TIMEOUT,
    )
    if resp.status_code != 200:
        raise ServiceError("qf_error", f"Quran Foundation hatası ({resp.status_code}).")
    verse = resp.json().get("verse", {})
    words = []
    for w in verse.get("words", []):
        if w.get("char_type_name") not in (None, "word"):
            continue
        translation = w.get("translation") or {}
        words.append({
            "position": w.get("position"),
            "arabic": w.get("text_uthmani") or w.get("text"),
            "meaning": translation.get("text"),
            "meaning_language": translation.get("language_name"),
            "transliteration": (w.get("transliteration") or {}).get("text"),
        })
    result = {"verse_key": verse_key, "requested_language": lang, "words": words,
              "source": "Quran Foundation Content API (quran.foundation)"}
    db.execute("INSERT INTO remote_cache(key, value_json, fetched_at) VALUES(?,?,?) ON CONFLICT(key) DO UPDATE SET "
               "value_json=excluded.value_json, fetched_at=excluded.fetched_at",
               (cache_key, json.dumps(result, ensure_ascii=False), int(time.time())))
    return result


# ======================================================================= backups
BACKUP_NAME = re.compile(r"^qiblio-\d{8}-\d{6}(-[a-z\-]+)?\.db$")


def create_backup(cfg: Config, label: str = "") -> str:
    os.makedirs(cfg.backup_dir, exist_ok=True)
    base = "qiblio-" + datetime.now().strftime("%Y%m%d-%H%M%S") + (f"-{label}" if label else "")
    name = base + ".db"
    path = os.path.join(cfg.backup_dir, name)
    for letter in "bcdefghijklmnopqrstuvwxyz":
        if not os.path.exists(path):
            break
        name = f"{base}-{letter}.db"
        path = os.path.join(cfg.backup_dir, name)
    target = sqlite3.connect(path)
    try:
        db.get_db().backup(target)
    finally:
        target.close()
    return name


def list_backups(cfg: Config) -> list[dict]:
    if not os.path.isdir(cfg.backup_dir):
        return []
    items = []
    for name in os.listdir(cfg.backup_dir):
        if BACKUP_NAME.match(name):
            st = os.stat(os.path.join(cfg.backup_dir, name))
            items.append({"name": name, "size": st.st_size, "mtime": int(st.st_mtime)})
    return sorted(items, key=lambda x: x["name"], reverse=True)


def backup_path(cfg: Config, name: str) -> Optional[str]:
    if not BACKUP_NAME.match(name or ""):
        return None
    path = os.path.join(cfg.backup_dir, name)
    return path if os.path.isfile(path) else None


def validate_backup(path: str) -> list[str]:
    try:
        conn = sqlite3.connect(f"file:{path}?mode=ro", uri=True)
    except sqlite3.Error as exc:
        return [f"Dosya açılamadı: {exc}"]
    try:
        if conn.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
            return ["Veritabanı bütünlük denetimi başarısız."]
        tables = {r[0] for r in conn.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        missing = db.REQUIRED_TABLES - tables
        if missing:
            return ["Qıblio yedeği değil (eksik tablolar: " + ", ".join(sorted(missing)) + ")."]
        version = conn.execute("SELECT value FROM meta WHERE key='schema_version'").fetchone()
        if version is None or int(version[0]) > db.SCHEMA_VERSION:
            return ["Yedek bu sunucu sürümünden daha yeni bir şemaya sahip."]
        if conn.execute("SELECT COUNT(*) FROM admin_users WHERE role='super_admin' AND is_active=1").fetchone()[0] == 0:
            return ["Yedekte etkin bir süper yönetici yok; geri yükleme sonrası giriş yapılamazdı."]
        return []
    except sqlite3.DatabaseError as exc:
        return [f"Geçerli bir SQLite dosyası değil: {exc}"]
    finally:
        conn.close()


def restore_backup(cfg: Config, path: str) -> str:
    """Takes a safety backup of the current data, then copies the backup into the live database."""
    safety = create_backup(cfg, "geri-yukleme-oncesi")
    source = sqlite3.connect(f"file:{path}?mode=ro", uri=True)
    try:
        source.backup(db.get_db())
    finally:
        source.close()
    # Sessions copied from the backup must not stay valid: every administrator signs in again.
    db.execute("DELETE FROM admin_sessions")
    # An older backup may lack newer tables (e.g. user groups): create them now, existing data untouched.
    db.init_schema(db.get_db())
    return safety
