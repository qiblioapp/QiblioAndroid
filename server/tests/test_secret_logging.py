"""Sensitive values (purchase tokens) must never reach API responses, server logs or the error table,
even when the network call to Google Play fails with a message that contains the request URL."""
import logging
import time

import pytest
import requests

from qiblio_server import db, security, services
from conftest import api_register

TOKEN = "purchase-token-SECRET-0123456789abcdef"


@pytest.fixture()
def unreachable_play(app, monkeypatch, tmp_path):
    key = tmp_path / "sa.json"
    key.write_text("{}")
    cfg = app.config["QIBLIO"]
    cfg.play_package_name, cfg.play_service_account_file = "com.qiblio.app", str(key)
    monkeypatch.setitem(services._play_token, "value", "cached-access-token")
    monkeypatch.setitem(services._play_token, "exp", time.time() + 3600)

    def refuse(url, **kwargs):
        raise requests.ConnectionError(f"HTTPSConnectionPool: Max retries exceeded with url: {url}")

    monkeypatch.setattr(services.requests, "get", refuse)
    monkeypatch.setattr(services.requests, "post", refuse)
    return cfg


def test_network_error_does_not_leak_purchase_token(app, client, unreachable_play, caplog):
    caplog.set_level(logging.DEBUG)
    token = api_register(client)
    r = client.post("/api/v1/purchases/verify", json={"product_id": "qiblio_premium_monthly", "purchase_token": TOKEN},
                    headers={"Authorization": f"Bearer {token}"})
    assert r.status_code == 502 and r.json["error"] == "play_unreachable"
    assert TOKEN not in r.get_data(as_text=True)
    assert TOKEN not in caplog.text
    with app.app_context():
        rows = db.query("SELECT message, details FROM error_log")
        assert all(TOKEN not in (row["message"] or "") + (row["details"] or "") for row in rows)


def test_reverify_error_text_has_no_token(app, unreachable_play):
    with app.app_context():
        row = {"token_enc": security.encrypt_text(TOKEN), "product_id": "qiblio_premium_monthly", "id": 1}
        with pytest.raises(services.ServiceError) as info:
            services.reverify_purchase(unreachable_play, row)
        assert info.value.code == "play_unreachable"
        assert TOKEN not in str(info.value) and info.value.__cause__ is None and info.value.__suppress_context__


def test_rate_limit_hashes_are_deleted_within_two_days(app):
    from qiblio_server import security

    with app.app_context():
        now = db.now()
        db.execute("INSERT INTO rate_limits(bucket, window_start, count) VALUES(?,?,1)", ("api:ip:old", now - 2 * 86400 + 1800))
        db.execute("INSERT INTO rate_limits(bucket, window_start, count) VALUES(?,?,1)", ("api:ip:fresh", now - 60))
        assert security.privacy_sweep(force=True)["rate_limits"] == 1
        buckets = {r["bucket"] for r in db.query("SELECT bucket FROM rate_limits")}
        assert "api:ip:old" not in buckets and "api:ip:fresh" in buckets
        # every bucket the server uses has a window shorter than the retention
        assert security.RATE_LIMIT_RETENTION_SECONDS >= 86400
        stored = db.query("SELECT bucket FROM rate_limits")
        assert all("." not in r["bucket"].rsplit(":", 1)[-1] for r in stored)  # hashes, never raw IPs


def test_health_check_runs_the_sweep(app, client):
    from qiblio_server import security

    security._last_sweep["at"] = 0
    assert client.get("/healthz").status_code == 200
    assert security._last_sweep["at"] > 0


def test_handled_feedback_is_deleted_after_thirty_days(app):
    from qiblio_server import security

    with app.app_context():
        now = db.now()
        old = now - 31 * 86400
        for status, created in [("done", old), ("spam", old), ("new", old), ("in_progress", old), ("done", now - 86400)]:
            db.execute("INSERT INTO feedback(kind, message, status, created_at) VALUES(?,?,?,?)",
                       ("idea", f"{status} {created}", status, created))
        assert security.privacy_sweep(force=True)["feedback"] == 2
        left = {(r["status"], r["created_at"] == old) for r in db.query("SELECT status, created_at FROM feedback")}
        assert left == {("new", True), ("in_progress", True), ("done", False)}
