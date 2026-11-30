"""Admin panel operations: languages, Hijri corrections, prayer rules, adhans, announcements,
statistics, backups/export/import, logs, feedback, premium and settings."""
from __future__ import annotations

import hashlib
import json
import os
import re
import tempfile
import uuid
from datetime import date, datetime, timedelta

import requests
from flask import abort, current_app, flash, g, redirect, render_template, request, send_file, url_for

from . import content as cms
from . import db, security
from .admin import CONFIRM_DELETE, _tz, bp, like, page_args, password_reentry, typed_confirmation
from .api import DEFAULT_FEATURES, DEFAULT_PREMIUM_FEATURES, DEFAULT_PRODUCTS, DEFAULT_ZAKAT
from .rbac import audit, can, require
from .services import (ServiceError, backup_path, create_backup, list_backups, restore_backup, reverify_purchase,
                       validate_backup)

METHODS = ["DIYANET", "MUSLIM_WORLD_LEAGUE", "UMM_AL_QURA", "EGYPTIAN", "KARACHI", "ISNA", "DUBAI", "QATAR",
           "KUWAIT", "SINGAPORE", "JAKIM", "KEMENAG", "TEHRAN", "JAFARI", "FRANCE_UOIF", "RUSSIA"]
PRAYER_KEYS = [("fajr", "İmsak/Sabah"), ("sunrise", "Güneş"), ("dhuhr", "Öğle"), ("asr", "İkindi"),
               ("maghrib", "Akşam"), ("isha", "Yatsı")]
LICENSES = ["CC0 1.0", "Kamu malı (public domain)", "CC BY 4.0", "CC BY-SA 4.0", "CC BY 3.0", "CC BY-SA 3.0",
            "Kendi kaydımız (tüm haklar bizde)", "Yazılı kullanım izni"]
AUDIO_EXT = {"audio/mpeg": "mp3", "audio/ogg": "ogg", "audio/mp4": "m4a"}
PREMIUM_FEATURE_LABELS = {"cloud_sync": "Bulut senkronizasyonu ve yedekleme", "advanced_stats": "Gelişmiş istatistikler",
                          "multi_hatim": "Birden fazla hatim takibi", "word_meanings": "Kelime kelime anlamlar"}
FEATURE_LABELS = {"mosque_map": "Cami haritası", "word_meanings": "Kelime anlamları", "education": "Eğitim merkezi",
                  "quiz": "Bilgi yarışması", "account_sync": "Hesap ve senkronizasyon", "announcements": "Duyurular"}


