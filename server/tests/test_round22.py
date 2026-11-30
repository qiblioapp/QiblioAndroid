"""Tests for the 2.2 round: licensed quote photos (§5) and Mevlid access modes (§25)."""
from qiblio_server.content_types import CONTENT_TYPES, photo_is_4k, validate


def photo(**overrides):
    data = {"theme": "mountains", "image_url": "https://cdn.example.org/dag.jpg", "image_source": "unsplash",
            "image_license": "Unsplash License", "image_author": "Fotoğrafçı Adı",
            "image_source_url": "https://unsplash.com/photos/abc", "image_width": "6000", "image_height": "4000"}
    data.update(overrides)
    return data


def test_quote_photo_accepts_a_licensed_high_resolution_photo():
    data, errors = validate(CONTENT_TYPES["quote_photo"], photo())
    assert errors == []
    assert photo_is_4k(data)
    assert CONTENT_TYPES["quote_photo"].religious is False


def test_quote_photo_licence_must_match_its_source():
    _, errors = validate(CONTENT_TYPES["quote_photo"], photo(image_source="pexels"))
    assert any("Pexels License" in e for e in errors)
    _, errors = validate(CONTENT_TYPES["quote_photo"], photo(image_source="pixabay", image_license="Pixabay Content License"))
    assert errors == []


def test_quote_photo_rejects_share_alike_low_resolution_and_http():
    _, errors = validate(CONTENT_TYPES["quote_photo"], photo(image_source="other", image_license="CC BY-SA 4.0"))
    assert any("BY-SA" in e for e in errors)
    _, errors = validate(CONTENT_TYPES["quote_photo"], photo(image_width="1280", image_height="720"))
    assert any("Çözünürlük" in e for e in errors)
    _, errors = validate(CONTENT_TYPES["quote_photo"], photo(image_url="http://cdn.example.org/a.jpg"))
    assert any("https" in e for e in errors)
    data, errors = validate(CONTENT_TYPES["quote_photo"], photo(image_width="2400", image_height="1600"))
    assert errors == [] and not photo_is_4k(data)


def test_quote_photo_requires_author_and_proof_page():
    _, errors = validate(CONTENT_TYPES["quote_photo"], photo(image_author="", image_source_url=""))
    assert len(errors) >= 2


def test_panel_quote_rejects_share_alike_photo():
    base = {"kind": "quran", "text": "Kalpler ancak Allah'ı anmakla huzur bulur.", "reference": "Ra'd 13:28",
            "theme": "mountains", "image_url": "https://example.org/a.jpg", "image_author": "Fotoğrafçı",
            "image_source_url": "https://example.org/lisans"}
    _, errors = validate(CONTENT_TYPES["quote"], {**base, "image_license": "CC BY-SA 4.0"})
    assert any("BY-SA" in e for e in errors)
    _, errors = validate(CONTENT_TYPES["quote"], {**base, "image_license": "Pixabay Content License"})
    assert errors == []


# ------------------------------------------------------------------ §25 Mevlid access modes
import pytest  # noqa: E402

from qiblio_server import access, db  # noqa: E402
from conftest import api_register, login, make_admin, post  # noqa: E402
from test_round2026 import auth, publish_mevlid  # noqa: E402


def viewer(user_id=1, entitled=False, groups=(), fail=False):
    def ent(_uid):
        if fail:
            raise RuntimeError("db down")
        return entitled
    return access.Viewer(user_id, ent, lambda _uid, wanted: bool(set(groups) & set(wanted)))


def test_access_modes_decide_on_the_server():
    free, section = access.Policy("free"), access.Policy("section")
    premium, grp = access.Policy("premium"), access.Policy("groups", (7,), include_premium=False)
    anon = access.Viewer(None, lambda _u: True, lambda _u, _g: True)
    assert access.decide(free, True, True, anon) == (True, None)
    # default mode keeps the earlier behaviour
    assert access.decide(section, True, False, viewer()) == (True, None)
    assert access.decide(section, False, True, viewer()) == (True, None)
    assert access.decide(section, True, True, viewer()) == (False, access.REASON_PREMIUM)
    assert access.decide(section, True, True, viewer(entitled=True)) == (True, None)
    # premium-only ignores the per-section flag and the premium switch
    assert access.decide(premium, False, False, viewer()) == (False, access.REASON_PREMIUM)
    assert access.decide(premium, False, False, anon)[0] is False
    assert access.decide(premium, False, False, viewer(entitled=True)) == (True, None)
    # groups
    assert access.decide(grp, True, True, viewer(groups=(7,))) == (True, None)
    assert access.decide(grp, True, True, viewer(groups=(8,), entitled=True)) == (False, access.REASON_GROUP)
    with_premium = access.Policy("groups", (7,), include_premium=True)
    assert access.decide(with_premium, True, True, viewer(groups=(8,), entitled=True)) == (True, None)


