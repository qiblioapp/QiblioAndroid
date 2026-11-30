"""Tests for the 2026 development round: Mevlid premium module, quote content type, quiz rules, feedback kinds."""
import io

import pytest

from qiblio_server import db
from qiblio_server.content_types import CONTENT_TYPES, validate
from conftest import api_register, login, make_admin, post


def auth(token):
    return {"Authorization": f"Bearer {token}"}


def mevlid_form(**overrides):
    data = {"title": "Velâdet Bahri", "sort_order": "2", "text": "Metin", "text_source": "Kamu malı neşir",
            "performer": "Hafız", "rights_holder": "Kayıt sahibi", "license": "Yazılı kullanım izni",
            "source_url": "https://example.org/izin", "attribution": "Kayıt: Hafız, izinle", "premium": "1"}
    data.update(overrides)
    return data


def publish_mevlid(app, client, **overrides):
    make_admin(app)
    login(client)
    r = post(client, "/admin/mevlid/new", {**mevlid_form(**overrides), "file": (io.BytesIO(b"ID3" + b"\0" * 64), "m.mp3")},
             token_page="/admin/mevlid/new", content_type="multipart/form-data")
    assert r.status_code == 302, r.text
    with app.app_context():
        row = db.one("SELECT * FROM mevlid_sections ORDER BY id DESC LIMIT 1")
    path = f"/admin/mevlid/{row['id']}"
    post(client, f"{path}/action", {"action": "submit"}, token_page=path)
    post(client, f"{path}/action", {"action": "approve"}, token_page=path)
    return row["id"]


def test_mevlid_requires_rights_information(app, client):
    make_admin(app)
    login(client)
    r = post(client, "/admin/mevlid/new", mevlid_form(license="Bilinmiyor"), token_page="/admin/mevlid/new")
    assert "Lisans listeden seçilmeli" in r.text
    r = post(client, "/admin/mevlid/new", mevlid_form(rights_holder=""), token_page="/admin/mevlid/new")
    assert "Hak sahibi zorunludur" in r.text
    r = post(client, "/admin/mevlid/new", mevlid_form(source_url="yok"), token_page="/admin/mevlid/new")
    assert "sayfa bağlantısı zorunludur" in r.text
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM mevlid_sections") == 0


def test_mevlid_is_free_when_premium_is_off(app, client):
    sid = publish_mevlid(app, client)
    listing = client.get("/api/v1/mevlid").json
    section = [s for s in listing["sections"] if s["id"] == sid][0]
    assert listing["premium_active"] is False
    assert section["locked"] is False and section["text"] == "Metin" and section["rights_holder"] == "Kayıt sahibi"
    stream = client.get(f"/api/v1/mevlid/{sid}/stream").json
    audio = client.get(stream["url"])
    assert audio.status_code == 200 and audio.data.startswith(b"ID3")
    # A tampered or expired link is refused.
    assert client.get(stream["url"].replace("sig=", "sig=0")).status_code == 403
    assert client.get(f"/api/v1/mevlid/{sid}/audio?exp=1&sig=abc").status_code == 403


def test_mevlid_premium_needs_verified_entitlement(app, client):
    sid = publish_mevlid(app, client)
    # Premium on with Play verification available (no real Google Play account in tests).
    from qiblio_server import api as api_module
    original = api_module._premium_system_active
    api_module._premium_system_active = lambda: True
    try:
        anonymous = client.get("/api/v1/mevlid").json["sections"][0]
        assert anonymous["locked"] is True and anonymous["text"] is None
        assert client.get(f"/api/v1/mevlid/{sid}/stream").status_code == 401
        token = api_register(client)
        assert client.get(f"/api/v1/mevlid/{sid}/stream", headers=auth(token)).json["error"] == "premium_required"
        with app.app_context():
            uid = db.scalar("SELECT id FROM app_users WHERE email='kul@example.com'")
            db.execute("INSERT INTO entitlement_grants(user_id, reason, granted_by, created_at) VALUES(?,?,?,?)",
                       (uid, "test", None, db.now()))
        unlocked = client.get("/api/v1/mevlid", headers=auth(token)).json["sections"][0]
        assert unlocked["locked"] is False and unlocked["text"] == "Metin"
        assert client.get(f"/api/v1/mevlid/{sid}/stream", headers=auth(token)).status_code == 200
    finally:
        api_module._premium_system_active = original


def test_quote_photo_needs_a_licence():
    ctype = CONTENT_TYPES["quote"]
    base = {"kind": "quran", "text": "Kalpler ancak Allah'ı anmakla huzur bulur.", "reference": "Ra'd 13:28", "theme": "mountains"}
    _, errors = validate(ctype, base)
    assert errors == []
    _, errors = validate(ctype, {**base, "image_url": "https://example.org/a.jpg"})
    assert any("lisans" in e for e in errors)
    _, errors = validate(ctype, {**base, "image_url": "https://example.org/a.jpg", "image_license": "CC0 1.0",
                                 "image_author": "Fotoğrafçı", "image_source_url": "https://example.org/lisans"})
    assert errors == []
    _, errors = validate(ctype, {**base, "theme": "horses"})
    assert any("Atlar" in e for e in errors)


def test_quiz_questions_need_four_options_and_a_source():
    ctype = CONTENT_TYPES["quiz"]
    good = {"category": "worship", "question": "Sabah namazının farzı kaç rekattır?", "options": "2\n3\n4\n5", "correct": "1",
            "explanation": "İki rekattır.", "source": "Diyanet İlmihal I", "difficulty": "easy"}
    _, errors = validate(ctype, good)
    assert errors == []
    _, errors = validate(ctype, {**good, "options": "2\n3\n4"})
    assert any("4 seçenek" in e for e in errors)
    _, errors = validate(ctype, {**good, "source": ""})
    assert errors
    _, errors = validate(ctype, {**good, "options": "2\n2\n4\n5"})
    assert any("farklı" in e for e in errors)


def test_feedback_categories(client):
    for kind in ("wish", "idea", "complaint", "bug"):
        r = client.post("/api/v1/feedback", json={"kind": kind, "message": f"Deneme {kind} mesajı"})
        assert r.status_code == 201, r.json
    assert client.post("/api/v1/feedback", json={"kind": "spam", "message": "Deneme mesajı"}).status_code == 400


def test_dua_categories_match_the_app():
    """Panel duas are shown under the app's topic with the same key, so both lists must stay identical."""
    import os
    import re

    from qiblio_server.content_types import DUA_CATEGORIES

    kt = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "java", "com", "qiblio", "app",
                      "data", "catalog", "DuaCategories.kt")
    if not os.path.isfile(kt):
        pytest.skip("app sources not present (server deployed on its own)")
    app_keys = set(re.findall(r'"([a-z_]+)"\s+to\s+listOf', open(kt, encoding="utf-8").read()))
    assert app_keys == {key for key, _ in DUA_CATEGORIES}
