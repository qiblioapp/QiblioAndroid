"""Every admin page opens without an error for a super admin, with the bundled seed content loaded by the `app`
fixture: all parameter-free pages, every content type's list and form, and the edit and preview page of the first
item of each seeded type (covers the 2.1.0 pages: Mevlid, religious quotes)."""
import re

from conftest import login, make_admin


def _admin_get_pages(app):
    pages = []
    for rule in app.url_map.iter_rules():
        path = str(rule.rule)
        if not path.startswith("/admin") or "GET" not in rule.methods or rule.arguments:
            continue
        if path.endswith(("/logout", "/login")) or "download" in path or "export" in path:
            continue
        pages.append(path)
    return sorted(set(pages))


def _content_pages(app):
    """List and "new" form of every content type, plus edit and preview of the first item of each type."""
    from qiblio_server import db
    from qiblio_server.content_types import CONTENT_TYPES

    pages = []
    for key in CONTENT_TYPES:
        pages += [f"/admin/content/{key}", f"/admin/content/{key}/new"]
        with app.app_context():
            item = db.one("SELECT id FROM content_items WHERE type = ? ORDER BY id LIMIT 1", (key,))
        if item:
            pages += [f"/admin/content/{key}/{item['id']}", f"/admin/content/{key}/{item['id']}/preview"]
    return pages


def test_every_admin_page_opens(app, client):
    make_admin(app)
    login(client)
    pages = _admin_get_pages(app) + _content_pages(app)
    assert "/admin/mevlid" in pages and "/admin/content/quote" in pages
    failures = []
    for path in pages:
        r = client.get(path)
        if r.status_code not in (200, 302) or re.search(r"Traceback|Internal Server Error", r.text):
            failures.append(f"{path}: {r.status_code}")
    assert not failures, failures
    assert len(pages) >= 50, len(pages)
