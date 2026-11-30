import time

import pytest

import qiblio_server.api as api
from qiblio_server import db
from conftest import api_register


def auth(token):
    return {"Authorization": f"Bearer {token}"}


def play_response(state="SUBSCRIPTION_STATE_ACTIVE", days=30, test=False, acked=False, product="qiblio_premium_monthly"):
    expiry = time.strftime("%Y-%m-%dT%H:%M:%S.000Z", time.gmtime(time.time() + days * 86400))
    body = {"subscriptionState": state, "latestOrderId": "GPA.1234",
            "acknowledgementState": "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED" if acked else "ACKNOWLEDGEMENT_STATE_PENDING",
            "lineItems": [{"productId": product, "expiryTime": expiry, "autoRenewingPlan": {"autoRenewEnabled": True}}]}
    if test:
        body["testPurchase"] = {}
    return body


@pytest.fixture()
def play(app, monkeypatch, tmp_path):
    key = tmp_path / "sa.json"
    key.write_text("{}")
    cfg = app.config["QIBLIO"]
    cfg.play_package_name, cfg.play_service_account_file = "com.qiblio.app", str(key)
    state = {"response": play_response(), "acks": 0}
    monkeypatch.setattr(api, "play_get_subscription", lambda c, token: state["response"])

    def ack(c, product, token):
        state["acks"] += 1

    monkeypatch.setattr(api, "play_acknowledge", ack)
    return state


TOKEN = "purchase-token-abcdefghijklmnop"


def verify(client, token, product="qiblio_premium_monthly", purchase_token=TOKEN):
    return client.post("/api/v1/purchases/verify", json={"product_id": product, "purchase_token": purchase_token},
                       headers=auth(token))


def test_billing_not_configured(client):
    token = api_register(client)
    r = verify(client, token)
    assert r.status_code == 503 and r.json["error"] == "billing_not_configured"
    assert client.get("/api/v1/entitlement", headers=auth(token)).json["premium"] is False


def test_active_subscription_grants_premium_and_is_acknowledged(app, client, play):
    token = api_register(client)
    r = verify(client, token)
    assert r.status_code == 200 and r.json["entitlement"]["premium"] is True
    assert play["acks"] == 1
    with app.app_context():
        row = db.one("SELECT * FROM purchases")
        assert TOKEN not in (row["token_enc"] or "") and row["acknowledged"] == 1
    # status, history and renewal info are reported to the app
    me = client.get("/api/v1/me", headers=auth(token)).json
    assert me["entitlement"]["auto_renewing"] is True and me["purchases"][0]["product_id"] == "qiblio_premium_monthly"


def test_test_purchases_are_rejected_in_live_mode(app, client, play):
    play["response"] = play_response(test=True)
    token = api_register(client)
    r = verify(client, token)
    assert r.status_code == 403 and r.json["error"] == "test_purchase_rejected"
    assert client.get("/api/v1/entitlement", headers=auth(token)).json["premium"] is False
    app.config["QIBLIO"].allow_test_purchases = True
    r = verify(client, token)
    assert r.status_code == 200 and r.json["entitlement"]["is_test"] is True


def test_canceled_until_expiry_and_expired(app, client, play):
    token = api_register(client)
    play["response"] = play_response(state="SUBSCRIPTION_STATE_CANCELED", days=5, acked=True)
    assert verify(client, token).json["entitlement"]["premium"] is True
    play["response"] = play_response(state="SUBSCRIPTION_STATE_EXPIRED", days=-1, acked=True)
    assert verify(client, token).json["entitlement"]["premium"] is False


def test_unknown_product_and_token_reuse(app, client, play):
    token = api_register(client)
    assert verify(client, token, product="bedava_premium").status_code == 400
    assert verify(client, token).status_code == 200
    other = api_register(client, email="baska@example.com")
    assert verify(client, other).status_code == 409


def test_manual_grant_is_labelled(app, client):
    from conftest import PASSWORD, login, make_admin, post

    token = api_register(client)
    make_admin(app)
    login(client)
    post(client, "/admin/premium/grant", {"email": "kul@example.com", "days": "7", "reason": "beta",
                                          "current_password": PASSWORD}, token_page="/admin/premium")
    ent = client.get("/api/v1/entitlement", headers=auth(token)).json
    assert ent["premium"] is True and ent["source"] == "manual_grant"


def _expire_stored_period(app):
    with app.app_context():
        db.execute("UPDATE purchases SET expires_at = ?, last_verified_at = ?",
                   (int(time.time()) - 60, int(time.time()) - 7200))


def test_expired_auto_renewing_subscription_is_rechecked_with_google_play(app, client, play, monkeypatch):
    import qiblio_server.services as services

    token = api_register(client)
    assert verify(client, token).status_code == 200
    _expire_stored_period(app)  # the stored period ended; Google Play renewed the subscription meanwhile
    calls = {"n": 0}

    def renewed(cfg, purchase_token):
        calls["n"] += 1
        assert purchase_token == TOKEN  # decrypted from the encrypted copy
        return play_response(days=30, acked=True)

    monkeypatch.setattr(services, "play_get_subscription", renewed)
    ent = client.get("/api/v1/entitlement", headers=auth(token)).json
    assert ent["premium"] is True and ent["expires_at"] > time.time() and calls["n"] == 1
    client.get("/api/v1/entitlement", headers=auth(token))
    assert calls["n"] == 1  # up to date again: no further Google Play calls


def test_failed_renewal_check_keeps_state_and_is_retried_at_most_hourly(app, client, play, monkeypatch):
    import qiblio_server.services as services

    token = api_register(client)
    verify(client, token)
    _expire_stored_period(app)
    calls = {"n": 0}

    def unavailable(cfg, purchase_token):
        calls["n"] += 1
        raise services.ServiceError("play_error", "Google Play hatası (500).")

    monkeypatch.setattr(services, "play_get_subscription", unavailable)
    assert client.get("/api/v1/entitlement", headers=auth(token)).json["premium"] is False
    assert client.get("/api/v1/entitlement", headers=auth(token)).status_code == 200
    assert calls["n"] == 1


def test_active_subscription_is_rechecked_daily_and_revocation_ends_premium(app, client, play, monkeypatch):
    import qiblio_server.services as services

    token = api_register(client)
    verify(client, token)
    calls = {"n": 0}

    def revoked(cfg, purchase_token):
        calls["n"] += 1
        return play_response(state="SUBSCRIPTION_STATE_EXPIRED", days=-1, acked=True)

    monkeypatch.setattr(services, "play_get_subscription", revoked)
    assert client.get("/api/v1/entitlement", headers=auth(token)).json["premium"] is True
    assert calls["n"] == 0  # verified moments ago: no extra Google Play call
    with app.app_context():
        db.execute("UPDATE purchases SET last_verified_at = ?", (int(time.time()) - 2 * 86400,))
    assert client.get("/api/v1/entitlement", headers=auth(token)).json["premium"] is False
    assert calls["n"] == 1
