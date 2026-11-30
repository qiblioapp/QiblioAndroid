from qiblio_server import db
from conftest import PASSWORD, first_item, login, make_admin, post


def test_editor_permissions(app, client):
    make_admin(app, "editor1", "editor")
    login(client, "editor1")
    assert client.get("/admin/content/article").status_code == 200
    for path in ("/admin/admins", "/admin/users", "/admin/backups", "/admin/settings", "/admin/logs", "/admin/premium"):
        assert client.get(path).status_code == 403, path
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM audit_log WHERE action='access.denied'") >= 1


def test_editor_cannot_publish_but_can_submit(app, client):
    make_admin(app, "editor1", "editor")
    login(client, "editor1")
    item = first_item(app, "article")
    path = f"/admin/content/article/{item['id']}"
    post(client, f"{path}/action", {"action": "approve"}, token_page=path)
    with app.app_context():
        assert db.scalar("SELECT published_snapshot FROM content_items WHERE id=?", (item["id"],)) is None
    post(client, f"{path}/action", {"action": "delete", "confirm": "SİL"}, token_page=path)
    with app.app_context():
        assert db.scalar("SELECT deleted_at FROM content_items WHERE id=?", (item["id"],)) is None


def test_admin_cannot_manage_admins(app, client):
    make_admin(app, "boss", "super_admin")
    make_admin(app, "yonetici", "admin")
    login(client, "yonetici")
    assert client.get("/admin/admins").status_code == 403
    assert client.get("/admin/users").status_code == 200


def test_last_super_admin_is_protected(app, client):
    aid = make_admin(app)
    login(client)
    path = f"/admin/admins/{aid}"
    post(client, path, {"action": "update", "role": "editor", "current_password": PASSWORD}, token_page=path)
    post(client, path, {"action": "disable", "current_password": PASSWORD}, token_page=path)
    post(client, path, {"action": "delete", "confirm": "SİL", "current_password": PASSWORD}, token_page=path)
    with app.app_context():
        row = db.one("SELECT * FROM admin_users WHERE id=?", (aid,))
        assert row["role"] == "super_admin" and row["is_active"] == 1


def test_super_admin_creates_editor_with_forced_password_change(app, client):
    make_admin(app)
    login(client)
    r = post(client, "/admin/admins/new", {"username": "yeni.editor", "display_name": "Yeni Editör", "role": "editor",
                                           "password": "Gecici-Sifre-2026", "current_password": PASSWORD},
             token_page="/admin/admins/new")
    assert r.status_code == 302
    with app.app_context():
        row = db.one("SELECT * FROM admin_users WHERE username='yeni.editor'")
        assert row["role"] == "editor" and row["must_change_password"] == 1
        assert db.scalar("SELECT COUNT(*) FROM audit_log WHERE action='admin.create'") == 1


def test_role_change_requires_password(app, client):
    make_admin(app)
    other = make_admin(app, "ed", "editor")
    login(client)
    path = f"/admin/admins/{other}"
    post(client, path, {"action": "update", "role": "admin", "current_password": "yanlis"}, token_page=path)
    with app.app_context():
        assert db.scalar("SELECT role FROM admin_users WHERE id=?", (other,)) == "editor"
    post(client, path, {"action": "update", "role": "admin", "current_password": PASSWORD}, token_page=path)
    with app.app_context():
        assert db.scalar("SELECT role FROM admin_users WHERE id=?", (other,)) == "admin"
