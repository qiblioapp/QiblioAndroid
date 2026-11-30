import os
import re
import sys

import pytest

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))

from qiblio_server import create_app, db, security  # noqa: E402
from qiblio_server.config import Config  # noqa: E402

PASSWORD = "Guclu-Sifre-2026"


@pytest.fixture()
def app(tmp_path):
    cfg = Config(env="test", db_path=str(tmp_path / "qiblio.db"), upload_dir=str(tmp_path / "uploads"),
                 backup_dir=str(tmp_path / "backups"), cookie_secure=False, allow_test_purchases=False)
    cfg.validate()
    application = create_app(cfg)
    application.config["TESTING"] = True
    with application.app_context():
        from qiblio_server.cli import seed

        seed()
    yield application


@pytest.fixture()
def client(app):
    return app.test_client()


def make_admin(app, username="root", role="super_admin", password=PASSWORD, must_change=False):
    with app.app_context():
        now = db.now()
        db.execute("INSERT INTO admin_users(username, display_name, password_hash, role, must_change_password, "
                   "created_at, updated_at) VALUES(?,?,?,?,?,?,?)",
                   (username, username.title(), security.hash_password(password), role, int(must_change), now, now))
        return db.scalar("SELECT id FROM admin_users WHERE username = ?", (username,))


def csrf_from(html: str) -> str:
    match = re.search(r'name="csrf_token" value="([^"]+)"', html)
    assert match, "CSRF token not found in page"
    return match.group(1)


def login(client, username="root", password=PASSWORD):
    page = client.get("/admin/login")
    return client.post("/admin/login", data={"csrf_token": csrf_from(page.text), "username": username,
                                             "password": password})


def token_for(client, path="/admin/"):
    return csrf_from(client.get(path).text)


def post(client, path, data, token_page="/admin/", **kwargs):
    data = dict(data)
    data["csrf_token"] = token_for(client, token_page)
    return client.post(path, data=data, **kwargs)


def api_register(client, email="kul@example.com", password="Sifre12345"):
    r = client.post("/api/v1/auth/register", json={"email": email, "password": password, "device": "test"})
    assert r.status_code == 201, r.json
    return r.json["token"]


def first_item(app, ctype):
    with app.app_context():
        return db.one("SELECT * FROM content_items WHERE type = ? ORDER BY id LIMIT 1", (ctype,))
