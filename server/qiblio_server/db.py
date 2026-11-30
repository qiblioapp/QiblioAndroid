"""SQLite access layer. Every query in the project uses parameter binding (no string-built SQL with user input)."""
from __future__ import annotations

import json
import os
import sqlite3
import time
from typing import Any, Iterable

from flask import current_app, g

SCHEMA_VERSION = 3

SCHEMA = """
CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value TEXT NOT NULL);

CREATE TABLE IF NOT EXISTS admin_users (
  id INTEGER PRIMARY KEY,
  username TEXT NOT NULL UNIQUE COLLATE NOCASE,
  display_name TEXT NOT NULL,
  email TEXT,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('super_admin','admin','editor')),
  is_active INTEGER NOT NULL DEFAULT 1,
  totp_secret_enc TEXT,
  totp_enabled INTEGER NOT NULL DEFAULT 0,
  totp_last_step INTEGER NOT NULL DEFAULT 0,
  failed_logins INTEGER NOT NULL DEFAULT 0,
  locked_until INTEGER,
  must_change_password INTEGER NOT NULL DEFAULT 0,
  last_login_at INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS admin_sessions (
  id_hash TEXT PRIMARY KEY,
  admin_id INTEGER NOT NULL REFERENCES admin_users(id) ON DELETE CASCADE,
  csrf_token TEXT NOT NULL,
  stage TEXT NOT NULL DEFAULT 'full' CHECK (stage IN ('full','totp')),
  created_at INTEGER NOT NULL,
  last_seen_at INTEGER NOT NULL,
  ip TEXT,
  user_agent TEXT
);

CREATE TABLE IF NOT EXISTS app_users (
  id INTEGER PRIMARY KEY,
  email TEXT NOT NULL UNIQUE COLLATE NOCASE,
  password_hash TEXT NOT NULL,
  display_name TEXT,
  is_active INTEGER NOT NULL DEFAULT 1,
  failed_logins INTEGER NOT NULL DEFAULT 0,
  locked_until INTEGER,
  stats_opt_in INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  last_login_at INTEGER,
  last_sync_at INTEGER
);

CREATE TABLE IF NOT EXISTS app_tokens (
  token_hash TEXT PRIMARY KEY,
  user_id INTEGER NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
  device TEXT,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  last_used_at INTEGER
);

CREATE TABLE IF NOT EXISTS sync_data (
  user_id INTEGER PRIMARY KEY REFERENCES app_users(id) ON DELETE CASCADE,
  version INTEGER NOT NULL,
  payload_enc BLOB NOT NULL,
  size INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS stats_daily (
  day TEXT PRIMARY KEY,
  reports INTEGER NOT NULL DEFAULT 0,
  prayers INTEGER NOT NULL DEFAULT 0,
  dhikr INTEGER NOT NULL DEFAULT 0,
  quran_pages INTEGER NOT NULL DEFAULT 0,
  goals INTEGER NOT NULL DEFAULT 0,
  kaza INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS content_items (
  id INTEGER PRIMARY KEY,
  type TEXT NOT NULL,
  lang TEXT NOT NULL,
  group_key TEXT NOT NULL,
  title TEXT NOT NULL,
  category TEXT,
  data_json TEXT NOT NULL,
  sources_json TEXT NOT NULL DEFAULT '[]',
  status TEXT NOT NULL CHECK (status IN ('draft','review','published','archived')),
  machine_translation INTEGER NOT NULL DEFAULT 0,
  published_snapshot TEXT,
  version INTEGER NOT NULL DEFAULT 1,
  review_note TEXT,
  created_by INTEGER,
  updated_by INTEGER,
  reviewed_by INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  published_at INTEGER,
  deleted_at INTEGER,
  UNIQUE (type, group_key, lang)
);
CREATE INDEX IF NOT EXISTS idx_content_type ON content_items(type, status);
CREATE INDEX IF NOT EXISTS idx_content_updated ON content_items(updated_at);

CREATE TABLE IF NOT EXISTS content_revisions (
  id INTEGER PRIMARY KEY,
  item_id INTEGER NOT NULL REFERENCES content_items(id) ON DELETE CASCADE,
  version INTEGER NOT NULL,
  action TEXT NOT NULL,
  snapshot_json TEXT NOT NULL,
  changed_by INTEGER,
  changed_by_name TEXT,
  changed_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS languages (
  code TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  native_name TEXT NOT NULL,
  rtl INTEGER NOT NULL DEFAULT 0,
  enabled INTEGER NOT NULL DEFAULT 1,
  sort INTEGER NOT NULL DEFAULT 100
);

CREATE TABLE IF NOT EXISTS hijri_corrections (
  id INTEGER PRIMARY KEY,
  region TEXT NOT NULL,
  hijri_year INTEGER NOT NULL,
  hijri_month INTEGER NOT NULL CHECK (hijri_month BETWEEN 1 AND 12),
  gregorian_start TEXT NOT NULL,
  source TEXT NOT NULL,
  note TEXT,
  updated_by INTEGER,
  updated_at INTEGER NOT NULL,
  UNIQUE (region, hijri_year, hijri_month)
);

CREATE TABLE IF NOT EXISTS prayer_rules (
  id INTEGER PRIMARY KEY,
  country TEXT NOT NULL,
  city TEXT NOT NULL DEFAULT '',
  method TEXT,
  asr TEXT,
  offsets_json TEXT NOT NULL DEFAULT '{}',
  note TEXT,
  enabled INTEGER NOT NULL DEFAULT 1,
  updated_by INTEGER,
  updated_at INTEGER NOT NULL,
  UNIQUE (country, city)
);

CREATE TABLE IF NOT EXISTS adhans (
  id INTEGER PRIMARY KEY,
  title TEXT NOT NULL,
  reciter TEXT,
  filename TEXT,
  mime TEXT,
  size INTEGER,
  sha256 TEXT,
  external_url TEXT,
  source_url TEXT NOT NULL,
  license TEXT NOT NULL,
  attribution TEXT NOT NULL,
  duration_sec INTEGER,
  status TEXT NOT NULL CHECK (status IN ('draft','review','published','archived')),
  created_by INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

-- v2 (2026): Mevlid-i Şerif sections (text + optional recording). Premium content: served only through
-- /api/v1/mevlid with a verified entitlement; audio files are streamed with short-lived signed URLs.
-- Version 3: groups of app users (e.g. "Kurs öğrencileri") that can be given Mevlid access from the panel.
CREATE TABLE IF NOT EXISTS app_user_groups (
  id INTEGER PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  description TEXT,
  created_by INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS app_user_group_members (
  group_id INTEGER NOT NULL REFERENCES app_user_groups(id) ON DELETE CASCADE,
  user_id INTEGER NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
  added_by INTEGER,
  added_at INTEGER NOT NULL,
  PRIMARY KEY (group_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_group_members_user ON app_user_group_members(user_id);

CREATE TABLE IF NOT EXISTS mevlid_sections (
  id INTEGER PRIMARY KEY,
  title TEXT NOT NULL,
  sort_order INTEGER NOT NULL DEFAULT 0,
  text TEXT,
  text_source TEXT,
  performer TEXT,
  rights_holder TEXT NOT NULL,
  license TEXT NOT NULL,
  source_url TEXT NOT NULL,
  attribution TEXT NOT NULL,
  filename TEXT,
  mime TEXT,
  size INTEGER,
  sha256 TEXT,
  duration_sec INTEGER,
  premium INTEGER NOT NULL DEFAULT 1,
  status TEXT NOT NULL CHECK (status IN ('draft','review','published','archived')),
  created_by INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS announcements (
  id INTEGER PRIMARY KEY,
  lang TEXT NOT NULL,
  title TEXT NOT NULL,
  body TEXT NOT NULL,
  link TEXT,
  starts_at INTEGER,
  ends_at INTEGER,
  notify INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL CHECK (status IN ('draft','review','published','archived')),
  created_by INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS purchases (
  id INTEGER PRIMARY KEY,
  user_id INTEGER REFERENCES app_users(id) ON DELETE SET NULL,
  product_id TEXT NOT NULL,
  token_hash TEXT NOT NULL UNIQUE,
  token_enc TEXT NOT NULL,
  order_id TEXT,
  state TEXT NOT NULL,
  is_test INTEGER NOT NULL DEFAULT 0,
  auto_renewing INTEGER,
  expires_at INTEGER,
  acknowledged INTEGER NOT NULL DEFAULT 0,
  raw_json TEXT,
  last_verified_at INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS entitlement_grants (
  id INTEGER PRIMARY KEY,
  user_id INTEGER NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
  reason TEXT NOT NULL,
  granted_by INTEGER,
  expires_at INTEGER,
  revoked_at INTEGER,
  created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS feedback (
  id INTEGER PRIMARY KEY,
  kind TEXT NOT NULL,
  message TEXT NOT NULL,
  contact TEXT,
  app_version TEXT,
  lang TEXT,
  device TEXT,
  status TEXT NOT NULL DEFAULT 'new' CHECK (status IN ('new','in_progress','done','spam')),
  note TEXT,
  handled_by INTEGER,
  created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS audit_log (
  id INTEGER PRIMARY KEY,
  at INTEGER NOT NULL,
  admin_id INTEGER,
  admin_name TEXT,
  action TEXT NOT NULL,
  target TEXT,
  details TEXT,
  ip TEXT
);
CREATE INDEX IF NOT EXISTS idx_audit_at ON audit_log(at);

CREATE TABLE IF NOT EXISTS error_log (
  id INTEGER PRIMARY KEY,
  at INTEGER NOT NULL,
  source TEXT NOT NULL,
  level TEXT NOT NULL,
  message TEXT NOT NULL,
  details TEXT,
  path TEXT
);

CREATE TABLE IF NOT EXISTS rate_limits (
  bucket TEXT PRIMARY KEY,
  window_start INTEGER NOT NULL,
  count INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS app_settings (
  key TEXT PRIMARY KEY,
  value_json TEXT NOT NULL,
  updated_by INTEGER,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS remote_cache (
  key TEXT PRIMARY KEY,
  value_json TEXT NOT NULL,
  fetched_at INTEGER NOT NULL
);
"""

