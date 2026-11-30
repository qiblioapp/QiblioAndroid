import json

from qiblio_server import db
from conftest import first_item, login, make_admin, post

ARTICLE = {"title": "Deneme içeriği", "lang": "tr", "category": "concepts", "order": "1", "summary": "Özet",
           "body": "Birinci paragraf.\n\n## Başlık\nİkinci", "sources": "Kur'ân-ı Kerîm | https://quran.com/2/255"}


def new_article(client, **overrides):
    data = {**ARTICLE, **overrides}
    r = post(client, "/admin/content/article/new", data, token_page="/admin/content/article/new")
    assert r.status_code == 302, r.text[:400]
    return int(r.headers["Location"].rstrip("/").split("/")[-1])


def act(client, item_id, action, **extra):
    path = f"/admin/content/article/{item_id}"
    return post(client, f"{path}/action", {"action": action, **extra}, token_page=path)


def api_ids(client, since=0):
    body = client.get(f"/api/v1/content?since={since}").json
    return {i["id"]: i for i in body["items"]}, body["removed"], body["next_since"]


def test_seed_content_is_not_published(app, client):
    items, removed, _ = api_ids(client)
    assert items == {} and removed == []
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM content_items WHERE status='review'") > 100


def test_full_workflow(app, client):
    make_admin(app)
    login(client)
    item_id = new_article(client)
    assert item_id not in api_ids(client)[0]
    act(client, item_id, "approve")  # draft cannot be published directly
    assert item_id not in api_ids(client)[0]
    act(client, item_id, "submit")
    act(client, item_id, "approve")
    items, _, since = api_ids(client)
    assert items[item_id]["title"] == "Deneme içeriği" and items[item_id]["version"] == 2
    # Editing a published item keeps serving the approved version
    path = f"/admin/content/article/{item_id}"
    post(client, path, {**ARTICLE, "title": "Değişmiş başlık"}, token_page=path)
    with app.app_context():
        assert db.scalar("SELECT status FROM content_items WHERE id=?", (item_id,)) == "draft"
    assert api_ids(client)[0][item_id]["title"] == "Deneme içeriği"
    act(client, item_id, "submit")
    act(client, item_id, "approve")
    items, _, since2 = api_ids(client)
    assert items[item_id]["title"] == "Değişmiş başlık" and since2 >= since
    # Unpublish needs explicit confirmation, then appears in `removed`
    act(client, item_id, "unpublish")
    assert item_id in api_ids(client)[0]
    act(client, item_id, "unpublish", confirm_unpublish="1")
    items, removed, _ = api_ids(client)
    assert item_id not in items and item_id in removed
    with app.app_context():
        actions = [r["action"] for r in db.query("SELECT action FROM audit_log WHERE target=?", (f"article#{item_id}",))]
        assert {"content.create", "content.submit", "content.approve", "content.unpublish"} <= set(actions)
        assert db.scalar("SELECT COUNT(*) FROM content_revisions WHERE item_id=?", (item_id,)) >= 6


def test_reject_requires_note_and_returns_to_draft(app, client):
    make_admin(app)
    login(client)
    item_id = new_article(client)
    act(client, item_id, "submit")
    act(client, item_id, "reject", note="")
    with app.app_context():
        assert db.scalar("SELECT status FROM content_items WHERE id=?", (item_id,)) == "review"
    act(client, item_id, "reject", note="Kaynak eksik")
    with app.app_context():
        row = db.one("SELECT * FROM content_items WHERE id=?", (item_id,))
        assert row["status"] == "draft" and row["review_note"] == "Kaynak eksik"


def test_religious_content_requires_sources(app, client):
    make_admin(app)
    login(client)
    r = post(client, "/admin/content/article/new", {**ARTICLE, "sources": ""}, token_page="/admin/content/article/new")
    assert r.status_code == 200 and "en az bir kaynak" in r.text


