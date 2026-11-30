"""Admin panel (server-rendered, no third-party JS): authentication, dashboard, own account,
app users, administrators and the content workflow. Operations pages live in admin_ops.py."""
from __future__ import annotations

import json
import re
from datetime import datetime, timedelta
from typing import Any, Optional
from zoneinfo import ZoneInfo

from flask import (Blueprint, abort, current_app, flash, g, redirect, render_template, request, url_for)
from markupsafe import Markup, escape

from . import content as cms
from . import db, security
from .content_types import CONTENT_TYPES, field_to_text, parse_sources, sources_to_text
from .rbac import PERMISSIONS, ROLE_LABELS, ROLES, audit, can, require

bp = Blueprint("admin", __name__, url_prefix="/admin", template_folder="templates",
               static_folder="static", static_url_path="/static")

USERNAME = re.compile(r"^[a-z0-9._\-]{3,40}$")
CONFIRM_DELETE = "SİL"
PAGE = 50

NAV = [
    ("Genel", [("dashboard.view", "admin.dashboard", "Gösterge paneli"), ("content.view", "admin.review", "Onay kuyruğu"),
               ("stats.view", "admin.stats", "İbadet istatistikleri")]),
    ("İçerik", [("content.view", "admin.content_list:ayah_note", "Ayet açıklamaları"),
                ("content.view", "admin.content_list:tafsir", "Tefsir"),
                ("content.view", "admin.content_list:hadith", "Hadisler"),
                ("content.view", "admin.content_list:dua", "Dualar"),
                ("content.view", "admin.content_list:article", "Eğitim (peygamberler, siyer, ilmihal…)"),
                ("content.view", "admin.content_list:quiz", "Bilgi yarışması"),
                ("content.view", "admin.content_list:quote", "Dini özlü sözler"),
                ("content.view", "admin.content_list:quote_photo", "Söz kartı fotoğrafları (lisanslı)"),
                ("mevlid.manage", "admin.mevlid", "Mevlid-i Şerif (Premium)"),
                ("content.view", "admin.content_list:special_day", "Dini günler")]),
    ("Takvim ve vakitler", [("calendar.manage", "admin.hijri", "Hicri takvim düzeltmeleri"),
                            ("prayer.manage", "admin.prayer_rules", "Namaz vakti kuralları"),
                            ("adhan.manage", "admin.adhans", "Ezan sesleri")]),
    ("İletişim", [("announce.edit", "admin.announcements", "Duyurular ve bildirimler"),
                  ("feedback.view", "admin.feedback", "Geri bildirimler")]),
    ("Diller", [("content.view", "admin.translations", "Çeviri durumu"), ("content.view", "admin.languages", "Diller")]),
    ("Yönetim", [("users.view", "admin.users", "Kullanıcılar"), ("users.view", "admin.user_groups", "Kullanıcı grupları"), ("admins.manage", "admin.admins", "Yöneticiler ve roller"),
                 ("premium.view", "admin.premium", "Premium ve abonelikler"),
                 ("backup.create", "admin.backups", "Yedekleme ve dışa aktarma"),
                 ("logs.view", "admin.logs", "Sistem ve hata kayıtları"), ("settings.manage", "admin.settings", "Ayarlar")]),
]


# ------------------------------------------------------------------ request lifecycle
@bp.before_request
def _load_admin():
    g.admin_session = None
    g.admin = None
    g.pending_admin = None
    if request.endpoint == "admin.static":
        return None
    sess = security.load_admin_session()
    if sess is not None:
        admin = db.one("SELECT * FROM admin_users WHERE id = ? AND is_active = 1", (sess.admin_id,))
        if admin is None:
            security.destroy_admin_session(sess.id_hash)
        else:
            g.admin_session = sess
            if sess.stage == "full":
                g.admin = admin
            else:
                g.pending_admin = admin
    security.check_csrf()
    return None


def _tz() -> ZoneInfo:
    import os

    try:
        return ZoneInfo(os.environ.get("QIBLIO_TIMEZONE", "Europe/Istanbul"))
    except Exception:  # noqa: BLE001 - invalid zone name falls back to UTC
        return ZoneInfo("UTC")


def fmt_ts(ts: Optional[int], with_time: bool = True) -> str:
    if not ts:
        return "—"
    dt = datetime.fromtimestamp(int(ts), _tz())
    return dt.strftime("%d.%m.%Y %H:%M" if with_time else "%d.%m.%Y")


def fmt_size(n: Optional[int]) -> str:
    if n is None:
        return "—"
    for unit in ("B", "KB", "MB", "GB"):
        if n < 1024 or unit == "GB":
            return f"{n:.0f} {unit}" if unit == "B" else f"{n:.1f} {unit}"
        n /= 1024
    return str(n)


