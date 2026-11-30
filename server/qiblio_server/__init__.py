"""Qıblio platform server: admin panel (/admin) and mobile API (/api/v1)."""
from __future__ import annotations

import json
import traceback
from typing import Any, Optional

from flask import Flask, jsonify, redirect, request
from werkzeug.exceptions import HTTPException

from . import db, security
from .config import Config

__version__ = "2.2.0"


def create_app(config: Optional[Config] = None) -> Flask:
    cfg = config or Config.from_env()
    app = Flask(__name__)
    app.config.update(
        QIBLIO=cfg,
        SECRET_KEY=cfg.secret_key,  # signs only the flash-message cookie; admin sessions are server-side
        MAX_CONTENT_LENGTH=cfg.max_upload_mb * 1024 * 1024,
        SESSION_COOKIE_HTTPONLY=True,
        SESSION_COOKIE_SAMESITE="Strict",
        SESSION_COOKIE_SECURE=cfg.cookie_secure,
        SESSION_COOKIE_PATH="/admin",
        SESSION_COOKIE_NAME="qiblio_flash",
        JSON_SORT_KEYS=False,
    )
    app.json.ensure_ascii = False
    if cfg.trust_proxy:
        from werkzeug.middleware.proxy_fix import ProxyFix

        app.wsgi_app = ProxyFix(app.wsgi_app, x_for=1, x_proto=1, x_host=1)

    conn = db.connect(cfg.db_path)
    try:
        db.init_schema(conn)
    finally:
        conn.close()

    app.teardown_appcontext(db.close_db)
    security.init_app(app)

    from .admin import bp as admin_bp
    from .api import bp as api_bp

    app.register_blueprint(admin_bp)
    app.register_blueprint(api_bp)

    from .cli import register as register_cli

    register_cli(app)

    @app.get("/")
    def index():
        return redirect("/admin/")

    @app.get("/healthz")
    def healthz():
        db.scalar("SELECT 1")
        from .security import privacy_sweep

        privacy_sweep()  # hourly at most; keeps the retention promises even when no other request arrives
        return jsonify({"ok": True, "version": __version__})

    @app.errorhandler(Exception)
    def _unhandled(exc: Exception) -> Any:
        if isinstance(exc, HTTPException):
            return exc
        try:
            db.execute("INSERT INTO error_log(at, source, level, message, details, path) VALUES(?,?,?,?,?,?)",
                       (db.now(), "server", "error", f"{type(exc).__name__}: {exc}"[:1000],
                        traceback.format_exc()[-6000:], request.path[:300]))
        except Exception:  # noqa: BLE001 - never mask the original error
            app.logger.exception("error_log yazılamadı")
        app.logger.exception("Beklenmeyen hata")
        if request.path.startswith("/api/"):
            return jsonify({"error": "server_error", "message": "Sunucu hatası."}), 500
        from flask import render_template

        return render_template("admin/error.html", code=500,
                               message="Beklenmeyen bir hata oluştu. Hata kaydı tutuldu."), 500

    return app


def dumps(value: Any) -> str:
    return json.dumps(value, ensure_ascii=False)