def test_nuzul_rules(app, client):
    make_admin(app)
    login(client)
    base = {"title": "", "lang": "tr", "surah": "2", "ayah": "255", "explanation": "Açıklama",
            "sources": "Kur'ân-ı Kerîm", "group_key": "test-ayah"}
    r = post(client, "/admin/content/ayah_note/new", {**base, "nuzul_status": "unknown", "nuzul": "uydurma bilgi"},
             token_page="/admin/content/ayah_note/new")
    assert "girilemez" in r.text
    r = post(client, "/admin/content/ayah_note/new", {**base, "nuzul_status": "known", "nuzul": ""},
             token_page="/admin/content/ayah_note/new")
    assert "nüzul bilgisini yazın" in r.text
    r = post(client, "/admin/content/ayah_note/new", {**base, "ayah": "300", "nuzul_status": "unknown"},
             token_page="/admin/content/ayah_note/new")
    assert "286 ayet var" in r.text or "aralığında" in r.text
    r = post(client, "/admin/content/ayah_note/new", {**base, "surah": "112", "ayah": "5", "nuzul_status": "unknown"},
             token_page="/admin/content/ayah_note/new")
    assert "4 ayet var" in r.text


def test_hadith_grade_needs_source(app, client):
    make_admin(app)
    login(client)
    data = {"title": "Test", "lang": "tr", "collection": "bukhari", "number": "1", "arabic": "نص", "translation": "Metin",
            "context_status": "unknown", "grade": "sahih", "grade_source": "", "sources": "Buhârî"}
    r = post(client, "/admin/content/hadith/new", data, token_page="/admin/content/hadith/new")
    assert "Sıhhat derecesini veren" in r.text


def test_four_eyes_principle(app, client):
    make_admin(app)
    with app.app_context():
        db.set_setting("four_eyes", True, None)
    login(client)
    item_id = new_article(client)
    act(client, item_id, "submit")
    act(client, item_id, "approve")
    assert item_id not in api_ids(client)[0]


def test_xss_is_escaped_in_preview(app, client):
    make_admin(app)
    login(client)
    item_id = new_article(client, title="<script>alert(1)</script>", body="<img src=x onerror=alert(1)>")
    r = client.get(f"/admin/content/article/{item_id}/preview")
    assert "<script>alert(1)</script>" not in r.text and "&lt;script&gt;" in r.text
    assert "<img src=x" not in r.text


def test_revert_restores_old_revision(app, client):
    make_admin(app)
    login(client)
    item_id = new_article(client)
    path = f"/admin/content/article/{item_id}"
    post(client, path, {**ARTICLE, "title": "İkinci"}, token_page=path)
    with app.app_context():
        first_rev = db.scalar("SELECT id FROM content_revisions WHERE item_id=? ORDER BY id LIMIT 1", (item_id,))
    post(client, f"{path}/revert/{first_rev}", {}, token_page=path)
    with app.app_context():
        assert db.scalar("SELECT title FROM content_items WHERE id=?", (item_id,)) == "Deneme içeriği"


def test_translation_flow_and_coverage(app, client):
    make_admin(app)
    login(client)
    src = first_item(app, "article")
    page = client.get(f"/admin/content/article/new?translate_from={src['id']}&lang=en")
    assert src["group_key"] in page.text
    r = client.get("/admin/translations?type=article")
    assert r.status_code == 200 and "0/" in r.text


def test_import_never_publishes(app, client):
    make_admin(app)
    login(client)
    payload = {"items": [{"type": "article", "lang": "en", "title": "Imported", "group": "imp-1",
                          "data": {"category": "faq", "body": "Text"}, "sources": [{"title": "Src"}]}]}
    import io

    r = post(client, "/admin/import/content", {"file": (io.BytesIO(json.dumps(payload).encode()), "x.json")},
             token_page="/admin/backups", content_type="multipart/form-data")
    assert r.status_code == 302
    with app.app_context():
        row = db.one("SELECT * FROM content_items WHERE group_key='imp-1'")
        assert row["status"] == "review" and row["published_snapshot"] is None


def test_publish_button_only_shown_when_publishing_is_possible(app, client):
    make_admin(app)
    login(client)
    item_id = new_article(client)
    page = client.get(f"/admin/content/article/{item_id}").text
    assert "İncelemeye gönder" in page and "Onayla ve yayınla" not in page
    act(client, item_id, "submit")
    page = client.get(f"/admin/content/article/{item_id}").text
    assert "Onayla ve yayınla" in page and "Düzeltme için geri gönder" in page
    # With direct publishing allowed in the settings, drafts can be approved straight away.
    with app.app_context():
        db.set_setting("allow_direct_publish", True, None)
    draft_id = new_article(client, title="İkinci içerik")
    assert "Onayla ve yayınla" in client.get(f"/admin/content/article/{draft_id}").text
    act(client, draft_id, "approve")
    assert draft_id in api_ids(client)[0]