def render_body(text: Optional[str]) -> Markup:
    """Very small, safe markup: blank line = paragraph, '## ' = heading, '- ' = bullet. Everything is escaped."""
    if not text:
        return Markup("")
    html: list[str] = []
    for block in re.split(r"\n\s*\n", text.strip()):
        lines = block.strip().split("\n")
        if all(line.strip().startswith("- ") for line in lines):
            html.append("<ul>" + "".join(f"<li>{escape(line.strip()[2:])}</li>" for line in lines) + "</ul>")
        elif lines[0].startswith("## "):
            html.append(f"<h3>{escape(lines[0][3:])}</h3>")
            rest = "\n".join(lines[1:]).strip()
            if rest:
                html.append(f"<p>{escape(rest)}</p>".replace("\n", "<br>"))
        else:
            html.append(f"<p>{escape(block.strip())}</p>".replace("\n", "<br>"))
    return Markup("".join(html))


def _nav_url(endpoint: str) -> str:
    if ":" in endpoint:
        ep, arg = endpoint.split(":", 1)
        return url_for(ep, ctype=arg)
    return url_for(endpoint)


@bp.app_template_filter("merge_page")
def _merge_page(args, page: int) -> str:
    from urllib.parse import urlencode

    merged = {k: v for k, v in args.items() if k != "page"}
    merged["page"] = page
    return urlencode(merged)


@bp.app_context_processor
def _template_globals() -> dict[str, Any]:
    return {
        "csrf_token": security.csrf_token, "can": can, "ROLE_LABELS": ROLE_LABELS, "fmt_ts": fmt_ts,
        "fmt_size": fmt_size, "STATUS_LABELS": cms.STATUS_LABELS, "CONTENT_TYPES": CONTENT_TYPES,
        "render_body": render_body, "nav_url": _nav_url, "NAV": NAV,
    }


def safe_next(target: Optional[str]) -> str:
    if target and target.startswith("/admin") and not target.startswith("//") and "\\" not in target:
        return target
    return url_for("admin.dashboard")


def typed_confirmation(expected: str) -> bool:
    return (request.form.get("confirm") or "").strip().upper() == expected.upper()


def password_reentry() -> bool:
    return security.verify_password(request.form.get("current_password", ""), g.admin["password_hash"])


def page_args() -> tuple[int, int]:
    try:
        page = max(1, int(request.args.get("page", "1")))
    except ValueError:
        page = 1
    return page, (page - 1) * PAGE


def like(term: str) -> str:
    return "%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"


@bp.app_errorhandler(403)
def _forbidden(exc):
    if request.path.startswith("/admin"):
        return render_template("admin/error.html", code=403, message="Bu sayfa için yetkiniz yok."), 403
    return {"error": "forbidden", "message": "Yetkiniz yok."}, 403


@bp.app_errorhandler(404)
def _not_found(exc):
    if request.path.startswith("/admin"):
        return render_template("admin/error.html", code=404, message="Sayfa bulunamadı."), 404
    return {"error": "not_found", "message": "Bulunamadı."}, 404


@bp.app_errorhandler(400)
def _bad_request(exc):
    message = getattr(exc, "description", None) or "Geçersiz istek."
    if request.path.startswith("/admin"):
        return render_template("admin/error.html", code=400, message=message), 400
    return {"error": "bad_request", "message": message}, 400


@bp.app_errorhandler(413)
def _too_large(exc):
    if request.path.startswith("/admin"):
        return render_template("admin/error.html", code=413, message="Yüklenen dosya çok büyük."), 413
    return {"error": "too_large", "message": "İstek çok büyük."}, 413


# ------------------------------------------------------------------ authentication
@bp.route("/login", methods=["GET", "POST"])
def login():
    if g.admin is not None:
        return redirect(url_for("admin.dashboard"))
    no_admins = not db.scalar("SELECT COUNT(*) FROM admin_users")
    error, status = None, 200
    if request.method == "POST" and not no_admins:
        username = (request.form.get("username") or "").strip().lower()
        password = request.form.get("password") or ""
        admin = db.one("SELECT * FROM admin_users WHERE username = ?", (username,))
        if security.rate_limited("adminlogin:ip", 5, 60):
            error, status = "Çok fazla deneme yapıldı. Bir dakika sonra tekrar deneyin.", 429
        elif admin is None:
            security.burn_password_check(password)
            error, status = "Kullanıcı adı veya şifre hatalı.", 401
        elif admin["locked_until"] and admin["locked_until"] > db.now():
            error, status = "Çok sayıda hatalı deneme nedeniyle hesap 15 dakikalığına kilitlendi.", 423
        elif not security.verify_password(password, admin["password_hash"]):
            fails = admin["failed_logins"] + 1
            locked = fails >= 5
            db.execute("UPDATE admin_users SET failed_logins = ?, locked_until = ? WHERE id = ?",
                       (0 if locked else fails, db.now() + 900 if locked else None, admin["id"]))
            audit("login.locked" if locked else "login.failed", username, admin=admin)
            error, status = "Kullanıcı adı veya şifre hatalı.", 401
        elif not admin["is_active"]:
            error, status = "Bu yönetici hesabı devre dışı.", 403
        else:
            db.execute("UPDATE admin_users SET failed_logins = 0, locked_until = NULL WHERE id = ?", (admin["id"],))
            stage = "totp" if admin["totp_enabled"] else "full"
            raw, _csrf = security.create_admin_session(admin["id"], stage)
            if stage == "full":
                db.execute("UPDATE admin_users SET last_login_at = ? WHERE id = ?", (db.now(), admin["id"]))
                audit("login.success", username, admin=admin)
                target = safe_next(request.args.get("next"))
            else:
                target = url_for("admin.login_totp", next=request.args.get("next"))
            resp = redirect(target)
            security.set_session_cookie(resp, raw)
            resp.delete_cookie(security.PRELOGIN_COOKIE, path="/admin")
            return resp
    return render_template("admin/login.html", error=error, no_admins=no_admins), status