def test_access_fails_closed_and_tolerates_bad_settings():
    assert access.decide(access.Policy("premium"), True, True, viewer(fail=True)) == (False, access.REASON_ERROR)
    assert access.parse_policy("everyone", None, "yes") == access.Policy("section", (), True)
    assert access.parse_policy("groups", ["3", 2, -1, "x", True, 2], False) == access.Policy("groups", (2, 3), False)
    # groups mode without any group: nobody but (optionally) premium users
    empty = access.parse_policy("groups", "not-a-list", False)
    assert access.decide(empty, True, True, viewer(entitled=True)) == (False, access.REASON_GROUP)


def test_entitlement_is_looked_up_once_per_request():
    calls = []
    v = access.Viewer(5, lambda uid: calls.append(uid) or True, lambda _u, _g: False)
    for _ in range(4):
        access.decide(access.Policy("premium"), True, True, v)
    assert calls == [5]


def _set_access(client, **form):
    return post(client, "/admin/mevlid/access", form, token_page="/admin/mevlid")


def test_admin_can_switch_mevlid_access_without_an_app_update(app, client):
    sid = publish_mevlid(app, client)
    token = api_register(client)
    # premium only: anonymous and non-premium users are locked out, the stream link is refused
    assert _set_access(client, mode="premium").status_code == 302
    listing = client.get("/api/v1/mevlid", headers=auth(token)).json
    section = [s for s in listing["sections"] if s["id"] == sid][0]
    assert listing["access_mode"] == "premium" and section["locked"] is True and section["text"] is None
    assert section["lock_reason"] == "premium"
    assert client.get(f"/api/v1/mevlid/{sid}/stream", headers=auth(token)).json["error"] == "premium_required"
    assert client.get(f"/api/v1/mevlid/{sid}/stream").status_code == 401
    # free for everyone, also without an account
    _set_access(client, mode="free")
    assert client.get("/api/v1/mevlid").json["sections"][0]["locked"] is False
    assert client.get(f"/api/v1/mevlid/{sid}/stream").status_code == 200
    with app.app_context():
        actions = [r["action"] for r in db.query("SELECT action FROM audit_log WHERE action = 'mevlid.access'")]
    assert len(actions) == 2


def test_group_access_and_group_management(app, client):
    sid = publish_mevlid(app, client)
    token = api_register(client)
    # groups mode needs at least one group
    r = _set_access(client, mode="groups")
    assert r.status_code == 302
    with app.app_context():
        assert db.get_setting("mevlid_access_mode", "section") == "section"
    r = post(client, "/admin/user-groups", {"name": "Kurs öğrencileri", "description": "Cuma kursu"}, token_page="/admin/user-groups")
    assert r.status_code == 302
    with app.app_context():
        gid = db.scalar("SELECT id FROM app_user_groups WHERE name = 'Kurs öğrencileri'")
    assert _set_access(client, mode="groups", groups=str(gid)).status_code == 302
    locked = client.get("/api/v1/mevlid", headers=auth(token)).json["sections"][0]
    assert locked["locked"] is True and locked["lock_reason"] == "group"
    assert client.get(f"/api/v1/mevlid/{sid}/stream", headers=auth(token)).json["error"] == "group_required"
    page = f"/admin/user-groups/{gid}"
    post(client, f"{page}/action", {"action": "add_member", "email": "KUL@example.com"}, token_page=page)
    unlocked = client.get("/api/v1/mevlid", headers=auth(token)).json["sections"][0]
    assert unlocked["locked"] is False and unlocked["text"] == "Metin"
    assert client.get(f"/api/v1/mevlid/{sid}/stream", headers=auth(token)).status_code == 200
    assert "kul@example.com" in client.get(page).text
    # deleting the group removes it from the access setting; members lose access (safe default)
    post(client, f"{page}/action", {"action": "delete", "confirm": "SİL"}, token_page=page)
    with app.app_context():
        assert db.get_setting("mevlid_access_groups", None) == []
        logged = {r["action"] for r in db.query("SELECT action FROM audit_log")}
    assert {"group.create", "group.add_member", "group.delete", "mevlid.access"} <= logged
    assert client.get("/api/v1/mevlid", headers=auth(token)).json["sections"][0]["locked"] is True


def test_editors_cannot_manage_access_or_groups(app, client):
    make_admin(app, username="editor1", role="editor")
    login(client, username="editor1")
    assert client.get("/admin/user-groups").status_code in (302, 403)
    r = client.post("/admin/mevlid/access", data={"mode": "free"})
    assert r.status_code in (302, 400, 403)
    with app.app_context():
        assert db.get_setting("mevlid_access_mode", "section") == "section"
