from qiblio_server import db, security
from conftest import PASSWORD, csrf_from, login, make_admin, post


def test_anonymous_is_redirected_to_login(client):
    r = client.get("/admin/users")
    assert r.status_code == 302 and "/admin/login" in r.headers["Location"]


def test_login_without_admins_shows_setup_hint(client):
    r = client.get("/admin/login")
    assert "create-admin" in r.text


def test_login_success_sets_secure_session_cookie(app, client):
    make_admin(app)
    r = login(client)
    assert r.status_code == 302
    cookie = r.headers.getlist("Set-Cookie")
    assert any("qiblio_admin=" in c and "HttpOnly" in c and "SameSite=Strict" in c for c in cookie)
    assert client.get("/admin/").status_code == 200
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM audit_log WHERE action='login.success'") == 1
        # only a hash of the session id is stored
        raw = [c for c in cookie if c.startswith("qiblio_admin=")][0].split(";")[0].split("=", 1)[1]
        assert db.scalar("SELECT COUNT(*) FROM admin_sessions WHERE id_hash = ?", (security.token_hash(raw),)) == 1
        assert db.scalar("SELECT COUNT(*) FROM admin_sessions WHERE id_hash = ?", (raw,)) == 0


def test_wrong_password_and_lockout(app, client):
    make_admin(app)
    for _ in range(5):
        r = login(client, password="yanlis-sifre-1")
        assert r.status_code == 401
    with app.app_context():
        assert db.scalar("SELECT locked_until FROM admin_users WHERE username='root'") > db.now()
    # even the correct password is refused while locked (or rate limited)
    assert login(client).status_code in (423, 429)


def test_csrf_is_required(app, client):
    make_admin(app)
    login(client)
    r = client.post("/admin/backups/create", data={})
    assert r.status_code == 400
    r = client.post("/admin/backups/create", data={"csrf_token": "sahte"})
    assert r.status_code == 400


def test_login_form_requires_csrf(app, client):
    make_admin(app)
    r = client.post("/admin/login", data={"username": "root", "password": PASSWORD})
    assert r.status_code == 400


def test_security_headers(app, client):
    r = client.get("/admin/login")
    assert "script-src 'self'" in r.headers["Content-Security-Policy"]
    assert r.headers["X-Frame-Options"] == "DENY"
    assert r.headers["X-Content-Type-Options"] == "nosniff"
    assert r.headers["Cache-Control"] == "no-store"
    assert "<script>" not in r.text  # no inline scripts


def test_idle_session_expires(app, client):
    make_admin(app)
    login(client)
    with app.app_context():
        db.execute("UPDATE admin_sessions SET last_seen_at = last_seen_at - 3600")
    r = client.get("/admin/")
    assert r.status_code == 302 and "/admin/login" in r.headers["Location"]


def test_logout_destroys_session(app, client):
    make_admin(app)
    login(client)
    post(client, "/admin/logout", {})
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM admin_sessions") == 0
    assert client.get("/admin/").status_code == 302


def test_must_change_password_forces_account_page(app, client):
    make_admin(app, must_change=True)
    login(client)
    r = client.get("/admin/users")
    assert r.status_code == 302 and r.headers["Location"].endswith("/admin/account")
    r = post(client, "/admin/account", {"action": "password", "current_password": PASSWORD,
                                        "new_password": "Yeni-Sifre-2027", "new_password2": "Yeni-Sifre-2027"},
             token_page="/admin/account")
    assert r.status_code == 302
    assert client.get("/admin/users").status_code == 200


def test_two_factor_setup_and_login(app, client):
    make_admin(app)
    login(client)
    page = post(client, "/admin/account", {"action": "totp_start"}, token_page="/admin/account")
    import re

    secret = re.search(r'class="secret">([A-Z2-7]+)<', page.text).group(1)
    r = client.post("/admin/account", data={"csrf_token": csrf_from(page.text), "action": "totp_confirm",
                                            "code": security.totp_now(secret)})
    assert r.status_code == 302
    with app.app_context():
        assert db.scalar("SELECT totp_enabled FROM admin_users WHERE username='root'") == 1
        enc = db.scalar("SELECT totp_secret_enc FROM admin_users WHERE username='root'")
        assert secret not in enc  # stored encrypted
    post(client, "/admin/logout", {})
    r = login(client)
    assert "/admin/login/totp" in r.headers["Location"]
    assert client.get("/admin/").status_code == 302  # half-authenticated session has no access
    totp_page = client.get("/admin/login/totp")
    with app.app_context():
        db.execute("UPDATE admin_users SET totp_last_step = 0")
    r = client.post("/admin/login/totp", data={"csrf_token": csrf_from(totp_page.text), "code": "000000"})
    assert r.status_code == 401
    r = client.post("/admin/login/totp", data={"csrf_token": csrf_from(totp_page.text),
                                               "code": security.totp_now(secret)})
    assert r.status_code == 302
    assert client.get("/admin/").status_code == 200


def test_require_2fa_setting_forces_setup(app, client):
    make_admin(app)
    with app.app_context():
        db.set_setting("require_2fa", True, None)
    login(client)
    r = client.get("/admin/content/article")
    assert r.status_code == 302 and r.headers["Location"].endswith("/admin/account")