@bp.route("/login/totp", methods=["GET", "POST"])
def login_totp():
    admin = g.pending_admin
    if admin is None:
        return redirect(url_for("admin.login"))
    error, status = None, 200
    if request.method == "POST":
        if security.rate_limited("totp:ip", 5, 60):
            error, status = "Çok fazla deneme. Bir dakika bekleyin.", 429
        else:
            step = security.totp_verify(security.decrypt_text(admin["totp_secret_enc"]), request.form.get("code", ""),
                                        admin["totp_last_step"])
            if step is None:
                audit("login.totp_failed", admin["username"], admin=admin)
                error, status = "Doğrulama kodu hatalı veya süresi geçmiş.", 401
            else:
                security.destroy_admin_session(g.admin_session.id_hash)
                raw, _ = security.create_admin_session(admin["id"], "full")
                db.execute("UPDATE admin_users SET totp_last_step = ?, last_login_at = ? WHERE id = ?",
                           (step, db.now(), admin["id"]))
                audit("login.success", admin["username"], {"2fa": True}, admin=admin)
                resp = redirect(safe_next(request.args.get("next")))
                security.set_session_cookie(resp, raw)
                return resp
    return render_template("admin/login_totp.html", error=error), status


@bp.post("/logout")
def logout():
    if g.admin_session is not None:
        security.destroy_admin_session(g.admin_session.id_hash)
        if g.admin is not None:
            audit("logout", g.admin["username"])
    resp = redirect(url_for("admin.login"))
    security.clear_session_cookie(resp)
    return resp


# ------------------------------------------------------------------ dashboard
@bp.get("/")
@require("dashboard.view")
def dashboard():
    now = db.now()
    cfg = current_app.config["QIBLIO"]
    counts = {
        "users": db.scalar("SELECT COUNT(*) FROM app_users"),
        "users_active_30d": db.scalar("SELECT COUNT(*) FROM app_users WHERE MAX(COALESCE(last_login_at,0), "
                                      "COALESCE(last_sync_at,0)) >= ?", (now - 30 * 86400,)),
        "published": db.scalar("SELECT COUNT(*) FROM content_items WHERE published_snapshot IS NOT NULL "
                               "AND deleted_at IS NULL"),
        "review": db.scalar("SELECT COUNT(*) FROM content_items WHERE status='review' AND deleted_at IS NULL"),
        "drafts": db.scalar("SELECT COUNT(*) FROM content_items WHERE status='draft' AND deleted_at IS NULL"),
        "feedback_new": db.scalar("SELECT COUNT(*) FROM feedback WHERE status='new'"),
        "premium": db.scalar("SELECT COUNT(DISTINCT user_id) FROM purchases WHERE user_id IS NOT NULL AND state IN "
                             "('SUBSCRIPTION_STATE_ACTIVE','SUBSCRIPTION_STATE_IN_GRACE_PERIOD',"
                             "'SUBSCRIPTION_STATE_CANCELED') AND expires_at > ?", (now,)),
        "errors_7d": db.scalar("SELECT COUNT(*) FROM error_log WHERE at >= ?", (now - 7 * 86400,)),
        "announcements": db.scalar("SELECT COUNT(*) FROM announcements WHERE status='published' AND "
                                   "(ends_at IS NULL OR ends_at >= ?)", (now,)),
    }
    by_type = {}
    for r in db.query("SELECT type, status, COUNT(*) AS c FROM content_items WHERE deleted_at IS NULL "
                      "GROUP BY type, status"):
        by_type.setdefault(r["type"], {})[r["status"]] = r["c"]
    warnings = []
    if not cfg.play_configured:
        warnings.append("Google Play doğrulaması yapılandırılmadı: premium satın alımları doğrulanamaz ve "
                        "premium özellikler açılamaz (PLAY_PACKAGE_NAME, PLAY_SERVICE_ACCOUNT_FILE).")
    if not cfg.qf_configured:
        warnings.append("Quran Foundation anahtarları girilmedi: kelime kelime anlam özelliği kapalı "
                        "(QF_CLIENT_ID, QF_CLIENT_SECRET).")
    if not g.admin["totp_enabled"]:
        warnings.append("Hesabınızda iki adımlı doğrulama kapalı. 'Hesabım' sayfasından açmanız önerilir.")
    if cfg.is_production and not cfg.cookie_secure:
        warnings.append("Güvenli çerez (HTTPS) kapalı. Üretimde QIBLIO_COOKIE_SECURE=true olmalı.")
    from .services import list_backups

    backups = list_backups(cfg)
    if can("backup.create") and (not backups or backups[0]["mtime"] < now - 7 * 86400):
        warnings.append("Son 7 günde yedek alınmamış. 'Yedekleme' sayfasından yedek alın.")
    queue = db.query("SELECT id, type, title, lang, updated_at FROM content_items WHERE status='review' AND "
                     "deleted_at IS NULL ORDER BY updated_at LIMIT 10")
    recent = db.query("SELECT * FROM audit_log ORDER BY id DESC LIMIT 12") if can("logs.view") else []
    return render_template("admin/dashboard.html", counts=counts, by_type=by_type, warnings=warnings, queue=queue,
                           recent=recent)


