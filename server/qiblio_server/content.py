"""CMS workflow: draft → review → published → archived, with revisions.

The mobile API only ever serves `published_snapshot`, the exact copy approved by an
admin. Editing a published item changes the working copy only; the app keeps showing
the approved version until the change is approved again.
"""
from __future__ import annotations

import json
import secrets
from typing import Any, Optional

from flask import g

from . import db
from .content_types import CONTENT_TYPES, auto_group_key, slugify, validate
from .rbac import audit, can

STATUS_LABELS = {"draft": "Taslak", "review": "İncelemede", "published": "Yayında", "archived": "Yayından kaldırıldı"}


class WorkflowError(Exception):
    pass


def working_snapshot(row: Any) -> dict:
    return {
        "title": row["title"],
        "category": row["category"],
        "lang": row["lang"],
        "group": row["group_key"],
        "data": json.loads(row["data_json"]),
        "sources": json.loads(row["sources_json"]),
        "machine_translation": bool(row["machine_translation"]),
    }


def get_item(item_id: int) -> Optional[Any]:
    return db.one("SELECT * FROM content_items WHERE id = ? AND deleted_at IS NULL", (item_id,))


def _revision(item_id: int, version: int, action: str, snap: dict) -> None:
    admin = g.get("admin")
    db.execute(
        "INSERT INTO content_revisions(item_id, version, action, snapshot_json, changed_by, changed_by_name, changed_at) "
        "VALUES(?,?,?,?,?,?,?)",
        (item_id, version, action, json.dumps(snap, ensure_ascii=False), admin["id"] if admin else None,
         admin["username"] if admin else "sistem", db.now()),
    )


def save(ctype_key: str, item_id: Optional[int], form: dict[str, str], sources: list[dict]) -> tuple[Optional[int], list[str]]:
    ctype = CONTENT_TYPES[ctype_key]
    data, errors = validate(ctype, form)
    title = (form.get("title") or "").strip()
    lang = (form.get("lang") or "").strip()
    group_key = (form.get("group_key") or "").strip()
    machine = form.get("machine_translation") in {"1", "on"}
    if not title:
        if ctype_key == "ayah_note" and data.get("surah") and data.get("ayah"):
            title = f"{data['surah']}:{data['ayah']}"
        else:
            errors.append("'Başlık' zorunludur.")
    if len(title) > 300:
        errors.append("Başlık en fazla 300 karakter olabilir.")
    if not db.one("SELECT 1 FROM languages WHERE code = ?", (lang,)):
        errors.append("Geçersiz dil.")
    if ctype.religious and not sources:
        errors.append("Dini içeriklerde en az bir kaynak zorunludur.")
    if group_key and not all(c.isalnum() or c in "-_" for c in group_key):
        errors.append("Çeviri grubu yalnızca harf, rakam, '-' ve '_' içerebilir.")
    if errors:
        return None, errors
    category = data.get(ctype.category_field) if ctype.category_field else None
    now = db.now()
    admin_id = g.admin["id"]
    with db.transaction():
        if item_id is None:
            group_key = group_key or auto_group_key(ctype_key, data, title) or f"{slugify(title)}-{secrets.token_hex(3)}"
            if db.one("SELECT 1 FROM content_items WHERE type=? AND group_key=? AND lang=? AND deleted_at IS NULL",
                      (ctype_key, group_key, lang)):
                return None, ["Bu çeviri grubunda bu dilde zaten bir içerik var. Mevcut içeriği düzenleyin."]
            db.execute("DELETE FROM content_items WHERE type=? AND group_key=? AND lang=? AND deleted_at IS NOT NULL",
                       (ctype_key, group_key, lang))
            cur = db.execute(
                "INSERT INTO content_items(type, lang, group_key, title, category, data_json, sources_json, status, "
                "machine_translation, created_by, updated_by, created_at, updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                (ctype_key, lang, group_key, title, category, json.dumps(data, ensure_ascii=False),
                 json.dumps(sources, ensure_ascii=False), "draft", int(machine), admin_id, admin_id, now, now),
            )
            item_id = cur.lastrowid
            action = "content.create"
        else:
            row = get_item(item_id)
            if row is None or row["type"] != ctype_key:
                return None, ["İçerik bulunamadı."]
            if row["status"] == "archived":
                return None, ["Yayından kaldırılmış içerik düzenlenemez; önce 'Taslağa geri al' kullanın."]
            new_status = "draft" if row["status"] in {"published", "review"} else row["status"]
            db.execute(
                "UPDATE content_items SET title=?, category=?, data_json=?, sources_json=?, machine_translation=?, "
                "status=?, updated_by=?, updated_at=? WHERE id=?",
                (title, category, json.dumps(data, ensure_ascii=False), json.dumps(sources, ensure_ascii=False),
                 int(machine), new_status, admin_id, now, item_id),
            )
            action = "content.update"
        row = get_item(item_id)
        _revision(item_id, row["version"], "kaydedildi", working_snapshot(row))
        audit(action, f"{ctype_key}#{item_id}", {"title": title, "lang": lang})
    return item_id, []


