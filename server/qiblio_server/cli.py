"""Command line tools: `flask --app wsgi <command>` (or `docker compose exec server flask --app wsgi <command>`)."""
from __future__ import annotations

import glob
import json
import os
import sys

import click
from flask import Flask, current_app

from . import db, security
from .rbac import ROLES

SEED_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "seed")


def register(app: Flask) -> None:
    @app.cli.command("generate-keys")
    def generate_keys() -> None:
        """Yeni QIBLIO_SECRET_KEY ve QIBLIO_DATA_KEY değerleri üretir (.env dosyasına yapıştırın)."""
        from .keys import generate

        for name, value in generate().items():
            click.echo(f"{name}={value}")

    @app.cli.command("create-admin")
    @click.option("--username", prompt="Kullanıcı adı")
    @click.option("--name", "display_name", prompt="Ad soyad")
    @click.option("--email", default="", help="E-posta (isteğe bağlı)")
    @click.option("--role", type=click.Choice(ROLES), default="super_admin", show_default=True)
    def create_admin(username: str, display_name: str, email: str, role: str) -> None:
        """İlk (veya yeni) yöneticiyi oluşturur. Varsayılan şifre yoktur; şifreyi siz belirlersiniz."""
        username = username.strip().lower()
        from .admin import USERNAME

        if not USERNAME.match(username):
            raise click.ClickException("Kullanıcı adı 3-40 karakter; küçük harf, rakam, '.', '-' veya '_' olmalı.")
        if db.one("SELECT 1 FROM admin_users WHERE username = ?", (username,)):
            raise click.ClickException("Bu kullanıcı adı zaten var.")
        password = os.environ.get("QIBLIO_ADMIN_PASSWORD") or click.prompt(
            "Şifre (en az 12 karakter, harf ve rakam)", hide_input=True, confirmation_prompt="Şifre (tekrar)")
        problems = security.password_problems(password, 12)
        if problems:
            raise click.ClickException(" ".join(problems))
        now = db.now()
        db.execute("INSERT INTO admin_users(username, display_name, email, password_hash, role, created_at, updated_at) "
                   "VALUES(?,?,?,?,?,?,?)", (username, display_name.strip()[:100], email.strip() or None,
                                             security.hash_password(password), role, now, now))
        db.execute("INSERT INTO audit_log(at, admin_name, action, target, details) VALUES(?,?,?,?,?)",
                   (now, "cli", "admin.create", username, json.dumps({"role": role})))
        click.echo(f"Yönetici oluşturuldu: {username} ({role}). /admin/login adresinden giriş yapabilirsiniz.")

    @app.cli.command("reset-admin-password")
    @click.argument("username")
    def reset_admin_password(username: str) -> None:
        """Unutulan yönetici şifresini sıfırlar ve hesabın kilidini açar (2FA da sıfırlanır)."""
        row = db.one("SELECT * FROM admin_users WHERE username = ?", (username.lower(),))
        if row is None:
            raise click.ClickException("Yönetici bulunamadı.")
        password = os.environ.get("QIBLIO_ADMIN_PASSWORD") or click.prompt(
            "Yeni şifre", hide_input=True, confirmation_prompt="Yeni şifre (tekrar)")
        problems = security.password_problems(password, 12)
        if problems:
            raise click.ClickException(" ".join(problems))
        db.execute("UPDATE admin_users SET password_hash=?, failed_logins=0, locked_until=NULL, totp_enabled=0, "
                   "totp_secret_enc=NULL, is_active=1, updated_at=? WHERE id=?",
                   (security.hash_password(password), db.now(), row["id"]))
        db.execute("DELETE FROM admin_sessions WHERE admin_id = ?", (row["id"],))
        db.execute("INSERT INTO audit_log(at, admin_name, action, target) VALUES(?,?,?,?)",
                   (db.now(), "cli", "admin.password_reset", row["username"]))
        click.echo("Şifre sıfırlandı; iki adımlı doğrulama kapatıldı. Girişten sonra yeniden açın.")

    @app.cli.command("seed")
    def seed_command() -> None:
        """Başlangıç verilerini yükler (diller, ayarlar, Hicri düzeltmeler, eğitim içerikleri 'İncelemede')."""
        summary = seed()
        for key, value in summary.items():
            click.echo(f"{key}: {value}")

    @app.cli.command("backup")
    def backup_command() -> None:
        """Veritabanının anlık yedeğini alır (zamanlanmış görev için)."""
        from .services import create_backup

        click.echo(create_backup(current_app.config["QIBLIO"], "otomatik"))

    @app.cli.command("restore")
    @click.argument("path", type=click.Path(exists=True, dir_okay=False))
    @click.option("--yes", is_flag=True, help="Onay sormadan geri yükle.")
    def restore_command(path: str, yes: bool) -> None:
        """Bir yedek dosyasını geri yükler (önce mevcut verinin güvenlik yedeğini alır)."""
        from .services import restore_backup, validate_backup

        problems = validate_backup(path)
        if problems:
            raise click.ClickException(" ".join(problems))
        if not yes:
            click.confirm("Mevcut veriler bu yedekle değiştirilecek. Devam edilsin mi?", abort=True)
        safety = restore_backup(current_app.config["QIBLIO"], path)
        db.execute("INSERT INTO audit_log(at, admin_name, action, target, details) VALUES(?,?,?,?,?)",
                   (db.now(), "cli", "backup.restore", os.path.basename(path), json.dumps({"safety_backup": safety})))
        click.echo(f"Geri yüklendi. Önceki veri yedeği: {safety}")

    @app.cli.command("cleanup")
    @click.option("--keep-backups", default=30, show_default=True)
    def cleanup_command(keep_backups: int) -> None:
        """Süresi dolan oturumları, eski hız sınırı kayıtlarını ve fazla yedekleri temizler."""
        cfg = current_app.config["QIBLIO"]
        now = db.now()
        db.execute("DELETE FROM admin_sessions WHERE last_seen_at < ? OR created_at < ?",
                   (now - cfg.session_idle_minutes * 60, now - cfg.session_absolute_hours * 3600))
        db.execute("DELETE FROM app_tokens WHERE expires_at < ?", (now,))
        from .security import privacy_sweep

        swept = privacy_sweep(force=True)
        db.execute("DELETE FROM error_log WHERE at < ?", (now - 180 * 86400,))
        from .services import list_backups

        removed = 0
        for item in list_backups(cfg)[keep_backups:]:
            os.remove(os.path.join(cfg.backup_dir, item["name"]))
            removed += 1
        click.echo(f"Temizlik tamam. Silinen eski yedek: {removed}, hız sınırı kaydı: {swept['rate_limits']}, "
                   f"işlem görmüş geri bildirim: {swept['feedback']}")