# ------------------------------------------------------------------ own account (password, 2FA)
@bp.route("/account", methods=["GET", "POST"])
@require("dashboard.view")
def account():
    admin = g.admin
    new_secret = None
    if request.method == "POST":
        action = request.form.get("action")
        if action == "password":
            new = request.form.get("new_password", "")
            if not password_reentry():
                flash("Mevcut şifre hatalı.", "error")
            elif new != request.form.get("new_password2", ""):
                flash("Yeni şifreler eşleşmiyor.", "error")
            elif problems := security.password_problems(new, 12):
                flash(" ".join(problems), "error")
            elif security.verify_password(new, admin["password_hash"]):
                flash("Yeni şifre eskisiyle aynı olamaz.", "error")
            else:
                db.execute("UPDATE admin_users SET password_hash = ?, must_change_password = 0, updated_at = ? "
                           "WHERE id = ?", (security.hash_password(new), db.now(), admin["id"]))
                db.execute("DELETE FROM admin_sessions WHERE admin_id = ? AND id_hash != ?",
                           (admin["id"], g.admin_session.id_hash))
                audit("account.password_changed", admin["username"])
                flash("Şifreniz değiştirildi. Diğer cihazlardaki oturumlar kapatıldı.", "success")
                return redirect(url_for("admin.account"))
        elif action == "totp_start":
            new_secret = security.new_totp_secret()
            db.execute("UPDATE admin_users SET totp_secret_enc = ?, totp_enabled = 0 WHERE id = ?",
                       (security.encrypt_text(new_secret), admin["id"]))
        elif action == "totp_confirm" and admin["totp_secret_enc"]:
            secret = security.decrypt_text(admin["totp_secret_enc"])
            step = security.totp_verify(secret, request.form.get("code", ""), 0)
            if step is None:
                new_secret = secret
                flash("Kod doğrulanamadı. Uygulamadaki güncel 6 haneli kodu girin.", "error")
            else:
                db.execute("UPDATE admin_users SET totp_enabled = 1, totp_last_step = ? WHERE id = ?",
                           (step, admin["id"]))
                audit("account.2fa_enabled", admin["username"])
                flash("İki adımlı doğrulama açıldı.", "success")
                return redirect(url_for("admin.account"))
        elif action == "totp_disable":
            if db.get_setting("require_2fa", False):
                flash("İki adımlı doğrulama zorunlu olduğu için kapatılamaz.", "error")
            elif not password_reentry():
                flash("Şifre hatalı.", "error")
            else:
                db.execute("UPDATE admin_users SET totp_enabled = 0, totp_secret_enc = NULL WHERE id = ?",
                           (admin["id"],))
                audit("account.2fa_disabled", admin["username"])
                flash("İki adımlı doğrulama kapatıldı.", "success")
                return redirect(url_for("admin.account"))
        elif action == "end_sessions":
            db.execute("DELETE FROM admin_sessions WHERE admin_id = ? AND id_hash != ?",
                       (admin["id"], g.admin_session.id_hash))
            audit("account.sessions_ended", admin["username"])
            flash("Diğer tüm oturumlar kapatıldı.", "success")
            return redirect(url_for("admin.account"))
        admin = db.one("SELECT * FROM admin_users WHERE id = ?", (admin["id"],))
    sessions = db.query("SELECT * FROM admin_sessions WHERE admin_id = ? AND stage='full' ORDER BY last_seen_at DESC",
                        (admin["id"],))
    uri = security.totp_uri(new_secret, admin["username"]) if new_secret else None
    return render_template("admin/account.html", me=admin, new_secret=new_secret, totp_uri=uri, sessions=sessions,
                           current_session=g.admin_session.id_hash)


