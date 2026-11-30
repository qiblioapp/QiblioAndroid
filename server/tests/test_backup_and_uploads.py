import io

from qiblio_server import db
from conftest import PASSWORD, login, make_admin, post


def test_backup_create_download_and_restore(app, client):
    make_admin(app)
    login(client)
    post(client, "/admin/backups/create", {}, token_page="/admin/backups")
    page = client.get("/admin/backups").text
    import re

    name = re.search(r"<code>(qiblio-[0-9-]+-elle\.db)</code>", page).group(1)
    r = client.get(f"/admin/backups/{name}/download")
    assert r.status_code == 200 and r.data[:15] == b"SQLite format 3"
    assert client.get("/admin/backups/..%2Fqiblio.db/download").status_code == 404
    with app.app_context():
        db.execute("DELETE FROM languages WHERE code='bn'")
    # wrong confirmation phrase -> nothing happens
    post(client, "/admin/backups/restore", {"name": name, "current_password": PASSWORD, "confirm": "evet"},
         token_page="/admin/backups")
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM languages WHERE code='bn'") == 0
    r = post(client, "/admin/backups/restore", {"name": name, "current_password": PASSWORD, "confirm": "GERİ YÜKLE"},
             token_page="/admin/backups")
    assert r.status_code == 302
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM languages WHERE code='bn'") == 1
        assert db.scalar("SELECT COUNT(*) FROM audit_log WHERE action='backup.restore'") == 1
        assert db.scalar("SELECT COUNT(*) FROM admin_sessions") == 0  # sessions from the backup are not reused
    assert client.get("/admin/").status_code == 302  # signed out: must log in again
    import os

    assert any("geri-yukleme-oncesi" in f for f in os.listdir(app.config["QIBLIO"].backup_dir))


def test_restore_rejects_foreign_files(app, client):
    make_admin(app)
    login(client)
    r = post(client, "/admin/backups/restore", {"file": (io.BytesIO(b"not a database"), "x.db"),
                                                "current_password": PASSWORD, "confirm": "GERİ YÜKLE"},
             token_page="/admin/backups", content_type="multipart/form-data", follow_redirects=True)
    assert "SQLite" in r.text or "açılamadı" in r.text or "Qıblio yedeği değil" in r.text


def adhan_form(**overrides):
    data = {"title": "Ezan", "reciter": "Müezzin", "license": "CC BY-SA 4.0", "source_url": "https://example.org/ezan",
            "attribution": "Okuyan: Müezzin, CC BY-SA 4.0"}
    data.update(overrides)
    return data


def test_adhan_upload_validation(app, client):
    make_admin(app)
    login(client)
    r = post(client, "/admin/adhans/new", {**adhan_form(), "file": (io.BytesIO(b"<?php echo 1; ?>"), "ezan.mp3")},
             token_page="/admin/adhans/new", content_type="multipart/form-data")
    assert "ses dosyası değil" in r.text
    r = post(client, "/admin/adhans/new", {**adhan_form(license="Bilinmiyor"), "file": (io.BytesIO(b"ID3" + b"\0" * 64), "e.mp3")},
             token_page="/admin/adhans/new", content_type="multipart/form-data")
    assert "Lisans listeden seçilmeli" in r.text
    r = post(client, "/admin/adhans/new", {**adhan_form(), "file": (io.BytesIO(b"ID3" + b"\0" * 64), "../../e.mp3")},
             token_page="/admin/adhans/new", content_type="multipart/form-data")
    assert r.status_code == 302
    with app.app_context():
        row = db.one("SELECT * FROM adhans WHERE title='Ezan'")
        assert row["mime"] == "audio/mpeg" and row["filename"].endswith(".mp3") and ".." not in row["filename"]
        assert row["status"] == "draft"
    path = f"/admin/adhans/{row['id']}"
    post(client, f"{path}/action", {"action": "submit"}, token_page=path)
    post(client, f"{path}/action", {"action": "approve"}, token_page=path)
    cfg = client.get("/api/v1/config").json
    entry = [a for a in cfg["adhans"] if a["title"] == "Ezan"][0]
    assert entry["license"] == "CC BY-SA 4.0" and entry["attribution"]
    audio = client.get(entry["url"])
    assert audio.status_code == 200 and audio.data.startswith(b"ID3")


def test_hijri_correction_validation(app, client):
    make_admin(app)
    login(client)
    post(client, "/admin/hijri", {"region": "TR", "hijri_year": "1449", "hijri_month": "9", "gregorian_start": "2027-05-01",
                                  "source": "test"}, token_page="/admin/hijri")
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM hijri_corrections WHERE hijri_year=1449 AND hijri_month=9") == 0
    post(client, "/admin/hijri", {"region": "TR", "hijri_year": "1449", "hijri_month": "9", "gregorian_start": "2028-01-28",
                                  "source": ""}, token_page="/admin/hijri")
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM hijri_corrections WHERE hijri_year=1449 AND hijri_month=9") == 0
    post(client, "/admin/hijri", {"region": "TR", "hijri_year": "1449", "hijri_month": "9", "gregorian_start": "2028-01-28",
                                  "source": "Diyanet 2028 takvimi"}, token_page="/admin/hijri")
    with app.app_context():
        assert db.scalar("SELECT gregorian_start FROM hijri_corrections WHERE hijri_year=1449 AND hijri_month=9") == "2028-01-28"


def test_prayer_rule_offsets_need_note(app, client):
    make_admin(app)
    login(client)
    post(client, "/admin/prayer", {"country": "de", "city": "Berlin", "off_fajr": "2", "note": ""}, token_page="/admin/prayer")
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM prayer_rules WHERE country='DE'") == 0
    post(client, "/admin/prayer", {"country": "de", "city": "Berlin", "off_fajr": "2", "method": "MUSLIM_WORLD_LEAGUE",
                                   "note": "Yerel cami takvimi", "enabled": "1"}, token_page="/admin/prayer")
    rules = client.get("/api/v1/config").json["prayer_rules"]
    assert {"country": "DE", "city": "Berlin", "method": "MUSLIM_WORLD_LEAGUE", "asr": None, "offsets": {"fajr": 2},
            "note": "Yerel cami takvimi"} in rules


def test_seed_is_idempotent(app):
    from qiblio_server.cli import seed

    with app.app_context():
        before = db.scalar("SELECT COUNT(*) FROM content_items")
        summary = seed()
        assert summary["icerik_incelemede"] == 0 and summary["icerik_hatali"] == 0
        assert db.scalar("SELECT COUNT(*) FROM content_items") == before
