import base64
import sqlite3

from qiblio_server import db, security
from qiblio_server.admin_ops import tabular_month_start
from qiblio_server.content_types import AYAH_COUNTS

# RFC 6238 test secret "12345678901234567890" (SHA1)
RFC_SECRET = base64.b32encode(b"12345678901234567890").decode().rstrip("=")


def test_password_hash_roundtrip_and_salting():
    h1, h2 = security.hash_password("Abc12345xyz!"), security.hash_password("Abc12345xyz!")
    assert h1 != h2 and h1.startswith("scrypt$")
    assert security.verify_password("Abc12345xyz!", h1)
    assert not security.verify_password("abc12345xyz!", h1)
    assert not security.verify_password("x", "bozuk$hash")


def test_password_policy():
    assert security.password_problems("kisa1", 12)
    assert security.password_problems("sadeceharflerdenoluşan", 12)
    assert not security.password_problems("uzun-ve-guclu-2026", 12)


def test_totp_rfc6238_vectors_and_replay_protection():
    assert security.totp_now(RFC_SECRET, at=59) == "287082"
    assert security.totp_now(RFC_SECRET, at=1111111109) == "081804"
    step = security.totp_verify(RFC_SECRET, "081804", 0, at=1111111109)
    assert step == 1111111109 // 30
    assert security.totp_verify(RFC_SECRET, "081804", step, at=1111111109) is None  # replay rejected
    assert security.totp_verify(RFC_SECRET, "000000", 0, at=1111111109) is None
    assert security.totp_verify(RFC_SECRET, "12ab56", 0) is None


def test_encryption_roundtrip(app):
    with app.app_context():
        token = security.encrypt(b"gizli ibadet verisi")
        assert b"gizli" not in token
        assert security.decrypt(token) == b"gizli ibadet verisi"


def test_rate_limit_window(app):
    with app.test_request_context("/", environ_base={"REMOTE_ADDR": "10.0.0.9"}):
        assert not any(security.rate_limited("t:ip", 3, 60) for _ in range(3))
        assert security.rate_limited("t:ip", 3, 60)
        # raw IP never stored in the bucket key
        assert not db.query("SELECT 1 FROM rate_limits WHERE bucket LIKE '%10.0.0.9%'")


def test_parameterized_queries_resist_injection(app, client):
    from conftest import login, make_admin

    make_admin(app)
    login(client)
    r = client.get("/admin/users?q=' OR 1=1; DROP TABLE app_users; --")
    assert r.status_code == 200
    with app.app_context():
        assert db.scalar("SELECT COUNT(*) FROM sqlite_master WHERE name='app_users'") == 1


def test_ayah_counts_total():
    assert len(AYAH_COUNTS) == 114 and sum(AYAH_COUNTS) == 6236


def test_seeded_hijri_corrections_are_plausible(app):
    with app.app_context():
        rows = db.query("SELECT * FROM hijri_corrections")
        assert len(rows) >= 8
        from datetime import date

        for r in rows:
            diff = (date.fromisoformat(r["gregorian_start"]) - tabular_month_start(r["hijri_year"], r["hijri_month"])).days
            assert abs(diff) <= 3, (dict(r), diff)


def test_schema_has_no_plaintext_password_columns(app):
    conn = sqlite3.connect(app.config["QIBLIO"].db_path)
    cols = {r[1] for t in ("admin_users", "app_users") for r in conn.execute(f"PRAGMA table_info({t})")}
    assert "password" not in cols and "password_hash" in cols