REQUIRED_TABLES = {
    "meta", "admin_users", "admin_sessions", "app_users", "app_tokens", "sync_data", "stats_daily",
    "content_items", "content_revisions", "languages", "hijri_corrections", "prayer_rules", "adhans",
    "announcements", "purchases", "entitlement_grants", "feedback", "audit_log", "error_log",
    "rate_limits", "app_settings", "remote_cache",
}


def now() -> int:
    return int(time.time())


def connect(path: str) -> sqlite3.Connection:
    if path != ":memory:":
        os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    conn = sqlite3.connect(path, timeout=15, isolation_level=None)  # autocommit; explicit transactions below
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    conn.execute("PRAGMA busy_timeout = 15000")
    if path != ":memory:":
        conn.execute("PRAGMA journal_mode = WAL")
    return conn


def get_db() -> sqlite3.Connection:
    if "db" not in g:
        g.db = connect(current_app.config["QIBLIO"].db_path)
    return g.db


def close_db(_exc: BaseException | None = None) -> None:
    conn = g.pop("db", None)
    if conn is not None:
        conn.close()


def init_schema(conn: sqlite3.Connection) -> None:
    """Creates missing tables (all statements are CREATE ... IF NOT EXISTS, so existing data is never
    touched) and records the schema version. Version 2 added the mevlid_sections table, version 3 the
    app_user_groups / app_user_group_members tables; rolling back to an older server simply ignores them."""
    conn.executescript(SCHEMA)
    conn.execute(
        "INSERT INTO meta(key, value) VALUES('schema_version', ?) ON CONFLICT(key) DO NOTHING",
        (str(SCHEMA_VERSION),),
    )
    conn.execute("UPDATE meta SET value = ? WHERE key = 'schema_version' AND CAST(value AS INTEGER) < ?",
                 (str(SCHEMA_VERSION), SCHEMA_VERSION))


