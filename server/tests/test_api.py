import time
from datetime import date

from qiblio_server import db
from conftest import api_register


def auth(token):
    return {"Authorization": f"Bearer {token}"}


def test_config_defaults(client):
    cfg = client.get("/api/v1/config").json
    assert cfg["zakat"]["nisab_gold_grams"] == 80.18
    assert cfg["premium"]["enabled"] is False and cfg["premium"]["verification_available"] is False
    assert cfg["word_meanings_available"] is False
    assert any(c["region"] == "TR" and c["year"] == 1447 and c["month"] == 9 and c["start"] == "2026-02-19"
               for c in cfg["hijri_corrections"])
    assert {lang["code"] for lang in cfg["languages"]} >= {"tr", "en", "ar", "ur", "fa"}
    assert cfg["adhans"] == []  # seeded adhan awaits review
    assert cfg["fitre"] is None


def test_register_login_logout(client):
    assert client.post("/api/v1/auth/register", json={"email": "a@b.co", "password": "kisa"}).status_code == 400
    token = api_register(client)
    assert client.post("/api/v1/auth/register", json={"email": "KUL@example.com", "password": "Sifre12345"}).status_code == 409
    assert client.get("/api/v1/me", headers=auth(token)).json["email"] == "kul@example.com"
    bad = client.post("/api/v1/auth/login", json={"email": "kul@example.com", "password": "Yanlis12345"})
    assert bad.status_code == 401
    unknown = client.post("/api/v1/auth/login", json={"email": "yok@example.com", "password": "Yanlis12345"})
    assert unknown.status_code == 401 and unknown.json["message"] == bad.json["message"]
    good = client.post("/api/v1/auth/login", json={"email": "kul@example.com", "password": "Sifre12345"})
    assert good.status_code == 200
    assert client.post("/api/v1/auth/logout", headers=auth(token)).status_code == 200
    assert client.get("/api/v1/me", headers=auth(token)).status_code == 401
    assert client.get("/api/v1/me").status_code == 401


def test_sync_versioning_and_encryption(app, client):
    token = api_register(client)
    assert client.get("/api/v1/sync", headers=auth(token)).json["version"] == 0
    payload = {"kaza": {"fajr": 12}, "note": "ozel-kayit-123"}
    r = client.put("/api/v1/sync", json={"base_version": 0, "payload": payload}, headers=auth(token))
    assert r.json["version"] == 1
    conflict = client.put("/api/v1/sync", json={"base_version": 0, "payload": {}}, headers=auth(token))
    assert conflict.status_code == 409
    assert client.get("/api/v1/sync", headers=auth(token)).json["payload"] == payload
    with app.app_context():
        blob = db.scalar("SELECT payload_enc FROM sync_data")
        assert b"ozel-kayit-123" not in blob


def test_account_deletion_removes_data(app, client):
    token = api_register(client)
    client.put("/api/v1/sync", json={"base_version": 0, "payload": {"a": 1}}, headers=auth(token))
    assert client.post("/api/v1/auth/delete", json={"password": "yanlis"}, headers=auth(token)).status_code == 401
    assert client.post("/api/v1/auth/delete", json={"password": "Sifre12345"}, headers=auth(token)).status_code == 200
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM app_users") == 0
        assert db.scalar("SELECT COUNT(*) FROM sync_data") == 0
        assert db.scalar("SELECT COUNT(*) FROM app_tokens") == 0


def test_feedback_and_validation(app, client):
    assert client.post("/api/v1/feedback", json={"kind": "bug", "message": "Kıble ekranı donuyor"}).status_code == 201
    assert client.post("/api/v1/feedback", json={"kind": "hack", "message": "x"}).status_code == 400
    assert client.post("/api/v1/feedback", data="not json").status_code == 400


def test_daily_stats_are_anonymous_and_deduplicated(app, client):
    today = date.today().isoformat()
    body = {"day": today, "prayers": 5, "dhikr": 99, "quran_pages": 4, "goals": 1, "kaza": 2}
    assert client.post("/api/v1/stats/daily", json=body).json["counted"] is True
    assert client.post("/api/v1/stats/daily", json=body).json["counted"] is False
    assert client.post("/api/v1/stats/daily", json={**body, "prayers": 9}).status_code == 400
    assert client.post("/api/v1/stats/daily", json={**body, "day": "2001-01-01"}).status_code == 400
    with app.app_context():
        row = db.one("SELECT * FROM stats_daily WHERE day = ?", (today,))
        assert row["reports"] == 1 and row["prayers"] == 5 and row["dhikr"] == 99
        assert not db.query("SELECT 1 FROM rate_limits WHERE bucket LIKE '%127.0.0.1%'")


def test_announcements_time_window(app, client):
    now = int(time.time())
    with app.app_context():
        for title, start, end, status in (("aktif", now - 60, now + 3600, "published"), ("gelecek", now + 3600, None, "published"),
                                          ("taslak", None, None, "draft"), ("bitti", now - 7200, now - 3600, "published")):
            db.execute("INSERT INTO announcements(lang, title, body, starts_at, ends_at, status, created_at, updated_at) "
                       "VALUES('tr',?,?,?,?,?,?,?)", (title, "metin", start, end, status, now, now))
    titles = [a["title"] for a in client.get("/api/v1/announcements?lang=tr").json["items"]]
    assert titles == ["aktif"]


def test_register_rate_limit(client):
    codes = [client.post("/api/v1/auth/register", json={"email": f"u{i}@example.com", "password": "Sifre12345"}).status_code
             for i in range(6)]
    assert codes[:5] == [201] * 5 and codes[5] == 429


def test_word_meanings_not_configured(client):
    r = client.get("/api/v1/quran/words/2:255?lang=tr")
    assert r.status_code == 503 and r.json["error"] == "word_meanings_not_configured"


def test_word_meanings_proxy_with_cache(app, client, monkeypatch):
    cfg = app.config["QIBLIO"]
    cfg.qf_client_id, cfg.qf_client_secret = "id", "secret"
    calls = {"n": 0}

    class Resp:
        def __init__(self, code, body):
            self.status_code, self._body = code, body

        def json(self):
            return self._body

    def fake_post(url, **kw):
        assert url.endswith("/oauth2/token") and kw["data"]["grant_type"] == "client_credentials"
        return Resp(200, {"access_token": "tkn", "expires_in": 3600})

    def fake_get(url, **kw):
        calls["n"] += 1
        assert kw["headers"]["x-auth-token"] == "tkn" and kw["headers"]["x-client-id"] == "id"
        return Resp(200, {"verse": {"words": [
            {"position": 1, "char_type_name": "word", "text_uthmani": "ٱللَّهُ", "translation": {"text": "Allah", "language_name": "turkish"}},
            {"position": 2, "char_type_name": "end", "text_uthmani": "١"}]}})

    import qiblio_server.services as services

    monkeypatch.setattr(services.requests, "post", fake_post)
    monkeypatch.setattr(services.requests, "get", fake_get)
    services._qf_token.update(value=None, exp=0)
    first = client.get("/api/v1/quran/words/2:255?lang=tr").json
    second = client.get("/api/v1/quran/words/2:255?lang=tr").json
    assert first == second and calls["n"] == 1
    assert first["words"] == [{"position": 1, "arabic": "ٱللَّهُ", "meaning": "Allah", "meaning_language": "turkish",
                               "transliteration": None}]
    assert client.get("/api/v1/quran/words/999:1").status_code in (200, 400)
    assert client.get("/api/v1/quran/words/abc").status_code == 400
