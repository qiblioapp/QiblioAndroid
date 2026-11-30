import pytest

from qiblio_server import db, security
from qiblio_server.config import Config


def test_production_requires_keys(monkeypatch):
    monkeypatch.setenv("QIBLIO_ENV", "production")
    monkeypatch.delenv("QIBLIO_SECRET_KEY", raising=False)
    monkeypatch.delenv("QIBLIO_DATA_KEY", raising=False)
    with pytest.raises(RuntimeError, match="QIBLIO_SECRET_KEY"):
        Config.from_env()
    monkeypatch.setenv("QIBLIO_SECRET_KEY", "kisa")
    monkeypatch.setenv("QIBLIO_DATA_KEY", "x")
    with pytest.raises(RuntimeError, match="32"):
        Config.from_env()


def test_production_defaults_are_safe(monkeypatch):
    monkeypatch.setenv("QIBLIO_ENV", "production")
    monkeypatch.setenv("QIBLIO_SECRET_KEY", "x" * 40)
    monkeypatch.setenv("QIBLIO_DATA_KEY", "y")
    monkeypatch.delenv("ALLOW_TEST_PURCHASES", raising=False)
    monkeypatch.delenv("QIBLIO_COOKIE_SECURE", raising=False)
    cfg = Config.from_env()
    assert cfg.cookie_secure is True and cfg.allow_test_purchases is False


def test_cli_create_admin_and_reset(app, monkeypatch):
    runner = app.test_cli_runner()
    monkeypatch.setenv("QIBLIO_ADMIN_PASSWORD", "zayif")
    r = runner.invoke(args=["create-admin", "--username", "kurucu", "--name", "Kurucu"])
    assert r.exit_code != 0 and "Şifre" in r.output
    monkeypatch.setenv("QIBLIO_ADMIN_PASSWORD", "Kurucu-Sifre-2026")
    r = runner.invoke(args=["create-admin", "--username", "kurucu", "--name", "Kurucu"])
    assert r.exit_code == 0, r.output
    with app.app_context():
        row = db.one("SELECT * FROM admin_users WHERE username='kurucu'")
        assert row["role"] == "super_admin" and security.verify_password("Kurucu-Sifre-2026", row["password_hash"])
    monkeypatch.setenv("QIBLIO_ADMIN_PASSWORD", "Yeni-Kurucu-2027")
    assert runner.invoke(args=["reset-admin-password", "kurucu"]).exit_code == 0
    with app.app_context():
        row = db.one("SELECT * FROM admin_users WHERE username='kurucu'")
        assert security.verify_password("Yeni-Kurucu-2027", row["password_hash"])
    r = runner.invoke(args=["backup"])
    assert r.exit_code == 0 and "otomatik" in r.output
    assert runner.invoke(args=["generate-keys"]).output.count("=") >= 2


def test_key_generator_works_without_configuration(tmp_path):
    import os
    import subprocess
    import sys

    env = {k: v for k, v in os.environ.items() if not k.startswith("QIBLIO_")}
    env["QIBLIO_ENV"] = "production"  # keys missing: the app itself would refuse to start
    out = subprocess.run([sys.executable, "-m", "qiblio_server.keys"], capture_output=True, text=True, env=env,
                         cwd=os.path.dirname(os.path.dirname(os.path.abspath(__file__))), check=True).stdout
    values = dict(line.split("=", 1) for line in out.strip().splitlines())
    assert len(values["QIBLIO_SECRET_KEY"]) >= 32
    from cryptography.fernet import Fernet
    Fernet(values["QIBLIO_DATA_KEY"].encode())  # valid Fernet key
