"""Role based access control and the audit trail of administrative actions."""
from __future__ import annotations

import functools
import json
from typing import Any, Callable, Optional

from flask import abort, g, redirect, request, url_for

from . import db
from .security import client_ip

ROLES = ("super_admin", "admin", "editor")
ROLE_LABELS = {"super_admin": "Süper yönetici", "admin": "Yönetici", "editor": "Editör"}

_ALL = {"super_admin", "admin", "editor"}
_ADMINS = {"super_admin", "admin"}
_SUPER = {"super_admin"}

PERMISSIONS: dict[str, set[str]] = {
    "dashboard.view": _ALL,
    "stats.view": _ALL,
    "content.view": _ALL,
    "content.edit": _ALL,          # create, edit, submit for review
    "content.publish": _ADMINS,    # approve/publish, reject, unpublish
    "content.delete": _ADMINS,
    "content.import": _ADMINS,
    "announce.edit": _ALL,
    "announce.publish": _ADMINS,
    "calendar.manage": _ADMINS,    # Hijri corrections
    "prayer.manage": _ADMINS,      # prayer-time rules
    "languages.manage": _ADMINS,
    "adhan.manage": _ADMINS,
    "mevlid.manage": _ADMINS,
    "users.view": _ADMINS,
    "users.manage": _ADMINS,
    "feedback.view": _ADMINS,
    "logs.view": _ADMINS,
    "backup.create": _ADMINS,
    "backup.restore": _SUPER,
    "premium.view": _ADMINS,
    "premium.grant": _SUPER,
    "admins.manage": _SUPER,
    "settings.manage": _SUPER,
}


def can(permission: str, role: Optional[str] = None) -> bool:
    role = role or (g.admin["role"] if g.get("admin") is not None else None)
    return role is not None and role in PERMISSIONS.get(permission, set())


def require(permission: str) -> Callable:
    """Decorator for admin views. Anonymous users are sent to the login page; others get 403."""

    def decorator(view: Callable) -> Callable:
        @functools.wraps(view)
        def wrapped(*args: Any, **kwargs: Any):
            if g.get("admin") is None:
                return redirect(url_for("admin.login", next=request.full_path if request.method == "GET" else None))
            if request.endpoint not in {"admin.account", "admin.logout"}:
                if g.admin["must_change_password"]:
                    return redirect(url_for("admin.account"))
                if not g.admin["totp_enabled"] and db.get_setting("require_2fa", False):
                    return redirect(url_for("admin.account"))
            if not can(permission):
                audit("access.denied", request.path, {"permission": permission})
                abort(403)
            return view(*args, **kwargs)

        return wrapped

    return decorator


def audit(action: str, target: Optional[str] = None, details: Optional[dict] = None,
          admin: Optional[Any] = None) -> None:
    admin = admin if admin is not None else g.get("admin")
    db.execute(
        "INSERT INTO audit_log(at, admin_id, admin_name, action, target, details, ip) VALUES(?,?,?,?,?,?,?)",
        (
            db.now(),
            admin["id"] if admin is not None else None,
            admin["username"] if admin is not None else None,
            action,
            target,
            json.dumps(details, ensure_ascii=False)[:4000] if details else None,
            client_ip(),
        ),
    )