# ------------------------------------------------------------------ app users
@bp.get("/users")
@require("users.view")
def users():
    q = (request.args.get("q") or "").strip()
    page, offset = page_args()
    where, params = "", []
    if q:
        where, params = "WHERE email LIKE ? ESCAPE '\\' OR display_name LIKE ? ESCAPE '\\'", [like(q), like(q)]
    total = db.scalar(f"SELECT COUNT(*) FROM app_users {where}", params)
    rows = db.query(f"SELECT u.*, (SELECT COUNT(*) FROM app_tokens t WHERE t.user_id = u.id) AS devices, "
                    f"(SELECT size FROM sync_data s WHERE s.user_id = u.id) AS sync_size FROM app_users u {where} "
                    f"ORDER BY u.created_at DESC LIMIT {PAGE} OFFSET {offset}", params)
    return render_template("admin/users.html", rows=rows, q=q, page=page, total=total, pages=(total + PAGE - 1) // PAGE)


@bp.get("/users/<int:uid>")
@require("users.view")
def user_detail(uid: int):
    user = db.one("SELECT * FROM app_users WHERE id = ?", (uid,))
    if user is None:
        abort(404)
    tokens = db.query("SELECT device, created_at, last_used_at, expires_at FROM app_tokens WHERE user_id = ? "
                      "ORDER BY created_at DESC", (uid,))
    sync = db.one("SELECT version, size, updated_at FROM sync_data WHERE user_id = ?", (uid,))
    purchases = db.query("SELECT * FROM purchases WHERE user_id = ? ORDER BY created_at DESC", (uid,))
    grants = db.query("SELECT * FROM entitlement_grants WHERE user_id = ? ORDER BY id DESC", (uid,))
    groups = db.query("SELECT gr.id, gr.name FROM app_user_group_members m JOIN app_user_groups gr ON gr.id = m.group_id "
                      "WHERE m.user_id = ? ORDER BY gr.name", (uid,))
    return render_template("admin/user_detail.html", user=user, tokens=tokens, sync=sync, purchases=purchases,
                           grants=grants, groups=groups)


@bp.post("/users/<int:uid>/action")
@require("users.manage")
def user_action(uid: int):
    user = db.one("SELECT * FROM app_users WHERE id = ?", (uid,))
    if user is None:
        abort(404)
    action = request.form.get("action")
    if action in {"disable", "enable"}:
        db.execute("UPDATE app_users SET is_active = ? WHERE id = ?", (1 if action == "enable" else 0, uid))
        if action == "disable":
            db.execute("DELETE FROM app_tokens WHERE user_id = ?", (uid,))
        audit(f"user.{action}", user["email"])
        flash("Kullanıcı durumu güncellendi.", "success")
    elif action == "logout_all":
        db.execute("DELETE FROM app_tokens WHERE user_id = ?", (uid,))
        audit("user.logout_all", user["email"])
        flash("Kullanıcının tüm cihaz oturumları kapatıldı.", "success")
    elif action == "delete":
        if not typed_confirmation(CONFIRM_DELETE):
            flash(f"Silmek için onay kutusuna '{CONFIRM_DELETE}' yazın.", "error")
            return redirect(url_for("admin.user_detail", uid=uid))
        with db.transaction():
            db.execute("UPDATE purchases SET user_id = NULL WHERE user_id = ?", (uid,))
            db.execute("DELETE FROM app_users WHERE id = ?", (uid,))
            audit("user.delete", user["email"])
        flash("Kullanıcı ve senkronizasyon verileri kalıcı olarak silindi.", "success")
        return redirect(url_for("admin.users"))
    return redirect(url_for("admin.user_detail", uid=uid))


# ------------------------------------------------------------------ administrators
def _active_super_admins(exclude: Optional[int] = None) -> int:
    return db.scalar("SELECT COUNT(*) FROM admin_users WHERE role='super_admin' AND is_active=1 AND id != ?",
                     (exclude or -1,))


@bp.get("/admins")
@require("admins.manage")
def admins():
    rows = db.query("SELECT * FROM admin_users ORDER BY role, username")
    return render_template("admin/admins.html", rows=rows, permissions=PERMISSIONS, roles=ROLES)


@bp.route("/admins/new", methods=["GET", "POST"])
@require("admins.manage")
def admin_new():
    form = request.form
    if request.method == "POST":
        username = (form.get("username") or "").strip().lower()
        role = form.get("role")
        password = form.get("password") or ""
        errors = []
        if not USERNAME.match(username):
            errors.append("Kullanıcı adı 3-40 karakter; küçük harf, rakam, nokta, '-' veya '_' içerebilir.")
        if role not in ROLES:
            errors.append("Geçersiz rol.")
        if not (form.get("display_name") or "").strip():
            errors.append("Ad soyad zorunludur.")
        errors += security.password_problems(password, 12)
        if db.one("SELECT 1 FROM admin_users WHERE username = ?", (username,)):
            errors.append("Bu kullanıcı adı kullanılıyor.")
        if not password_reentry():
            errors.append("Onay için kendi şifrenizi doğru girin.")
        if not errors:
            now = db.now()
            db.execute("INSERT INTO admin_users(username, display_name, email, password_hash, role, "
                       "must_change_password, created_at, updated_at) VALUES(?,?,?,?,?,1,?,?)",
                       (username, form["display_name"].strip()[:100], (form.get("email") or "").strip()[:200] or None,
                        security.hash_password(password), role, now, now))
            audit("admin.create", username, {"role": role})
            flash("Yönetici oluşturuldu. İlk girişte şifresini değiştirmesi istenecek.", "success")
            return redirect(url_for("admin.admins"))
        for e in errors:
            flash(e, "error")
    return render_template("admin/admin_form.html", target=None, roles=ROLES)


@bp.route("/admins/<int:aid>", methods=["GET", "POST"])
@require("admins.manage")
def admin_edit(aid: int):
    target = db.one("SELECT * FROM admin_users WHERE id = ?", (aid,))
    if target is None:
        abort(404)
    if request.method == "POST":
        action = request.form.get("action")
        if not password_reentry():
            flash("Onay için kendi şifrenizi doğru girin.", "error")
            return redirect(url_for("admin.admin_edit", aid=aid))
        removes_super = target["role"] == "super_admin" and target["is_active"]
        if action == "update":
            role = request.form.get("role")
            if role not in ROLES:
                abort(400)
            if removes_super and role != "super_admin" and _active_super_admins(aid) == 0:
                flash("Son süper yöneticinin rolü değiştirilemez.", "error")
                return redirect(url_for("admin.admin_edit", aid=aid))
            db.execute("UPDATE admin_users SET display_name = ?, email = ?, role = ?, updated_at = ? WHERE id = ?",
                       ((request.form.get("display_name") or target["display_name"]).strip()[:100],
                        (request.form.get("email") or "").strip()[:200] or None, role, db.now(), aid))
            if role != target["role"]:
                db.execute("DELETE FROM admin_sessions WHERE admin_id = ?", (aid,))
            audit("admin.update", target["username"], {"role": [target["role"], role]})
            flash("Yönetici güncellendi.", "success")
        elif action in {"disable", "enable"}:
            if action == "disable" and (aid == g.admin["id"] or (removes_super and _active_super_admins(aid) == 0)):
                flash("Kendinizi veya son süper yöneticiyi devre dışı bırakamazsınız.", "error")
            else:
                db.execute("UPDATE admin_users SET is_active = ?, updated_at = ? WHERE id = ?",
                           (1 if action == "enable" else 0, db.now(), aid))
                db.execute("DELETE FROM admin_sessions WHERE admin_id = ?", (aid,))
                audit(f"admin.{action}", target["username"])
                flash("Durum güncellendi.", "success")
        elif action == "reset_password":
            new = request.form.get("new_password", "")
            problems = security.password_problems(new, 12)
            if problems:
                flash(" ".join(problems), "error")
            else:
                db.execute("UPDATE admin_users SET password_hash = ?, must_change_password = 1, failed_logins = 0, "
                           "locked_until = NULL, updated_at = ? WHERE id = ?", (security.hash_password(new), db.now(), aid))
                db.execute("DELETE FROM admin_sessions WHERE admin_id = ?", (aid,))
                audit("admin.password_reset", target["username"])
                flash("Geçici şifre atandı; ilk girişte değiştirmesi istenecek.", "success")
        elif action == "reset_2fa":
            db.execute("UPDATE admin_users SET totp_enabled = 0, totp_secret_enc = NULL WHERE id = ?", (aid,))
            audit("admin.2fa_reset", target["username"])
            flash("İki adımlı doğrulama sıfırlandı.", "success")
        elif action == "delete":
            if aid == g.admin["id"] or (removes_super and _active_super_admins(aid) == 0):
                flash("Kendinizi veya son süper yöneticiyi silemezsiniz.", "error")
            elif not typed_confirmation(CONFIRM_DELETE):
                flash(f"Silmek için onay kutusuna '{CONFIRM_DELETE}' yazın.", "error")
            else:
                db.execute("DELETE FROM admin_users WHERE id = ?", (aid,))
                audit("admin.delete", target["username"])
                flash("Yönetici silindi.", "success")
                return redirect(url_for("admin.admins"))
        return redirect(url_for("admin.admin_edit", aid=aid))
    return render_template("admin/admin_form.html", target=target, roles=ROLES)


# ------------------------------------------------------------------ content
def _ctype(key: str):
    ctype = CONTENT_TYPES.get(key)
    if ctype is None:
        abort(404)
    return ctype


def _languages() -> list:
    return db.query("SELECT * FROM languages ORDER BY sort, code")


@bp.get("/content/<ctype>")
@require("content.view")
def content_list(ctype: str):
    ct = _ctype(ctype)
    status = request.args.get("status", "")
    lang = request.args.get("lang", "")
    category = request.args.get("category", "")
    q = (request.args.get("q") or "").strip()
    page, offset = page_args()
    where, params = ["type = ?", "deleted_at IS NULL"], [ctype]
    if status in cms.STATUS_LABELS:
        where.append("status = ?")
        params.append(status)
    if lang:
        where.append("lang = ?")
        params.append(lang)
    if category:
        where.append("category = ?")
        params.append(category)
    if q:
        where.append("(title LIKE ? ESCAPE '\\' OR data_json LIKE ? ESCAPE '\\' OR group_key LIKE ? ESCAPE '\\')")
        params += [like(q)] * 3
    sql_where = " AND ".join(where)
    total = db.scalar(f"SELECT COUNT(*) FROM content_items WHERE {sql_where}", params)
    rows = db.query(f"SELECT * FROM content_items WHERE {sql_where} ORDER BY updated_at DESC "
                    f"LIMIT {PAGE} OFFSET {offset}", params)
    cat_field = ct.field(ct.category_field) if ct.category_field else None
    return render_template("admin/content_list.html", ct=ct, rows=rows, total=total, page=page,
                           pages=(total + PAGE - 1) // PAGE, status=status, lang=lang, q=q, category=category,
                           languages=_languages(), categories=cat_field.options if cat_field else [])


def _form_values(ct, row=None, prefill: Optional[dict] = None) -> dict[str, str]:
    if request.method == "POST":
        return {k: request.form.get(k, "") for k in [f.name for f in ct.fields] + ["title", "lang", "group_key",
                                                                                   "sources", "machine_translation"]}
    if row is None:
        values = {f.name: "" for f in ct.fields}
        values.update({"title": "", "lang": "tr", "group_key": "", "sources": "", "machine_translation": ""})
        values.update(prefill or {})
        return values
    data = json.loads(row["data_json"])
    values = {f.name: field_to_text(f, data.get(f.name)) for f in ct.fields}
    values.update({"title": row["title"], "lang": row["lang"], "group_key": row["group_key"],
                   "sources": sources_to_text(json.loads(row["sources_json"])),
                   "machine_translation": "1" if row["machine_translation"] else ""})
    return values


_COPY_ON_TRANSLATE = {"surah", "ayah", "ayah_from", "ayah_to", "collection", "number", "arabic", "grade", "grade_source",
                      "category", "reference", "authenticity", "key", "hijri_month", "hijri_day", "rule", "order",
                      "work", "author", "license", "quran_refs", "nuzul_status", "context_status", "correct",
                      "difficulty", "is_translation"}


@bp.route("/content/<ctype>/new", methods=["GET", "POST"])
@require("content.edit")
def content_new(ctype: str):
    ct = _ctype(ctype)
    prefill = None
    source_id = request.args.get("translate_from", type=int)
    if source_id and request.method == "GET":
        src = cms.get_item(source_id)
        if src is not None and src["type"] == ctype:
            data = json.loads(src["data_json"])
            prefill = {f.name: field_to_text(f, data.get(f.name)) for f in ct.fields if f.name in _COPY_ON_TRANSLATE}
            prefill.update({"group_key": src["group_key"], "lang": request.args.get("lang", ""),
                            "sources": sources_to_text(json.loads(src["sources_json"]))})
    if request.method == "POST":
        sources, errors = parse_sources(request.form.get("sources", ""))
        item_id, save_errors = (None, errors) if errors else cms.save(ctype, None, request.form.to_dict(), sources)
        if item_id:
            flash("İçerik taslak olarak kaydedildi. Yayın için incelemeye gönderin.", "success")
            return redirect(url_for("admin.content_edit", ctype=ctype, item_id=item_id))
        for e in save_errors:
            flash(e, "error")
    return render_template("admin/content_form.html", ct=ct, row=None, values=_form_values(ct, None, prefill),
                           languages=_languages(), revisions=[], siblings=[])


@bp.route("/content/<ctype>/<int:item_id>", methods=["GET", "POST"])
@require("content.view")
def content_edit(ctype: str, item_id: int):
    ct = _ctype(ctype)
    row = cms.get_item(item_id)
    if row is None or row["type"] != ctype:
        abort(404)
    if request.method == "POST":
        if not can("content.edit"):
            abort(403)
        sources, errors = parse_sources(request.form.get("sources", ""))
        form = request.form.to_dict()
        form["lang"] = row["lang"]
        form["group_key"] = row["group_key"]
        ok, save_errors = (None, errors) if errors else cms.save(ctype, item_id, form, sources)
        if ok:
            flash("Değişiklikler kaydedildi." + (" Yayındaki sürüm, değişiklik onaylanana kadar aynen kalır."
                                                 if row["published_snapshot"] else ""), "success")
            return redirect(url_for("admin.content_edit", ctype=ctype, item_id=item_id))
        for e in save_errors:
            flash(e, "error")
    revisions = db.query("SELECT * FROM content_revisions WHERE item_id = ? ORDER BY id DESC LIMIT 30", (item_id,))
    siblings = db.query("SELECT id, lang, status, title FROM content_items WHERE type = ? AND group_key = ? AND id != ? "
                        "AND deleted_at IS NULL ORDER BY lang", (ctype, row["group_key"], item_id))
    return render_template("admin/content_form.html", ct=ct, row=row, values=_form_values(ct, row),
                           languages=_languages(), revisions=revisions, siblings=siblings,
                           direct_publish=bool(db.get_setting("allow_direct_publish", False)))


@bp.post("/content/<ctype>/<int:item_id>/action")
@require("content.edit")
def content_action(ctype: str, item_id: int):
    _ctype(ctype)
    action = request.form.get("action", "")
    if action == "delete" and not typed_confirmation(CONFIRM_DELETE):
        flash(f"Silmek için onay kutusuna '{CONFIRM_DELETE}' yazın.", "error")
        return redirect(url_for("admin.content_edit", ctype=ctype, item_id=item_id))
    if action == "unpublish" and request.form.get("confirm_unpublish") != "1":
        flash("Yayından kaldırmak için onay kutusunu işaretleyin.", "error")
        return redirect(url_for("admin.content_edit", ctype=ctype, item_id=item_id))
    try:
        label = cms.transition(item_id, action, request.form.get("note", ""))
        flash(f"İçerik {label}.", "success")
    except cms.WorkflowError as exc:
        flash(str(exc), "error")
    if action == "delete":
        return redirect(url_for("admin.content_list", ctype=ctype))
    return redirect(url_for("admin.content_edit", ctype=ctype, item_id=item_id))


@bp.post("/content/<ctype>/<int:item_id>/revert/<int:rev_id>")
@require("content.edit")
def content_revert(ctype: str, item_id: int, rev_id: int):
    try:
        cms.revert(item_id, rev_id)
        flash("Seçilen sürüm taslak olarak geri yüklendi.", "success")
    except cms.WorkflowError as exc:
        flash(str(exc), "error")
    return redirect(url_for("admin.content_edit", ctype=ctype, item_id=item_id))


@bp.get("/content/<ctype>/<int:item_id>/preview")
@require("content.view")
def content_preview(ctype: str, item_id: int):
    ct = _ctype(ctype)
    row = cms.get_item(item_id)
    if row is None or row["type"] != ctype:
        abort(404)
    which = request.args.get("v", "working")
    snap = json.loads(row["published_snapshot"]) if which == "live" and row["published_snapshot"] else \
        cms.working_snapshot(row)
    return render_template("admin/content_preview.html", ct=ct, row=row, snap=snap, which=which)


@bp.get("/review")
@require("content.view")
def review():
    rows = db.query("SELECT c.*, a.username AS editor FROM content_items c LEFT JOIN admin_users a ON a.id = c.updated_by "
                    "WHERE c.status = 'review' AND c.deleted_at IS NULL ORDER BY c.updated_at")
    drafts = db.query("SELECT c.*, a.username AS editor FROM content_items c LEFT JOIN admin_users a ON a.id = c.updated_by "
                      "WHERE c.status = 'draft' AND c.review_note IS NOT NULL AND c.deleted_at IS NULL "
                      "ORDER BY c.updated_at DESC LIMIT 50")
    return render_template("admin/review.html", rows=rows, returned=drafts)


@bp.get("/translations")
@require("content.view")
def translations():
    langs = [r["code"] for r in db.query("SELECT code FROM languages WHERE enabled = 1 ORDER BY sort, code")]
    ctype = request.args.get("type", "article")
    if ctype not in CONTENT_TYPES:
        ctype = "article"
    groups: dict[str, dict] = {}
    for r in db.query("SELECT id, group_key, lang, status, title, published_snapshot IS NOT NULL AS live, "
                      "machine_translation FROM content_items WHERE type = ? AND deleted_at IS NULL ORDER BY group_key",
                      (ctype,)):
        entry = groups.setdefault(r["group_key"], {"title": r["title"], "langs": {}})
        entry["langs"][r["lang"]] = r
        if r["lang"] == "tr":
            entry["title"] = r["title"]
    coverage = {code: sum(1 for g_ in groups.values() if code in g_["langs"] and g_["langs"][code]["live"])
                for code in langs}
    return render_template("admin/translations.html", langs=langs, groups=groups, ctype=ctype, coverage=coverage,
                           total=len(groups))


from . import admin_ops  # noqa: E402,F401  (registers the remaining admin routes on `bp`)
