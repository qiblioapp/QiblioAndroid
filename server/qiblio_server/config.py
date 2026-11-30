"""Configuration loaded from environment variables (see server/.env.example).

No secret is ever hard-coded. In production the server refuses to start when
QIBLIO_SECRET_KEY or QIBLIO_DATA_KEY is missing.
"""
from __future__ import annotations

import os
import secrets
from dataclasses import dataclass, field


def _bool(name: str, default: bool) -> bool:
    raw = os.environ.get(name)
    if raw is None or raw.strip() == "":
        return default
    return raw.strip().lower() in {"1", "true", "yes", "on", "evet"}


def _int(name: str, default: int) -> int:
    raw = os.environ.get(name, "").strip()
    try:
        return int(raw) if raw else default
    except ValueError:
        return default


@dataclass
class Config:
    env: str = "production"
    secret_key: str = ""
    data_key: str = ""
    db_path: str = "/data/qiblio.db"
    upload_dir: str = "/data/uploads"
    backup_dir: str = "/data/backups"
    cookie_secure: bool = True
    trust_proxy: bool = False
    max_upload_mb: int = 15
    session_idle_minutes: int = 30
    session_absolute_hours: int = 12
    app_token_days: int = 180
    play_package_name: str = ""
    play_service_account_file: str = ""
    allow_test_purchases: bool = False
    qf_client_id: str = ""
    qf_client_secret: str = ""
    qf_env: str = "production"
    extra: dict = field(default_factory=dict)

    @property
    def is_production(self) -> bool:
        return self.env == "production"

    @property
    def play_configured(self) -> bool:
        return bool(self.play_package_name and self.play_service_account_file
                    and os.path.isfile(self.play_service_account_file))

    @property
    def qf_configured(self) -> bool:
        return bool(self.qf_client_id and self.qf_client_secret)

    @classmethod
    def from_env(cls) -> "Config":
        env = os.environ.get("QIBLIO_ENV", "production").strip().lower() or "production"
        data_dir = os.environ.get("QIBLIO_DATA_DIR", "/data")
        cfg = cls(
            env=env,
            secret_key=os.environ.get("QIBLIO_SECRET_KEY", "").strip(),
            data_key=os.environ.get("QIBLIO_DATA_KEY", "").strip(),
            db_path=os.environ.get("QIBLIO_DB_PATH", os.path.join(data_dir, "qiblio.db")),
            upload_dir=os.environ.get("QIBLIO_UPLOAD_DIR", os.path.join(data_dir, "uploads")),
            backup_dir=os.environ.get("QIBLIO_BACKUP_DIR", os.path.join(data_dir, "backups")),
            cookie_secure=_bool("QIBLIO_COOKIE_SECURE", env == "production"),
            trust_proxy=_bool("QIBLIO_TRUST_PROXY", False),
            max_upload_mb=_int("QIBLIO_MAX_UPLOAD_MB", 15),
            session_idle_minutes=_int("QIBLIO_SESSION_IDLE_MINUTES", 30),
            session_absolute_hours=_int("QIBLIO_SESSION_ABSOLUTE_HOURS", 12),
            app_token_days=_int("QIBLIO_APP_TOKEN_DAYS", 180),
            play_package_name=os.environ.get("PLAY_PACKAGE_NAME", "").strip(),
            play_service_account_file=os.environ.get("PLAY_SERVICE_ACCOUNT_FILE", "").strip(),
            allow_test_purchases=_bool("ALLOW_TEST_PURCHASES", env != "production"),
            qf_client_id=os.environ.get("QF_CLIENT_ID", "").strip(),
            qf_client_secret=os.environ.get("QF_CLIENT_SECRET", "").strip(),
            qf_env=os.environ.get("QF_ENV", "production").strip().lower(),
        )
        cfg.validate()
        return cfg

    def validate(self) -> None:
        if self.is_production:
            missing = [n for n, v in (("QIBLIO_SECRET_KEY", self.secret_key), ("QIBLIO_DATA_KEY", self.data_key)) if not v]
            if missing:
                raise RuntimeError(
                    "Eksik ortam değişkeni: " + ", ".join(missing)
                    + ". Üretim ortamında bu anahtarlar zorunludur (server/.env.example dosyasına bakın)."
                )
            if len(self.secret_key) < 32:
                raise RuntimeError("QIBLIO_SECRET_KEY en az 32 karakter olmalıdır.")
        else:
            # Development / test: generate throw-away keys so nothing secret lives in the repo.
            if not self.secret_key:
                self.secret_key = secrets.token_urlsafe(48)
            if not self.data_key:
                from cryptography.fernet import Fernet

                self.data_key = Fernet.generate_key().decode()