def transition(item_id: int, action: str, note: str = "") -> str:
    row = get_item(item_id)
    if row is None:
        raise WorkflowError("İçerik bulunamadı.")
    status = row["status"]
    now = db.now()
    admin = g.admin
    with db.transaction():
        if action == "submit":
            if status != "draft":
                raise WorkflowError("Yalnızca taslaklar incelemeye gönderilebilir.")
            db.execute("UPDATE content_items SET status='review', updated_at=?, review_note=NULL WHERE id=?",
                       (now, item_id))
            label = "incelemeye gönderildi"
        elif action == "approve":
            if not can("content.publish"):
                raise WorkflowError("Yayınlama yetkiniz yok.")
            if status not in {"review", "draft"}:
                raise WorkflowError("Bu içerik yayınlanacak durumda değil.")
            if status == "draft" and not db.get_setting("allow_direct_publish", False):
                raise WorkflowError("İçerik önce incelemeye gönderilmeli (Ayarlar → Doğrudan yayın kapalı).")
            if db.get_setting("four_eyes", False) and row["updated_by"] == admin["id"]:
                raise WorkflowError("Dört göz ilkesi açık: kendi düzenlediğiniz içeriği başka bir yönetici onaylamalı.")
            snap = working_snapshot(row)
            snap["version"] = row["version"] + 1
            db.execute(
                "UPDATE content_items SET status='published', published_snapshot=?, version=version+1, reviewed_by=?, "
                "review_note=NULL, published_at=?, updated_at=? WHERE id=?",
                (json.dumps(snap, ensure_ascii=False), admin["id"], now, now, item_id),
            )
            label = "onaylandı ve yayınlandı"
        elif action == "reject":
            if not can("content.publish"):
                raise WorkflowError("Bu işlem için yetkiniz yok.")
            if status != "review":
                raise WorkflowError("Yalnızca incelemedeki içerik geri gönderilebilir.")
            if not note.strip():
                raise WorkflowError("Geri gönderme sebebini yazın.")
            db.execute("UPDATE content_items SET status='draft', review_note=?, updated_at=? WHERE id=?",
                       (note.strip()[:2000], now, item_id))
            label = "düzeltme için geri gönderildi"
        elif action == "unpublish":
            if not can("content.publish"):
                raise WorkflowError("Bu işlem için yetkiniz yok.")
            if row["published_snapshot"] is None:
                raise WorkflowError("İçerik zaten yayında değil.")
            db.execute("UPDATE content_items SET status='archived', published_snapshot=NULL, updated_at=? WHERE id=?",
                       (now, item_id))
            label = "yayından kaldırıldı"
        elif action == "restore":
            if status != "archived":
                raise WorkflowError("Yalnızca yayından kaldırılmış içerik taslağa alınabilir.")
            db.execute("UPDATE content_items SET status='draft', updated_at=? WHERE id=?", (now, item_id))
            label = "taslağa geri alındı"
        elif action == "delete":
            if not can("content.delete"):
                raise WorkflowError("Silme yetkiniz yok.")
            db.execute("UPDATE content_items SET deleted_at=?, published_snapshot=NULL, updated_at=? WHERE id=?",
                       (now, now, item_id))
            label = "silindi"
        else:
            raise WorkflowError("Bilinmeyen işlem.")
        fresh = db.one("SELECT * FROM content_items WHERE id=?", (item_id,))
        _revision(item_id, fresh["version"], label, working_snapshot(fresh))
        audit(f"content.{action}", f"{row['type']}#{item_id}", {"title": row["title"], "note": note[:200] or None})
    return label


