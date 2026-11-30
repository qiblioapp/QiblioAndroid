"""Server-side access rules for premium content (spec §25: Mevlid-i Şerif access managed from the panel).

The app never decides access itself: it only shows what the API returns (`locked` sections come without
text, audio links are signed only after these checks). Membership information sent by the client is never
trusted — premium is read from verified purchases / manual grants, groups from the database.

Modes (setting ``mevlid_access_mode``):

* ``section``  – default and earlier behaviour: each section's own premium flag decides, and while the
  premium system is switched off on this server nothing is locked.
* ``free``     – everyone, also without an account.
* ``premium``  – only users with a verified premium entitlement (Play purchase or manual grant), for every
  section, regardless of the per-section flag.
* ``groups``   – only members of the selected user groups (optionally also premium users).

Safe defaults: an unknown mode falls back to ``section``; malformed group settings count as "no group";
an error while evaluating access locks the content (fail closed) instead of opening it.
"""
from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any, Callable, Optional

MODES = ("section", "free", "premium", "groups")
MODE_LABELS = {
    "section": "Bölüm ayarına göre (varsayılan): Premium işaretli bölümler aboneliğe bağlı",
    "free": "Herkese ücretsiz (hesap gerekmez)",
    "premium": "Yalnızca Premium kullanıcılar (tüm bölümler)",
    "groups": "Yalnızca seçili kullanıcı grupları",
}
REASON_PREMIUM = "premium"     # a verified premium entitlement is needed
REASON_GROUP = "group"         # membership of an allowed group is needed
REASON_ERROR = "unavailable"   # access could not be checked; locked for safety


@dataclass(frozen=True)
class Policy:
    mode: str = "section"
    groups: tuple[int, ...] = ()
    include_premium: bool = True


def parse_policy(mode: Any, groups: Any, include_premium: Any) -> Policy:
    """Builds a policy from stored settings, tolerating bad values (see module doc)."""
    m = mode if isinstance(mode, str) and mode in MODES else "section"
    ids: list[int] = []
    if isinstance(groups, list):
        for g in groups:
            if isinstance(g, bool):
                continue
            if isinstance(g, int) and g > 0:
                ids.append(g)
            elif isinstance(g, str) and g.isdigit() and int(g) > 0:
                ids.append(int(g))
    return Policy(m, tuple(sorted(set(ids))), include_premium if isinstance(include_premium, bool) else True)


def load_policy(get_setting: Callable[[str, Any], Any]) -> Policy:
    return parse_policy(get_setting("mevlid_access_mode", "section"), get_setting("mevlid_access_groups", []),
                        get_setting("mevlid_groups_include_premium", True))


@dataclass
class Viewer:
    """The requesting user; premium and group membership are looked up lazily and only once per request."""
    user_id: Optional[int]
    _entitled: Callable[[int], bool]
    _in_groups: Callable[[int, tuple[int, ...]], bool]
    _cache: dict = field(default_factory=dict)

    def entitled(self) -> bool:
        if self.user_id is None:
            return False
        if "entitled" not in self._cache:
            self._cache["entitled"] = bool(self._entitled(self.user_id))
        return self._cache["entitled"]

    def in_groups(self, groups: tuple[int, ...]) -> bool:
        if self.user_id is None or not groups:
            return False
        key = ("groups", groups)
        if key not in self._cache:
            self._cache[key] = bool(self._in_groups(self.user_id, groups))
        return self._cache[key]


def decide(policy: Policy, section_premium: bool, premium_system_active: bool, viewer: Viewer) -> tuple[bool, Optional[str]]:
    """Returns (allowed, lock reason). Any exception while checking locks the section."""
    try:
        if policy.mode == "free":
            return True, None
        if policy.mode == "premium":
            return (True, None) if viewer.entitled() else (False, REASON_PREMIUM)
        if policy.mode == "groups":
            if viewer.in_groups(policy.groups):
                return True, None
            if policy.include_premium and viewer.entitled():
                return True, None
            return False, REASON_GROUP
        # "section" (default): unchanged earlier behaviour
        if not section_premium or not premium_system_active:
            return True, None
        return (True, None) if viewer.entitled() else (False, REASON_PREMIUM)
    except Exception:  # noqa: BLE001 - fail closed on any lookup error
        return False, REASON_ERROR