def seed() -> dict[str, int]:
    """Idempotent: existing rows are never overwritten. Content is imported as 'review' (never auto-published)."""
    from .content import import_items

    summary: dict[str, int] = {}
    with open(os.path.join(SEED_DIR, "base.json"), encoding="utf-8") as fh:
        base = json.load(fh)
    now = db.now()
    n = 0
    for lang in base["languages"]:
        cur = db.execute("INSERT OR IGNORE INTO languages(code, name, native_name, rtl, enabled, sort) VALUES(?,?,?,?,?,?)",
                         (lang["code"], lang["name"], lang["native_name"], int(lang["rtl"]), 1, lang["sort"]))
        n += cur.rowcount
    summary["diller"] = n
    n = 0
    for key, value in base["settings"].items():
        cur = db.execute("INSERT OR IGNORE INTO app_settings(key, value_json, updated_at) VALUES(?,?,?)",
                         (key, json.dumps(value, ensure_ascii=False), now))
        n += cur.rowcount
    summary["ayarlar"] = n
    n = 0
    for c in base["hijri_corrections"]:
        cur = db.execute("INSERT OR IGNORE INTO hijri_corrections(region, hijri_year, hijri_month, gregorian_start, source, "
                         "note, updated_at) VALUES(?,?,?,?,?,?,?)",
                         (c["region"], c["year"], c["month"], c["start"], c["source"], c.get("note"), now))
        n += cur.rowcount
    summary["hicri_duzeltmeler"] = n
    n = 0
    for r in base["prayer_rules"]:
        cur = db.execute("INSERT OR IGNORE INTO prayer_rules(country, city, method, asr, offsets_json, note, enabled, "
                         "updated_at) VALUES(?,?,?,?,?,?,1,?)",
                         (r["country"], r.get("city", ""), r.get("method"), r.get("asr"), json.dumps(r.get("offsets", {})),
                          r.get("note"), now))
        n += cur.rowcount
    summary["namaz_kurallari"] = n
    n = 0
    for a in base["adhans"]:
        if not db.one("SELECT 1 FROM adhans WHERE source_url = ?", (a["source_url"],)):
            db.execute("INSERT INTO adhans(title, reciter, external_url, source_url, license, attribution, duration_sec, "
                       "size, status, created_at, updated_at) VALUES(?,?,?,?,?,?,?,?,'review',?,?)",
                       (a["title"], a["reciter"], a["external_url"], a["source_url"], a["license"], a["attribution"],
                        a.get("duration_sec"), a.get("size"), now, now))
            n += 1
    summary["ezanlar"] = n
    created = 0
    problems: list[str] = []
    for path in sorted(glob.glob(os.path.join(SEED_DIR, "content_*.json"))):
        with open(path, encoding="utf-8") as fh:
            items = json.load(fh)
        with db.transaction():
            c, errs = import_items(items, None, status="review")
        created += c
        problems += [e for e in errs if "zaten var" not in e]
    summary["icerik_incelemede"] = created
    if problems:
        print("Uyarılar:\n  " + "\n  ".join(problems), file=sys.stderr)
    summary["icerik_hatali"] = len(problems)
    return summary