# ------------------------------------------------------------------ helpers
def tabular_month_start(year: int, month: int) -> date:
    """Arithmetic (tabular) Islamic calendar — used only as a plausibility check for corrections."""
    jd = 1 + -(-(295 * (month - 1)) // 10) + (year - 1) * 354 + (3 + 11 * year) // 30 + 1948439.5 - 1
    return date.fromordinal(int(jd - 1721424.5))


def sniff_audio(head: bytes) -> str | None:
    if head[:3] == b"ID3" or (len(head) > 1 and head[0] == 0xFF and (head[1] & 0xE0) == 0xE0):
        return "audio/mpeg"
    if head[:4] == b"OggS":
        return "audio/ogg"
    if head[4:8] == b"ftyp":
        return "audio/mp4"
    return None


def parse_local_datetime(value: str) -> int | None:
    value = (value or "").strip()
    if not value:
        return None
    try:
        return int(datetime.fromisoformat(value).replace(tzinfo=_tz()).timestamp())
    except ValueError:
        return -1


def local_input(ts: int | None) -> str:
    return datetime.fromtimestamp(ts, _tz()).strftime("%Y-%m-%dT%H:%M") if ts else ""


# ------------------------------------------------------------------ languages
@bp.route("/languages", methods=["GET", "POST"])
@require("content.view")
def languages():
    if request.method == "POST":
        if not can("languages.manage"):
            abort(403)
        code = (request.form.get("code") or "").strip().lower()
        name = (request.form.get("name") or "").strip()
        native = (request.form.get("native_name") or "").strip()
        if not re.fullmatch(r"[a-z]{2,3}", code) or not name or not native:
            flash("Dil kodu 2-3 küçük harf olmalı (ISO 639); ad ve yerel ad zorunlu.", "error")
        else:
            try:
                sort = int(request.form.get("sort") or 100)
            except ValueError:
                sort = 100
            db.execute("INSERT INTO languages(code, name, native_name, rtl, enabled, sort) VALUES(?,?,?,?,?,?) "
                       "ON CONFLICT(code) DO UPDATE SET name=excluded.name, native_name=excluded.native_name, "
                       "rtl=excluded.rtl, enabled=excluded.enabled, sort=excluded.sort",
                       (code, name[:60], native[:60], int(request.form.get("rtl") == "1"),
                        int(request.form.get("enabled") == "1"), sort))
            audit("language.save", code, {"enabled": request.form.get("enabled") == "1"})
            flash("Dil kaydedildi.", "success")
        return redirect(url_for("admin.languages"))
    rows = db.query("SELECT l.*, (SELECT COUNT(*) FROM content_items c WHERE c.lang = l.code AND c.deleted_at IS NULL "
                    "AND c.published_snapshot IS NOT NULL) AS published FROM languages l ORDER BY sort, code")
    return render_template("admin/languages.html", rows=rows)


# ------------------------------------------------------------------ Hijri corrections
@bp.route("/hijri", methods=["GET", "POST"])
@require("calendar.manage")
def hijri():
    if request.method == "POST":
        f = request.form
        errors = []
        region = (f.get("region") or "").strip().upper()
        if not re.fullmatch(r"[A-Z]{2}|GLOBAL", region):
            errors.append("Bölge iki harfli ülke kodu (ör. TR) veya GLOBAL olmalı.")
        try:
            year, month = int(f.get("hijri_year", "")), int(f.get("hijri_month", ""))
            start = date.fromisoformat(f.get("gregorian_start", ""))
            if not (1400 <= year <= 1600 and 1 <= month <= 12):
                raise ValueError
        except ValueError:
            errors.append("Hicri yıl (1400-1600), ay (1-12) ve miladi tarih (YYYY-AA-GG) geçerli olmalı.")
            year = month = 0
            start = None
        source = (f.get("source") or "").strip()
        if not source:
            errors.append("Kaynak zorunludur (ör. 'Diyanet İşleri Başkanlığı 2027 dini günler takvimi').")
        if start is not None and not errors:
            diff = (start - tabular_month_start(year, month)).days
            if abs(diff) > 3:
                errors.append(f"Bu tarih hesaplanan ay başından {diff} gün farklı; yıl/ayı kontrol edin (en fazla ±3).")
        if errors:
            for e in errors:
                flash(e, "error")
        else:
            db.execute("INSERT INTO hijri_corrections(region, hijri_year, hijri_month, gregorian_start, source, note, "
                       "updated_by, updated_at) VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(region, hijri_year, hijri_month) "
                       "DO UPDATE SET gregorian_start=excluded.gregorian_start, source=excluded.source, "
                       "note=excluded.note, updated_by=excluded.updated_by, updated_at=excluded.updated_at",
                       (region, year, month, start.isoformat(), source[:300], (f.get("note") or "").strip()[:500],
                        g.admin["id"], db.now()))
            audit("hijri.save", f"{region} {year}/{month}", {"start": start.isoformat()})
            flash("Hicri ay başlangıcı kaydedildi. Uygulamalar bir sonraki eşitlemede kullanır.", "success")
        return redirect(url_for("admin.hijri"))
    rows = db.query("SELECT * FROM hijri_corrections ORDER BY region, hijri_year DESC, hijri_month DESC")
    return render_template("admin/hijri.html", rows=rows)


@bp.post("/hijri/<int:cid>/delete")
@require("calendar.manage")
def hijri_delete(cid: int):
    row = db.one("SELECT * FROM hijri_corrections WHERE id = ?", (cid,))
    if row is not None:
        db.execute("DELETE FROM hijri_corrections WHERE id = ?", (cid,))
        audit("hijri.delete", f"{row['region']} {row['hijri_year']}/{row['hijri_month']}")
        flash("Düzeltme silindi.", "success")
    return redirect(url_for("admin.hijri"))


# ------------------------------------------------------------------ prayer-time rules
@bp.route("/prayer", methods=["GET", "POST"])
@require("prayer.manage")
def prayer_rules():
    if request.method == "POST":
        f = request.form
        country = (f.get("country") or "").strip().upper()
        city = (f.get("city") or "").strip()[:80]
        method = f.get("method") or None
        asr = f.get("asr") or None
        errors = []
        if not re.fullmatch(r"[A-Z]{2}", country):
            errors.append("Ülke kodu iki harf olmalı (ör. TR, DE).")
        if method and method not in METHODS:
            errors.append("Geçersiz hesaplama yöntemi.")
        if asr and asr not in {"STANDARD", "HANAFI"}:
            errors.append("Geçersiz ikindi hesabı.")
        offsets = {}
        for key, label in PRAYER_KEYS:
            raw = (f.get(f"off_{key}") or "").strip()
            if raw:
                try:
                    value = int(raw)
                    if not -30 <= value <= 30:
                        raise ValueError
                    if value:
                        offsets[key] = value
                except ValueError:
                    errors.append(f"{label} düzeltmesi -30 ile 30 dakika arasında olmalı.")
        note = (f.get("note") or "").strip()
        if offsets and not note:
            errors.append("Dakika düzeltmesi girdiyseniz kaynağını/sebebini not alanına yazın.")
        if errors:
            for e in errors:
                flash(e, "error")
        else:
            db.execute("INSERT INTO prayer_rules(country, city, method, asr, offsets_json, note, enabled, updated_by, "
                       "updated_at) VALUES(?,?,?,?,?,?,?,?,?) ON CONFLICT(country, city) DO UPDATE SET "
                       "method=excluded.method, asr=excluded.asr, offsets_json=excluded.offsets_json, note=excluded.note, "
                       "enabled=excluded.enabled, updated_by=excluded.updated_by, updated_at=excluded.updated_at",
                       (country, city, method, asr, json.dumps(offsets), note[:500], int(f.get("enabled") == "1"),
                        g.admin["id"], db.now()))
            audit("prayer_rule.save", f"{country}/{city or '*'}", {"method": method, "asr": asr, "offsets": offsets})
            flash("Kural kaydedildi.", "success")
        return redirect(url_for("admin.prayer_rules"))
    rows = db.query("SELECT * FROM prayer_rules ORDER BY country, city")
    return render_template("admin/prayer_rules.html", rows=rows, methods=METHODS, prayer_keys=PRAYER_KEYS,
                           loads=json.loads)


@bp.post("/prayer/<int:rid>/delete")
@require("prayer.manage")
def prayer_rule_delete(rid: int):
    row = db.one("SELECT * FROM prayer_rules WHERE id = ?", (rid,))
    if row is not None:
        db.execute("DELETE FROM prayer_rules WHERE id = ?", (rid,))
        audit("prayer_rule.delete", f"{row['country']}/{row['city'] or '*'}")
        flash("Kural silindi.", "success")
    return redirect(url_for("admin.prayer_rules"))


# ------------------------------------------------------------------ adhans
@bp.get("/adhans")
@require("adhan.manage")
def adhans():
    return render_template("admin/adhans.html", rows=db.query("SELECT * FROM adhans ORDER BY id"))


@bp.route("/adhans/new", methods=["GET", "POST"])
@bp.route("/adhans/<int:aid>", methods=["GET", "POST"])
@require("adhan.manage")
def adhan_form(aid: int | None = None):
    cfg = current_app.config["QIBLIO"]
    row = db.one("SELECT * FROM adhans WHERE id = ?", (aid,)) if aid else None
    if aid and row is None:
        abort(404)
    if request.method == "POST":
        f = request.form
        errors = []
        title = (f.get("title") or "").strip()
        source_url = (f.get("source_url") or "").strip()
        license_ = f.get("license") or ""
        attribution = (f.get("attribution") or "").strip()
        external = (f.get("external_url") or "").strip()
        if not title:
            errors.append("Başlık zorunludur.")
        if not re.fullmatch(r"https?://\S+", source_url):
            errors.append("Kaynak sayfası bağlantısı zorunludur (lisansın görüldüğü sayfa).")
        if license_ not in LICENSES:
            errors.append("Lisans listeden seçilmeli. Lisansı belirsiz ses eklenemez.")
        if not attribution:
            errors.append("Atıf metni zorunludur (okuyan, yükleyen, lisans).")
        if external and not re.fullmatch(r"https://\S+", external):
            errors.append("Harici dosya bağlantısı https ile başlamalı.")
        upload = request.files.get("file")
        file_info = None
        if upload and upload.filename:
            head = upload.stream.read(16)
            mime = sniff_audio(head)
            if mime is None:
                errors.append("Dosya MP3, OGG veya M4A ses dosyası değil.")
            else:
                os.makedirs(cfg.upload_dir, exist_ok=True)
                name = f"{uuid.uuid4().hex}.{AUDIO_EXT[mime]}"
                path = os.path.join(cfg.upload_dir, name)
                digest = hashlib.sha256(head)
                size = len(head)
                with open(path, "wb") as out:
                    out.write(head)
                    for chunk in iter(lambda: upload.stream.read(65536), b""):
                        out.write(chunk)
                        digest.update(chunk)
                        size += len(chunk)
                file_info = (name, mime, size, digest.hexdigest())
        if not errors and not (file_info or external or (row and (row["filename"] or row["external_url"]))):
            errors.append("Bir ses dosyası yükleyin veya harici https bağlantısı girin.")
        if errors:
            if file_info:
                os.remove(os.path.join(cfg.upload_dir, file_info[0]))
            for e in errors:
                flash(e, "error")
        else:
            try:
                duration = int(f.get("duration_sec") or 0) or None
            except ValueError:
                duration = None
            now = db.now()
            values = [title[:200], (f.get("reciter") or "").strip()[:200] or None, external or None, source_url[:500],
                      license_, attribution[:1000], duration]
            if row is None:
                cur = db.execute("INSERT INTO adhans(title, reciter, external_url, source_url, license, attribution, "
                                 "duration_sec, status, created_by, created_at, updated_at) VALUES(?,?,?,?,?,?,?,"
                                 "'draft',?,?,?)", values + [g.admin["id"], now, now])
                aid = cur.lastrowid
            else:
                db.execute("UPDATE adhans SET title=?, reciter=?, external_url=?, source_url=?, license=?, attribution=?, "
                           "duration_sec=?, status=CASE WHEN status='published' THEN 'review' ELSE status END, "
                           "updated_at=? WHERE id=?", values + [now, aid])
            if file_info:
                old = row["filename"] if row else None
                db.execute("UPDATE adhans SET filename=?, mime=?, size=?, sha256=? WHERE id=?", (*file_info, aid))
                if old:
                    try:
                        os.remove(os.path.join(cfg.upload_dir, old))
                    except OSError:
                        pass
            audit("adhan.save", f"adhan#{aid}", {"title": title, "license": license_})
            flash("Ezan kaydı kaydedildi." + (" Yayındaydı; değişiklik sonrası yeniden onay gerekir."
                                              if row is not None and row["status"] == "published" else ""), "success")
            return redirect(url_for("admin.adhan_form", aid=aid))
        row = db.one("SELECT * FROM adhans WHERE id = ?", (aid,)) if aid else None
    return render_template("admin/adhan_form.html", row=row, licenses=LICENSES)


@bp.post("/adhans/<int:aid>/action")
@require("adhan.manage")
def adhan_action(aid: int):
    row = db.one("SELECT * FROM adhans WHERE id = ?", (aid,))
    if row is None:
        abort(404)
    action = request.form.get("action")
    transitions = {"submit": ("draft", "review"), "approve": ("review", "published"),
                   "unpublish": ("published", "archived"), "restore": ("archived", "draft")}
    if action == "delete":
        if not typed_confirmation(CONFIRM_DELETE):
            flash(f"Silmek için '{CONFIRM_DELETE}' yazın.", "error")
            return redirect(url_for("admin.adhan_form", aid=aid))
        db.execute("DELETE FROM adhans WHERE id = ?", (aid,))
        if row["filename"]:
            try:
                os.remove(os.path.join(current_app.config["QIBLIO"].upload_dir, row["filename"]))
            except OSError:
                pass
        audit("adhan.delete", f"adhan#{aid}", {"title": row["title"]})
        flash("Ezan kaydı silindi.", "success")
        return redirect(url_for("admin.adhans"))
    if action not in transitions or row["status"] != transitions[action][0]:
        flash("Bu işlem mevcut durumda yapılamaz.", "error")
    else:
        db.execute("UPDATE adhans SET status = ?, updated_at = ? WHERE id = ?", (transitions[action][1], db.now(), aid))
        audit(f"adhan.{action}", f"adhan#{aid}", {"title": row["title"]})
        flash("Durum güncellendi.", "success")
    return redirect(url_for("admin.adhan_form", aid=aid))


@bp.get("/adhans/<int:aid>/file")
@require("adhan.manage")
def adhan_preview(aid: int):
    row = db.one("SELECT * FROM adhans WHERE id = ? AND filename IS NOT NULL", (aid,))
    if row is None:
        abort(404)
    return send_file(os.path.join(current_app.config["QIBLIO"].upload_dir, row["filename"]), mimetype=row["mime"],
                     conditional=True)


# ------------------------------------------------------------------ announcements
@bp.get("/announcements")
@require("announce.edit")
def announcements():
    rows = db.query("SELECT * FROM announcements ORDER BY id DESC LIMIT 200")
    return render_template("admin/announcements.html", rows=rows, now=db.now())


@bp.route("/announcements/new", methods=["GET", "POST"])
@bp.route("/announcements/<int:nid>", methods=["GET", "POST"])
@require("announce.edit")
def announcement_form(nid: int | None = None):
    row = db.one("SELECT * FROM announcements WHERE id = ?", (nid,)) if nid else None
    if nid and row is None:
        abort(404)
    if request.method == "POST":
        f = request.form
        errors = []
        lang = f.get("lang") or ""
        if lang != "all" and not db.one("SELECT 1 FROM languages WHERE code = ?", (lang,)):
            errors.append("Geçersiz dil.")
        title, body, link = (f.get("title") or "").strip(), (f.get("body") or "").strip(), (f.get("link") or "").strip()
        if not title or not body:
            errors.append("Başlık ve metin zorunludur.")
        if len(title) > 120 or len(body) > 2000:
            errors.append("Başlık en fazla 120, metin en fazla 2000 karakter olabilir.")
        if link and not re.fullmatch(r"https://\S+", link):
            errors.append("Bağlantı https:// ile başlamalı.")
        starts, ends = parse_local_datetime(f.get("starts_at", "")), parse_local_datetime(f.get("ends_at", ""))
        if starts == -1 or ends == -1:
            errors.append("Tarih biçimi geçersiz.")
        elif starts and ends and ends <= starts:
            errors.append("Bitiş, başlangıçtan sonra olmalı.")
        if errors:
            for e in errors:
                flash(e, "error")
        else:
            now = db.now()
            values = [lang, title, body, link or None, starts, ends, int(f.get("notify") == "1")]
            if row is None:
                nid = db.execute("INSERT INTO announcements(lang, title, body, link, starts_at, ends_at, notify, status, "
                                 "created_by, created_at, updated_at) VALUES(?,?,?,?,?,?,?,'draft',?,?,?)",
                                 values + [g.admin["id"], now, now]).lastrowid
            else:
                db.execute("UPDATE announcements SET lang=?, title=?, body=?, link=?, starts_at=?, ends_at=?, notify=?, "
                           "status=CASE WHEN status='published' THEN 'review' ELSE status END, updated_at=? WHERE id=?",
                           values + [now, nid])
            audit("announcement.save", f"announcement#{nid}", {"title": title})
            flash("Duyuru kaydedildi.", "success")
            return redirect(url_for("admin.announcement_form", nid=nid))
    langs = db.query("SELECT code, native_name FROM languages WHERE enabled = 1 ORDER BY sort")
    return render_template("admin/announcement_form.html", row=row, langs=langs, local_input=local_input)


@bp.post("/announcements/<int:nid>/action")
@require("announce.edit")
def announcement_action(nid: int):
    row = db.one("SELECT * FROM announcements WHERE id = ?", (nid,))
    if row is None:
        abort(404)
    action = request.form.get("action")
    transitions = {"submit": ({"draft"}, "review"), "approve": ({"review", "draft"}, "published"),
                   "unpublish": ({"published"}, "archived"), "restore": ({"archived"}, "draft")}
    if action in {"approve", "unpublish", "delete"} and not can("announce.publish"):
        abort(403)
    if action == "delete":
        if not typed_confirmation(CONFIRM_DELETE):
            flash(f"Silmek için '{CONFIRM_DELETE}' yazın.", "error")
            return redirect(url_for("admin.announcement_form", nid=nid))
        db.execute("DELETE FROM announcements WHERE id = ?", (nid,))
        audit("announcement.delete", f"announcement#{nid}", {"title": row["title"]})
        flash("Duyuru silindi.", "success")
        return redirect(url_for("admin.announcements"))
    if action not in transitions or row["status"] not in transitions[action][0]:
        flash("Bu işlem mevcut durumda yapılamaz.", "error")
    else:
        db.execute("UPDATE announcements SET status = ?, updated_at = ? WHERE id = ?",
                   (transitions[action][1], db.now(), nid))
        audit(f"announcement.{action}", f"announcement#{nid}", {"title": row["title"]})
        flash("Durum güncellendi.", "success")
    return redirect(url_for("admin.announcement_form", nid=nid))


# ------------------------------------------------------------------ statistics
def _bars(values: list[float], height: int = 120) -> list[int]:
    peak = max(values) if values and max(values) > 0 else 1
    return [int(round(v / peak * height)) for v in values]


@bp.get("/stats")
@require("stats.view")
def stats():
    try:
        days = min(365, max(7, int(request.args.get("days", "30"))))
    except ValueError:
        days = 30
    start = date.today() - timedelta(days=days - 1)
    stored = {r["day"]: r for r in db.query("SELECT * FROM stats_daily WHERE day >= ?", (start.isoformat(),))}
    series = []
    for i in range(days):
        d = (start + timedelta(days=i)).isoformat()
        r = stored.get(d)
        reports = r["reports"] if r else 0
        series.append({"day": d, "reports": reports, "prayers": r["prayers"] if r else 0,
                       "avg_prayers": round(r["prayers"] / reports, 2) if r and reports else 0,
                       "dhikr": r["dhikr"] if r else 0, "pages": r["quran_pages"] if r else 0,
                       "goals": r["goals"] if r else 0, "kaza": r["kaza"] if r else 0})
    totals = {k: sum(s[k] for s in series) for k in ("reports", "prayers", "dhikr", "pages", "goals", "kaza")}
    signups = {r["d"]: r["c"] for r in db.query(
        "SELECT date(created_at, 'unixepoch') AS d, COUNT(*) AS c FROM app_users WHERE created_at >= ? GROUP BY d",
        (int(datetime.combine(start, datetime.min.time()).timestamp()),))}
    charts = {key: _bars([s[key] for s in series]) for key in ("reports", "avg_prayers", "dhikr", "pages")}
    signup_series = [signups.get(s["day"], 0) for s in series]
    return render_template("admin/stats.html", series=series, totals=totals, charts=charts, days=days,
                           signups=signup_series, signup_bars=_bars(signup_series))


# ------------------------------------------------------------------ backups, export, import
@bp.get("/backups")
@require("backup.create")
def backups():
    cfg = current_app.config["QIBLIO"]
    return render_template("admin/backups.html", rows=list_backups(cfg), backup_dir=cfg.backup_dir)


@bp.post("/backups/create")
@require("backup.create")
def backup_create():
    name = create_backup(current_app.config["QIBLIO"], "elle")
    audit("backup.create", name)
    flash(f"Yedek alındı: {name}", "success")
    return redirect(url_for("admin.backups"))


@bp.get("/backups/<name>/download")
@require("backup.create")
def backup_download(name: str):
    path = backup_path(current_app.config["QIBLIO"], name)
    if path is None:
        abort(404)
    audit("backup.download", name)
    return send_file(path, as_attachment=True, download_name=name, mimetype="application/vnd.sqlite3")


@bp.post("/backups/restore")
@require("backup.restore")
def backup_restore():
    cfg = current_app.config["QIBLIO"]
    if not password_reentry() or not typed_confirmation("GERİ YÜKLE"):
        flash("Geri yükleme için şifrenizi girin ve onay kutusuna 'GERİ YÜKLE' yazın.", "error")
        return redirect(url_for("admin.backups"))
    upload = request.files.get("file")
    temp_path = None
    if upload and upload.filename:
        fd, temp_path = tempfile.mkstemp(suffix=".db", dir=cfg.backup_dir if os.path.isdir(cfg.backup_dir) else None)
        with os.fdopen(fd, "wb") as out:
            upload.save(out)
        path = temp_path
        label = f"yüklenen dosya ({upload.filename[:60]})"
    else:
        path = backup_path(cfg, request.form.get("name", ""))
        label = request.form.get("name", "")
    try:
        if path is None:
            flash("Yedek bulunamadı.", "error")
            return redirect(url_for("admin.backups"))
        problems = validate_backup(path)
        if problems:
            for p in problems:
                flash(p, "error")
            return redirect(url_for("admin.backups"))
        actor = dict(g.admin)
        safety = restore_backup(cfg, path)
        audit("backup.restore", label, {"safety_backup": safety}, admin=actor)
    finally:
        if temp_path and os.path.exists(temp_path):
            os.remove(temp_path)
    flash(f"Geri yükleme tamamlandı. Önceki veriler '{safety}' adıyla yedeklendi. Lütfen yeniden giriş yapın.",
          "success")
    return redirect(url_for("admin.login"))


@bp.get("/export/content.json")
@require("backup.create")
def export_content():
    items = []
    for r in db.query("SELECT * FROM content_items WHERE deleted_at IS NULL ORDER BY type, group_key, lang"):
        items.append({"type": r["type"], "lang": r["lang"], "group": r["group_key"], "title": r["title"],
                      "status": r["status"], "data": json.loads(r["data_json"]), "sources": json.loads(r["sources_json"]),
                      "machine_translation": bool(r["machine_translation"]), "version": r["version"]})
    payload = {
        "format": "qiblio-content-export", "version": 1, "exported_at": db.now(), "items": items,
        "hijri_corrections": [dict(r) for r in db.query("SELECT region, hijri_year, hijri_month, gregorian_start, source, "
                                                        "note FROM hijri_corrections")],
        "prayer_rules": [dict(r) for r in db.query("SELECT country, city, method, asr, offsets_json, note, enabled "
                                                   "FROM prayer_rules")],
        "languages": [dict(r) for r in db.query("SELECT * FROM languages")],
    }
    audit("content.export", None, {"items": len(items)})
    resp = current_app.response_class(json.dumps(payload, ensure_ascii=False, indent=1), mimetype="application/json")
    resp.headers["Content-Disposition"] = f"attachment; filename=qiblio-icerik-{date.today().isoformat()}.json"
    return resp


@bp.post("/import/content")
@require("content.import")
def import_content():
    upload = request.files.get("file")
    try:
        payload = json.loads(upload.read().decode("utf-8")) if upload else None
    except (ValueError, UnicodeDecodeError):
        payload = None
    if not isinstance(payload, dict) or not isinstance(payload.get("items"), list):
        flash("Geçerli bir Qıblio içerik dosyası (JSON) seçin.", "error")
        return redirect(url_for("admin.backups"))
    with db.transaction():
        created, errors = cms.import_items(payload["items"], g.admin["id"], status="review")
        audit("content.import", None, {"created": created, "errors": len(errors)})
    flash(f"{created} içerik 'İncelemede' durumunda içe aktarıldı. Yayın için onay gerekir.", "success")
    for e in errors[:15]:
        flash(e, "error")
    return redirect(url_for("admin.backups"))


# ------------------------------------------------------------------ logs
@bp.get("/logs")
@require("logs.view")
def logs():
    tab = request.args.get("tab", "audit")
    q = (request.args.get("q") or "").strip()
    page, offset = page_args()
    if tab == "errors":
        rows = db.query("SELECT * FROM error_log ORDER BY id DESC LIMIT 100 OFFSET ?", (offset * 2,))
    else:
        if q:
            rows = db.query("SELECT * FROM audit_log WHERE action LIKE ? ESCAPE '\\' OR admin_name LIKE ? ESCAPE '\\' "
                            "OR target LIKE ? ESCAPE '\\' ORDER BY id DESC LIMIT 100 OFFSET ?",
                            (like(q), like(q), like(q), offset * 2))
        else:
            rows = db.query("SELECT * FROM audit_log ORDER BY id DESC LIMIT 100 OFFSET ?", (offset * 2,))
    return render_template("admin/logs.html", rows=rows, tab=tab, q=q, page=page)


# ------------------------------------------------------------------ feedback
@bp.get("/feedback")
@require("feedback.view")
def feedback():
    status = request.args.get("status", "new")
    rows = db.query("SELECT * FROM feedback WHERE (? = 'all' OR status = ?) ORDER BY id DESC LIMIT 200",
                    (status, status))
    return render_template("admin/feedback.html", rows=rows, status=status)


@bp.post("/feedback/<int:fid>")
@require("feedback.view")
def feedback_update(fid: int):
    status = request.form.get("status")
    if status not in {"new", "in_progress", "done", "spam"}:
        abort(400)
    db.execute("UPDATE feedback SET status = ?, note = ?, handled_by = ? WHERE id = ?",
               (status, (request.form.get("note") or "").strip()[:2000] or None, g.admin["id"], fid))
    audit("feedback.update", f"feedback#{fid}", {"status": status})
    flash("Geri bildirim güncellendi.", "success")
    return redirect(url_for("admin.feedback", status=request.args.get("status", "new")))


# ------------------------------------------------------------------ premium
@bp.get("/premium")
@require("premium.view")
def premium():
    cfg = current_app.config["QIBLIO"]
    rows = db.query("SELECT p.*, u.email FROM purchases p LEFT JOIN app_users u ON u.id = p.user_id "
                    "ORDER BY p.updated_at DESC LIMIT 200")
    grants = db.query("SELECT e.*, u.email, a.username AS granted_by_name FROM entitlement_grants e "
                      "JOIN app_users u ON u.id = e.user_id LEFT JOIN admin_users a ON a.id = e.granted_by "
                      "ORDER BY e.id DESC LIMIT 100")
    return render_template("admin/premium.html", rows=rows, grants=grants, cfg=cfg,
                           enabled=db.get_setting("premium_enabled", False),
                           products=db.get_setting("premium_products", DEFAULT_PRODUCTS),
                           features=db.get_setting("premium_features", DEFAULT_PREMIUM_FEATURES),
                           feature_labels=PREMIUM_FEATURE_LABELS, now=db.now())


@bp.post("/premium/<int:pid>/verify")
@require("premium.view")
def premium_verify(pid: int):
    cfg = current_app.config["QIBLIO"]
    row = db.one("SELECT * FROM purchases WHERE id = ?", (pid,))
    if row is None:
        abort(404)
    try:
        state = reverify_purchase(cfg, row)
        audit("premium.verify", f"purchase#{pid}", {"state": state})
        flash(f"Google Play durumu: {state}", "success")
    except ServiceError as exc:
        flash(exc.message, "error")
    except requests.RequestException:
        flash("Google Play'e bağlanılamadı. Daha sonra tekrar deneyin.", "error")
    return redirect(url_for("admin.premium"))


@bp.post("/premium/grant")
@require("premium.grant")
def premium_grant():
    email = (request.form.get("email") or "").strip().lower()
    reason = (request.form.get("reason") or "").strip()
    user = db.one("SELECT * FROM app_users WHERE email = ?", (email,))
    try:
        days = int(request.form.get("days") or 0)
    except ValueError:
        days = -1
    if user is None or not reason or days < 0 or days > 3650 or not password_reentry():
        flash("Kayıtlı bir kullanıcı e-postası, gerekçe, 0-3650 gün (0 = süresiz) ve şifreniz gerekli.", "error")
        return redirect(url_for("admin.premium"))
    expires = db.now() + days * 86400 if days else None
    db.execute("INSERT INTO entitlement_grants(user_id, reason, granted_by, expires_at, created_at) VALUES(?,?,?,?,?)",
               (user["id"], reason[:300], g.admin["id"], expires, db.now()))
    audit("premium.grant", email, {"days": days, "reason": reason})
    flash("Ödemesiz premium yetkisi tanımlandı (kullanıcıya satın alma gibi gösterilmez).", "success")
    return redirect(url_for("admin.premium"))


@bp.post("/premium/grant/<int:gid>/revoke")
@require("premium.grant")
def premium_revoke(gid: int):
    db.execute("UPDATE entitlement_grants SET revoked_at = ? WHERE id = ? AND revoked_at IS NULL", (db.now(), gid))
    audit("premium.revoke", f"grant#{gid}")
    flash("Yetki geri alındı.", "success")
    return redirect(url_for("admin.premium"))


# ------------------------------------------------------------------ settings
def _float(value: str | None, default: float | None) -> float | None:
    try:
        return round(float((value or "").replace(",", ".")), 2) if (value or "").strip() else default
    except ValueError:
        return default


@bp.route("/settings", methods=["GET", "POST"])
@require("settings.manage")
def settings():
    if request.method == "POST":
        f = request.form
        section = f.get("section")
        admin_id = g.admin["id"]
        if section == "features":
            db.set_setting("features", {k: f.get(f"feat_{k}") == "1" for k in DEFAULT_FEATURES}, admin_id)
        elif section == "premium":
            products = []
            for line in (f.get("products") or "").splitlines():
                parts = [p.strip() for p in line.split("|")]
                if parts[0] and re.fullmatch(r"[a-z0-9_.]{1,100}", parts[0]):
                    products.append({"id": parts[0], "period": parts[1] if len(parts) > 1 and parts[1] else "P1M"})
            db.set_setting("premium_enabled", f.get("premium_enabled") == "1", admin_id)
            db.set_setting("premium_products", products or DEFAULT_PRODUCTS, admin_id)
            db.set_setting("premium_features", [k for k in PREMIUM_FEATURE_LABELS if f.get(f"pf_{k}") == "1"], admin_id)
        elif section == "zakat":
            gold, silver = _float(f.get("nisab_gold_grams"), None), _float(f.get("nisab_silver_grams"), None)
            if not gold or not silver or gold <= 0 or silver <= 0 or not (f.get("zakat_source") or "").strip():
                flash("Nisap gramları pozitif olmalı ve kaynak yazılmalı.", "error")
                return redirect(url_for("admin.settings"))
            db.set_setting("zakat", {"nisab_gold_grams": gold, "nisab_silver_grams": silver,
                                     "basis": "silver" if f.get("basis") == "silver" else "gold",
                                     "source": f.get("zakat_source", "").strip()[:500]}, admin_id)
            amount = _float(f.get("fitre_amount"), None)
            if amount is not None:
                if amount <= 0 or not (f.get("fitre_source") or "").strip() or not (f.get("fitre_year") or "").isdigit():
                    flash("Fitre tutarı için yıl ve kaynak zorunludur.", "error")
                    return redirect(url_for("admin.settings"))
                db.set_setting("fitre", {"year": int(f["fitre_year"]), "amount": amount,
                                         "currency": (f.get("fitre_currency") or "TRY").strip().upper()[:3],
                                         "source": f["fitre_source"].strip()[:500],
                                         "note": (f.get("fitre_note") or "").strip()[:500]}, admin_id)
            else:
                db.set_setting("fitre", None, admin_id)
        elif section == "maintenance":
            db.set_setting("maintenance", {"active": f.get("active") == "1",
                                           "message": (f.get("message") or "").strip()[:500]}, admin_id)
        elif section == "workflow":
            db.set_setting("four_eyes", f.get("four_eyes") == "1", admin_id)
            db.set_setting("allow_direct_publish", f.get("allow_direct_publish") == "1", admin_id)
        elif section == "security":
            db.set_setting("require_2fa", f.get("require_2fa") == "1", admin_id)
        else:
            abort(400)
        audit("settings.update", section)
        flash("Ayarlar kaydedildi.", "success")
        return redirect(url_for("admin.settings"))
    return render_template(
        "admin/settings.html", features={**DEFAULT_FEATURES, **db.get_setting("features", {})},
        feature_labels=FEATURE_LABELS, premium_enabled=db.get_setting("premium_enabled", False),
        products=db.get_setting("premium_products", DEFAULT_PRODUCTS),
        premium_features=db.get_setting("premium_features", DEFAULT_PREMIUM_FEATURES),
        premium_feature_labels=PREMIUM_FEATURE_LABELS, zakat=db.get_setting("zakat", DEFAULT_ZAKAT),
        fitre=db.get_setting("fitre", None) or {}, maintenance=db.get_setting("maintenance", {}),
        four_eyes=db.get_setting("four_eyes", False), allow_direct_publish=db.get_setting("allow_direct_publish", False),
        require_2fa=db.get_setting("require_2fa", False), cfg=current_app.config["QIBLIO"])


# ------------------------------------------------------------------ Mevlid-i Şerif (premium)
MEVLID_LICENSES = LICENSES + ["Kamu malı metin (müellif 1422'de vefat etti)"]


@bp.get("/mevlid")
@require("mevlid.manage")
def mevlid():
    from . import access
    from .api import _premium_system_active

    return render_template(
        "admin/mevlid.html", rows=db.query("SELECT * FROM mevlid_sections ORDER BY sort_order, id"),
        policy=access.load_policy(db.get_setting), modes=access.MODE_LABELS,
        groups=db.query("SELECT gr.id, gr.name, (SELECT COUNT(*) FROM app_user_group_members m WHERE m.group_id = gr.id) "
                        "AS members FROM app_user_groups gr ORDER BY gr.name"),
        premium_active=_premium_system_active(),
    )


@bp.route("/mevlid/new", methods=["GET", "POST"])
@bp.route("/mevlid/<int:mid>", methods=["GET", "POST"])
@require("mevlid.manage")
def mevlid_form(mid: int | None = None):
    """A Mevlid section: text and / or a recording. Recordings, performances and edited texts are
    protected works; nothing is published without a rights holder, a licence and the page where the
    permission can be checked."""
    cfg = current_app.config["QIBLIO"]
    row = db.one("SELECT * FROM mevlid_sections WHERE id = ?", (mid,)) if mid else None
    if mid and row is None:
        abort(404)
    if request.method == "POST":
        f = request.form
        errors = []
        title = (f.get("title") or "").strip()
        text = (f.get("text") or "").strip()
        rights_holder = (f.get("rights_holder") or "").strip()
        license_ = f.get("license") or ""
        source_url = (f.get("source_url") or "").strip()
        attribution = (f.get("attribution") or "").strip()
        if not title:
            errors.append("Başlık zorunludur.")
        if not rights_holder:
            errors.append("Hak sahibi zorunludur (metni hazırlayan / kaydı yapan / izni veren).")
        if license_ not in MEVLID_LICENSES:
            errors.append("Lisans listeden seçilmeli. Hakları doğrulanmamış içerik eklenemez.")
        if not re.fullmatch(r"https?://\S+", source_url):
            errors.append("İzin veya lisansın görüldüğü sayfa bağlantısı zorunludur.")
        if not attribution:
            errors.append("Atıf metni zorunludur.")
        upload = request.files.get("file")
        file_info = None
        if upload and upload.filename:
            head = upload.stream.read(16)
            mime = sniff_audio(head)
            if mime is None:
                errors.append("Dosya MP3, OGG veya M4A ses dosyası değil.")
            else:
                os.makedirs(cfg.upload_dir, exist_ok=True)
                name = f"mevlid-{uuid.uuid4().hex}.{AUDIO_EXT[mime]}"
                path = os.path.join(cfg.upload_dir, name)
                digest = hashlib.sha256(head)
                size = len(head)
                with open(path, "wb") as out:
                    out.write(head)
                    for chunk in iter(lambda: upload.stream.read(65536), b""):
                        out.write(chunk)
                        digest.update(chunk)
                        size += len(chunk)
                file_info = (name, mime, size, digest.hexdigest())
        if not errors and not (text or file_info or (row and row["filename"])):
            errors.append("Metin girin veya bir ses dosyası yükleyin.")
        if errors:
            if file_info:
                os.remove(os.path.join(cfg.upload_dir, file_info[0]))
            for e in errors:
                flash(e, "error")
        else:
            try:
                duration = int(f.get("duration_sec") or 0) or None
                order = int(f.get("sort_order") or 0)
            except ValueError:
                duration, order = None, 0
            now = db.now()
            values = [title[:200], order, text[:100000] or None, (f.get("text_source") or "").strip()[:500] or None,
                      (f.get("performer") or "").strip()[:200] or None, rights_holder[:300], license_, source_url[:500],
                      attribution[:1000], duration, 1 if f.get("premium", "1") == "1" else 0]
            if row is None:
                cur = db.execute("INSERT INTO mevlid_sections(title, sort_order, text, text_source, performer, rights_holder, "
                                 "license, source_url, attribution, duration_sec, premium, status, created_by, created_at, "
                                 "updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,'draft',?,?,?)", values + [g.admin["id"], now, now])
                mid = cur.lastrowid
            else:
                db.execute("UPDATE mevlid_sections SET title=?, sort_order=?, text=?, text_source=?, performer=?, rights_holder=?, "
                           "license=?, source_url=?, attribution=?, duration_sec=?, premium=?, "
                           "status=CASE WHEN status='published' THEN 'review' ELSE status END, updated_at=? WHERE id=?",
                           values + [now, mid])
            if file_info:
                old = row["filename"] if row else None
                db.execute("UPDATE mevlid_sections SET filename=?, mime=?, size=?, sha256=? WHERE id=?", (*file_info, mid))
                if old:
                    try:
                        os.remove(os.path.join(cfg.upload_dir, old))
                    except OSError:
                        pass
            audit("mevlid.save", f"mevlid#{mid}", {"title": title, "license": license_, "rights_holder": rights_holder})
            flash("Mevlid bölümü kaydedildi." + (" Yayındaydı; değişiklik sonrası yeniden onay gerekir."
                                                if row is not None and row["status"] == "published" else ""), "success")
            return redirect(url_for("admin.mevlid_form", mid=mid))
        row = db.one("SELECT * FROM mevlid_sections WHERE id = ?", (mid,)) if mid else None
    return render_template("admin/mevlid_form.html", row=row, licenses=MEVLID_LICENSES)


@bp.post("/mevlid/<int:mid>/action")
@require("mevlid.manage")
def mevlid_action(mid: int):
    row = db.one("SELECT * FROM mevlid_sections WHERE id = ?", (mid,))
    if row is None:
        abort(404)
    action = request.form.get("action")
    transitions = {"submit": ("draft", "review"), "approve": ("review", "published"),
                   "unpublish": ("published", "archived"), "restore": ("archived", "draft")}
    if action == "delete":
        if not typed_confirmation(CONFIRM_DELETE):
            flash(f"Silmek için '{CONFIRM_DELETE}' yazın.", "error")
            return redirect(url_for("admin.mevlid_form", mid=mid))
        db.execute("DELETE FROM mevlid_sections WHERE id = ?", (mid,))
        if row["filename"]:
            try:
                os.remove(os.path.join(current_app.config["QIBLIO"].upload_dir, row["filename"]))
            except OSError:
                pass
        audit("mevlid.delete", f"mevlid#{mid}", {"title": row["title"]})
        flash("Mevlid bölümü silindi.", "success")
        return redirect(url_for("admin.mevlid"))
    if action not in transitions or row["status"] != transitions[action][0]:
        flash("Bu işlem mevcut durumda yapılamaz.", "error")
    else:
        db.execute("UPDATE mevlid_sections SET status = ?, updated_at = ? WHERE id = ?", (transitions[action][1], db.now(), mid))
        audit(f"mevlid.{action}", f"mevlid#{mid}", {"title": row["title"]})
        flash("Durum güncellendi.", "success")
    return redirect(url_for("admin.mevlid_form", mid=mid))


@bp.get("/mevlid/<int:mid>/file")
@require("mevlid.manage")
def mevlid_preview(mid: int):
    row = db.one("SELECT * FROM mevlid_sections WHERE id = ? AND filename IS NOT NULL", (mid,))
    if row is None:
        abort(404)
    return send_file(os.path.join(current_app.config["QIBLIO"].upload_dir, row["filename"]), mimetype=row["mime"],
                     conditional=True)


# ------------------------------------------------------------------ Mevlid access management (§25)
@bp.post("/mevlid/access")
@require("mevlid.manage")
def mevlid_access():
    """Changes who may open Mevlid-i Şerif. Takes effect on the next API request (no app update needed)."""
    from . import access

    f = request.form
    mode = f.get("mode", "")
    if mode not in access.MODES:
        flash("Geçersiz erişim modu.", "error")
        return redirect(url_for("admin.mevlid"))
    wanted = [int(x) for x in f.getlist("groups") if x.isdigit()]
    existing = {r["id"] for r in db.query("SELECT id FROM app_user_groups")}
    groups = sorted(set(wanted) & existing)
    if mode == "groups" and not groups:
        flash("Grup modunda en az bir kullanıcı grubu seçin (önce Kullanıcı grupları sayfasından grup oluşturun).", "error")
        return redirect(url_for("admin.mevlid"))
    include_premium = f.get("include_premium") == "1"
    before = access.load_policy(db.get_setting)
    admin_id = g.admin["id"]
    with db.transaction():
        db.set_setting("mevlid_access_mode", mode, admin_id)
        db.set_setting("mevlid_access_groups", groups, admin_id)
        db.set_setting("mevlid_groups_include_premium", include_premium, admin_id)
        audit("mevlid.access", "mevlid", {
            "before": {"mode": before.mode, "groups": list(before.groups), "include_premium": before.include_premium},
            "after": {"mode": mode, "groups": groups, "include_premium": include_premium},
        })
    flash("Mevlid erişim ayarı kaydedildi; uygulamalar bir sonraki açılışta yeni ayarı görür.", "success")
    return redirect(url_for("admin.mevlid"))


# ------------------------------------------------------------------ app user groups (§25)
GROUP_NAME = re.compile(r"^[\wÇĞİÖŞÜçğıöşüÂâÎîÛû .,'()\-]{2,80}$")


def _group_or_404(gid: int):
    row = db.one("SELECT * FROM app_user_groups WHERE id = ?", (gid,))
    if row is None:
        abort(404)
    return row


@bp.get("/user-groups")
@require("users.view")
def user_groups():
    rows = db.query("SELECT gr.*, (SELECT COUNT(*) FROM app_user_group_members m WHERE m.group_id = gr.id) AS members "
                    "FROM app_user_groups gr ORDER BY gr.name")
    used = set(db.get_setting("mevlid_access_groups", []) or [])
    return render_template("admin/user_groups.html", rows=rows, used=used)


@bp.post("/user-groups")
@require("users.manage")
def user_group_create():
    name = (request.form.get("name") or "").strip()
    description = (request.form.get("description") or "").strip()[:300]
    if not GROUP_NAME.match(name):
        flash("Grup adı 2–80 karakter olmalı (harf, rakam, boşluk ve . , ' ( ) - kullanılabilir).", "error")
        return redirect(url_for("admin.user_groups"))
    if db.one("SELECT 1 FROM app_user_groups WHERE name = ?", (name,)):
        flash("Bu adda bir grup zaten var.", "error")
        return redirect(url_for("admin.user_groups"))
    now = db.now()
    cur = db.execute("INSERT INTO app_user_groups(name, description, created_by, created_at, updated_at) VALUES(?,?,?,?,?)",
                     (name, description or None, g.admin["id"], now, now))
    audit("group.create", f"group#{cur.lastrowid}", {"name": name})
    flash("Grup oluşturuldu.", "success")
    return redirect(url_for("admin.user_group_detail", gid=cur.lastrowid))


@bp.get("/user-groups/<int:gid>")
@require("users.view")
def user_group_detail(gid: int):
    group = _group_or_404(gid)
    members = db.query("SELECT u.id, u.email, u.display_name, u.is_active, m.added_at FROM app_user_group_members m "
                       "JOIN app_users u ON u.id = m.user_id WHERE m.group_id = ? ORDER BY u.email", (gid,))
    used = gid in set(db.get_setting("mevlid_access_groups", []) or [])
    return render_template("admin/user_group_detail.html", group=group, members=members, used=used)


@bp.post("/user-groups/<int:gid>/action")
@require("users.manage")
def user_group_action(gid: int):
    group = _group_or_404(gid)
    action = request.form.get("action")
    target = f"group#{gid}"
    if action == "add_member":
        email = (request.form.get("email") or "").strip().lower()
        user = db.one("SELECT id, email FROM app_users WHERE email = ?", (email,)) if email else None
        if user is None:
            flash("Bu e-posta ile kayıtlı bir uygulama kullanıcısı bulunamadı.", "error")
        elif db.one("SELECT 1 FROM app_user_group_members WHERE group_id = ? AND user_id = ?", (gid, user["id"])):
            flash("Kullanıcı zaten bu grupta.", "info")
        else:
            db.execute("INSERT INTO app_user_group_members(group_id, user_id, added_by, added_at) VALUES(?,?,?,?)",
                       (gid, user["id"], g.admin["id"], db.now()))
            audit("group.add_member", target, {"group": group["name"], "user": user["email"]})
            flash("Kullanıcı gruba eklendi.", "success")
    elif action == "remove_member":
        uid = request.form.get("user_id", "")
        user = db.one("SELECT u.id, u.email FROM app_user_group_members m JOIN app_users u ON u.id = m.user_id "
                      "WHERE m.group_id = ? AND m.user_id = ?", (gid, int(uid) if uid.isdigit() else -1))
        if user is None:
            flash("Üye bulunamadı.", "error")
        else:
            db.execute("DELETE FROM app_user_group_members WHERE group_id = ? AND user_id = ?", (gid, user["id"]))
            audit("group.remove_member", target, {"group": group["name"], "user": user["email"]})
            flash("Kullanıcı gruptan çıkarıldı.", "success")
    elif action == "update":
        name = (request.form.get("name") or "").strip()
        description = (request.form.get("description") or "").strip()[:300]
        if not GROUP_NAME.match(name):
            flash("Grup adı 2–80 karakter olmalı.", "error")
        elif db.one("SELECT 1 FROM app_user_groups WHERE name = ? AND id != ?", (name, gid)):
            flash("Bu adda bir grup zaten var.", "error")
        else:
            db.execute("UPDATE app_user_groups SET name = ?, description = ?, updated_at = ? WHERE id = ?",
                       (name, description or None, db.now(), gid))
            audit("group.update", target, {"from": group["name"], "to": name})
            flash("Grup güncellendi.", "success")
    elif action == "delete":
        if not typed_confirmation(CONFIRM_DELETE):
            flash(f"Silmek için '{CONFIRM_DELETE}' yazın.", "error")
            return redirect(url_for("admin.user_group_detail", gid=gid))
        allowed = [x for x in (db.get_setting("mevlid_access_groups", []) or []) if x != gid]
        with db.transaction():
            db.execute("DELETE FROM app_user_groups WHERE id = ?", (gid,))
            db.set_setting("mevlid_access_groups", allowed, g.admin["id"])
            audit("group.delete", target, {"name": group["name"]})
        if db.get_setting("mevlid_access_mode", "section") == "groups" and not allowed:
            flash("Grup silindi. Mevlid grup modunda seçili grup kalmadı: grup üyesi olmayan herkes için kilitli "
                  "(güvenli varsayılan). Erişim ayarını gözden geçirin.", "warning")
        else:
            flash("Grup silindi.", "success")
        return redirect(url_for("admin.user_groups"))
    else:
        abort(400)
    return redirect(url_for("admin.user_group_detail", gid=gid))