def revert(item_id: int, revision_id: int) -> None:
    row = get_item(item_id)
    rev = db.one("SELECT * FROM content_revisions WHERE id=? AND item_id=?", (revision_id, item_id))
    if row is None or rev is None:
        raise WorkflowError("Sürüm bulunamadı.")
    if row["status"] == "archived":
        raise WorkflowError("Önce içeriği taslağa geri alın.")
    snap = json.loads(rev["snapshot_json"])
    with db.transaction():
        db.execute(
            "UPDATE content_items SET title=?, category=?, data_json=?, sources_json=?, machine_translation=?, "
            "status='draft', updated_by=?, updated_at=? WHERE id=?",
            (snap["title"], snap.get("category"), json.dumps(snap["data"], ensure_ascii=False),
             json.dumps(snap["sources"], ensure_ascii=False), int(snap.get("machine_translation", False)),
             g.admin["id"], db.now(), item_id),
        )
        _revision(item_id, row["version"], f"{rev['id']} numaralı sürüme dönüldü", snap)
        audit("content.revert", f"{row['type']}#{item_id}", {"revision": revision_id})


def api_item(row: Any) -> dict:
    snap = json.loads(row["published_snapshot"])
    return {
        "id": row["id"], "type": row["type"], "lang": snap["lang"], "group": snap["group"], "title": snap["title"],
        "category": snap.get("category"), "data": snap["data"], "sources": snap["sources"],
        "machine_translation": snap.get("machine_translation", False), "version": snap.get("version", row["version"]),
        "published_at": row["published_at"],
    }


def import_items(items: list[dict], admin_id: Optional[int], status: str = "review") -> tuple[int, list[str]]:
    """Imports items as drafts/review (never published automatically). Used by seed and JSON import."""
    from .content_types import parse_sources  # noqa: F401  (sources are already structured here)

    created, errors = 0, []
    now = db.now()
    for idx, item in enumerate(items):
        ctype = CONTENT_TYPES.get(item.get("type", ""))
        if ctype is None:
            errors.append(f"{idx}: bilinmeyen tür {item.get('type')}")
            continue
        form = {f.name: _to_form(f, item.get("data", {}).get(f.name)) for f in ctype.fields}
        data, errs = validate(ctype, form)
        sources = item.get("sources") or []
        if ctype.religious and not sources:
            errs.append("kaynak yok")
        lang = item.get("lang", "tr")
        title = (item.get("title") or "").strip() or (f"{data.get('surah')}:{data.get('ayah')}" if ctype.key == "ayah_note" else "")
        if not title:
            errs.append("başlık yok")
        if errs:
            errors.append(f"{idx} ({title[:40]}): " + "; ".join(errs))
            continue
        group_key = item.get("group") or auto_group_key(ctype.key, data, title) or slugify(title)
        exists = db.one("SELECT id FROM content_items WHERE type=? AND group_key=? AND lang=? AND deleted_at IS NULL",
                        (ctype.key, group_key, lang))
        if exists:
            errors.append(f"{idx} ({title[:40]}): zaten var, atlandı")
            continue
        cur = db.execute(
            "INSERT INTO content_items(type, lang, group_key, title, category, data_json, sources_json, status, "
            "machine_translation, created_by, updated_by, created_at, updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
            (ctype.key, lang, group_key, title, data.get(ctype.category_field) if ctype.category_field else None,
             json.dumps(data, ensure_ascii=False), json.dumps(sources, ensure_ascii=False), status,
             int(bool(item.get("machine_translation"))), admin_id, admin_id, now, now),
        )
        db.execute(
            "INSERT INTO content_revisions(item_id, version, action, snapshot_json, changed_by, changed_by_name, changed_at) "
            "VALUES(?,?,?,?,?,?,?)",
            (cur.lastrowid, 1, "içe aktarıldı", json.dumps({"title": title, "data": data, "sources": sources,
                                                              "lang": lang, "group": group_key}, ensure_ascii=False),
             admin_id, "içe aktarma", now),
        )
        created += 1
    return created, errors


def _to_form(f, value: Any) -> str:
    from .content_types import field_to_text

    return field_to_text(f, value)