def query(sql: str, params: Iterable[Any] = ()) -> list[sqlite3.Row]:
    return get_db().execute(sql, tuple(params)).fetchall()


def one(sql: str, params: Iterable[Any] = ()) -> sqlite3.Row | None:
    return get_db().execute(sql, tuple(params)).fetchone()


def scalar(sql: str, params: Iterable[Any] = ()) -> Any:
    row = get_db().execute(sql, tuple(params)).fetchone()
    return None if row is None else row[0]


def execute(sql: str, params: Iterable[Any] = ()) -> sqlite3.Cursor:
    return get_db().execute(sql, tuple(params))


class transaction:
    """`with transaction():` groups statements atomically (BEGIN IMMEDIATE ... COMMIT/ROLLBACK)."""

    def __enter__(self) -> sqlite3.Connection:
        self.conn = get_db()
        self.conn.execute("BEGIN IMMEDIATE")
        return self.conn

    def __exit__(self, exc_type, exc, tb) -> bool:
        if exc_type is None:
            self.conn.execute("COMMIT")
        else:
            self.conn.execute("ROLLBACK")
        return False


def get_setting(key: str, default: Any = None) -> Any:
    row = one("SELECT value_json FROM app_settings WHERE key = ?", (key,))
    if row is None:
        return default
    try:
        return json.loads(row["value_json"])
    except ValueError:
        return default


def set_setting(key: str, value: Any, admin_id: int | None) -> None:
    execute(
        "INSERT INTO app_settings(key, value_json, updated_by, updated_at) VALUES(?,?,?,?) "
        "ON CONFLICT(key) DO UPDATE SET value_json=excluded.value_json, updated_by=excluded.updated_by, "
        "updated_at=excluded.updated_at",
        (key, json.dumps(value, ensure_ascii=False), admin_id, now()),
    )
