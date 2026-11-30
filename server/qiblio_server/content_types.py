"""Content type definitions for the CMS: fields, validation rules and labels.

Religious accuracy rules enforced here (spec §8, §18):
* Quran text itself is never edited in the panel (the app uses the verified Tanzil text).
* Every religious item needs at least one source.
* Nüzul / hadith context must be marked "known", "unknown" or "disputed"; "unknown" is shown as such in the app.
* Hadith grades are mandatory; weak and fabricated narrations are labelled, never shown as sahih.
* Tafsir is a separate type from translation (meal) and carries its own licence statement.
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field
from typing import Any, Optional

AYAH_COUNTS = [
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135, 112, 78, 118, 64,
    77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60,
    49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46,
    42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
    5, 4, 5, 6,
]

# §12 (2.2): "Ahlak", "Kavramlar" and "Rehberler (namaz/abdest)" are no longer separate sections in the app; the keys stay
# valid so older articles keep working, and the app shows them under İlmihal. Use "ilmihal" for new articles.
ARTICLE_CATEGORIES = [
    ("prophets", "Peygamberler"), ("siyer", "Siyer"), ("ilmihal", "İlmihal"), ("history", "İslam tarihi"),
    ("sahabe", "Sahabe"), ("faq", "Sık sorulan sorular"), ("kids", "Çocuklar için"),
    ("ahlak", "Ahlak (eski bölüm — uygulamada İlmihal altında)"), ("concepts", "Kavramlar (eski bölüm — İlmihal altında)"),
    ("guides", "Rehberler (eski bölüm — İlmihal altında)"),
]
LEGACY_ARTICLE_CATEGORIES = {"ahlak": "ilmihal", "concepts": "ilmihal", "guides": "ilmihal"}
DUA_CATEGORIES = [
    ("morning", "Sabah"), ("evening", "Akşam"), ("meals", "Yemek"), ("travel", "Yolculuk"), ("sleep", "Uyku"),
    ("illness", "Hastalık / şifa"), ("protection", "Korunma"), ("after_prayer", "Namaz sonrası"),
    ("peace_patience", "Huzur ve sabır"), ("parents", "Anne ve baba için"), ("family", "Aile"),
    ("abundance", "Bereket ve rızık"), ("prophets", "Peygamber duaları"), ("daily_life", "Günlük hayat"),
]
HADITH_COLLECTIONS = [
    ("bukhari", "Sahîh-i Buhârî"), ("muslim", "Sahîh-i Müslim"), ("abudawud", "Sünen-i Ebû Dâvûd"),
    ("tirmidhi", "Sünen-i Tirmizî"), ("nasai", "Sünen-i Nesâî"), ("ibnmajah", "Sünen-i İbn Mâce"),
    ("malik", "Muvatta"), ("ahmad", "Müsned (Ahmed b. Hanbel)"), ("other", "Diğer (kaynakta belirtin)"),
]
HADITH_GRADES = [
    ("sahih", "Sahih"), ("hasan", "Hasen"), ("daif", "Zayıf"), ("mawdu", "Mevzu (uydurma) — uyarı amaçlı"),
    ("disputed", "Tartışmalı"), ("not_graded", "Derecelendirilmemiş"),
]
KNOWN_STATUS = [("unknown", "Bilinmiyor / kayıt yok"), ("known", "Biliniyor (kaynakla)"), ("disputed", "Tartışmalı")]
DUA_AUTHENTICITY = [("quran", "Kur'an ayeti"), ("sahih", "Sahih hadis"), ("hasan", "Hasen hadis"),
                    ("daif", "Zayıf rivayet"), ("other", "Diğer")]
DAY_RULES = [("fixed", "Hicri tarihin kendisi"), ("eve", "Önceki gece (kandil)"),
             ("first_friday_eve", "Ayın ilk cuma gecesi (Regaip)")]
QUIZ_DIFFICULTY = [("easy", "Kolay"), ("medium", "Orta"), ("hard", "Zor")]
# The eight quiz sections of the app's Education Center (older questions used ARTICLE_CATEGORIES; the app maps them).
QUIZ_CATEGORIES = [
    ("quran", "Kur'an"), ("prophets", "Peygamberler tarihi"), ("history", "İslam tarihi"), ("worship", "İbadetler"),
    ("hadith", "Hadis"), ("siyer", "Siyer"), ("basics", "Temel bilgiler"), ("ahlak", "Ahlak"),
]
QUOTE_KINDS = [("quran", "Kur'an ayeti"), ("hadith", "Hadis (sahih/hasen)"), ("scholar", "Âlim sözü (kaynaklı)")]
QUOTE_THEMES = [("mountains", "Dağlar ve gökyüzü"), ("birds", "Kuşlar"), ("meadow", "Doğa"), ("night_sky", "Gece göğü"),
                ("sea", "Deniz"), ("horses", "Atlar (yalnızca fotoğrafla)")]
# Licences that allow commercial use inside the app. A watermark never replaces a licence.
IMAGE_LICENSES = [("CC0 1.0", "CC0 1.0"), ("Public domain", "Kamu malı"), ("CC BY 4.0", "CC BY 4.0 (atıf gösterilir)"),
                  ("CC BY-SA 4.0", "CC BY-SA 4.0 (atıf + aynı lisans)"), ("Pexels License", "Pexels Lisansı"),
                  ("Unsplash License", "Unsplash Lisansı"), ("Pixabay Content License", "Pixabay İçerik Lisansı"),
                  ("Own photo", "Kendi çekimimiz"), ("Written permission", "Yazılı izin")]
# Quote photos are burned into JPGs that users share, so ShareAlike licences (which would bind every shared
# image to the same licence) are not accepted for them.
SHARE_ALIKE_LICENSES = {"CC BY-SA 4.0"}
PHOTO_SOURCES = [("unsplash", "Unsplash"), ("pexels", "Pexels"), ("pixabay", "Pixabay"), ("own", "Kendi çekimimiz"),
                 ("other", "Diğer (yazılı izin / CC)")]
# Which licence each source publishes under (its own licence page is the proof to record).
SOURCE_LICENSES = {
    "unsplash": {"Unsplash License"},
    "pexels": {"Pexels License"},
    "pixabay": {"Pixabay Content License", "CC0 1.0"},
    "own": {"Own photo"},
    "other": {"CC0 1.0", "Public domain", "CC BY 4.0", "Written permission"},
}
PHOTO_MIN_SHORT, PHOTO_MIN_LONG, PHOTO_4K_LONG = 1080, 1920, 3840


@dataclass
class Field:
    name: str
    label: str
    kind: str = "text"  # text, textarea, arabic, int, select, lines, steps, bool
    required: bool = False
    options: list[tuple[str, str]] = field(default_factory=list)
    min: Optional[int] = None
    max: Optional[int] = None
    max_length: int = 20000
    help: str = ""


@dataclass
class ContentType:
    key: str
    label: str
    plural: str
    fields: list[Field]
    religious: bool = True
    category_field: Optional[str] = None
    help: str = ""

    def field(self, name: str) -> Optional[Field]:
        return next((f for f in self.fields if f.name == name), None)


def _surah_ayah_fields(prefix: str = "") -> list[Field]:
    return [
        Field("surah", "Sure no", "int", True, min=1, max=114),
        Field("ayah", "Ayet no", "int", True, min=1, max=286),
    ]


CONTENT_TYPES: dict[str, ContentType] = {
    "ayah_note": ContentType(
        "ayah_note", "Ayet açıklaması", "Ayet açıklamaları",
        _surah_ayah_fields() + [
            Field("explanation", "Açıklama / anlam", "textarea", True,
                  help="Meal değildir. Ayetin anlamını açıklayan, kaynağı belirtilen metin."),
            Field("tafsir_summary", "Tefsir özeti", "textarea", help="Hangi tefsirden özetlendiğini kaynaklarda belirtin."),
            Field("nuzul_status", "Nüzul sebebi", "select", True, KNOWN_STATUS,
                  help="Bilinmiyorsa 'Bilinmiyor' seçin; uygulama bunu açıkça yazar. Asla tahmin yazmayın."),
            Field("nuzul", "Nüzul bilgisi", "textarea", help="Yalnızca güvenilir rivayet varsa, kaynağıyla."),
            Field("context", "Bağlam / ilgili ayetler", "textarea"),
        ],
        help="Kur'an metni burada düzenlenmez; uygulama doğrulanmış Tanzil metnini kullanır.",
    ),
    "tafsir": ContentType(
        "tafsir", "Tefsir pasajı", "Tefsir pasajları",
        [
            Field("surah", "Sure no", "int", True, min=1, max=114),
            Field("ayah_from", "İlk ayet", "int", True, min=1, max=286),
            Field("ayah_to", "Son ayet", "int", True, min=1, max=286),
            Field("work", "Tefsir eseri", "text", True, max_length=200),
            Field("author", "Müellif", "text", True, max_length=200),
            Field("text", "Tefsir metni", "textarea", True),
            Field("is_translation", "Bu metin bir çeviridir", "bool"),
            Field("translator", "Çevirmen", "text", max_length=200),
            Field("license", "Telif / izin durumu", "text", True, max_length=300,
                  help="Örn. 'Kamu malı (müellif 1505'te vefat etti)' veya 'Yayınevi izni: ...'. İzinsiz telifli metin girmeyin."),
        ],
    ),
    "hadith": ContentType(
        "hadith", "Hadis", "Hadisler",
        [
            Field("collection", "Kaynak eser", "select", True, HADITH_COLLECTIONS),
            Field("number", "Hadis no / bölüm", "text", True, max_length=100,
                  help="Kullanılan numaralandırma sistemini kaynakta belirtin."),
            Field("arabic", "Arapça metin", "arabic", True),
            Field("translation", "Türkçe / dil çevirisi", "textarea", True),
            Field("explanation", "Açıklama", "textarea"),
            Field("context_status", "Söyleniş sebebi (vürûd)", "select", True, KNOWN_STATUS),
            Field("context", "Söyleniş sebebi / bağlam", "textarea"),
            Field("grade", "Sıhhat derecesi", "select", True, HADITH_GRADES),
            Field("grade_source", "Dereceyi veren alim / eser", "text", max_length=300),
            Field("scholars", "Alimlerin görüşleri", "textarea"),
        ],
    ),
    "dua": ContentType(
        "dua", "Dua", "Dualar",
        [
            Field("category", "Kategori", "select", True, DUA_CATEGORIES),
            Field("arabic", "Arapça metin", "arabic", True),
            Field("transliteration", "Okunuş", "textarea"),
            Field("translation", "Anlamı", "textarea", True),
            Field("explanation", "Açıklama", "textarea"),
            Field("context", "Ne zaman / bağlam", "textarea"),
            Field("reference", "Referans (ör. Buhârî, Deavât 5743)", "text", True, max_length=300),
            Field("authenticity", "Kaynak türü", "select", True, DUA_AUTHENTICITY),
        ],
        category_field="category",
    ),
    "special_day": ContentType(
        "special_day", "Dini gün / gece", "Dini günler ve geceler",
        [
            Field("key", "Anahtar (ör. kadir, regaip)", "text", True, max_length=40),
            Field("hijri_month", "Hicri ay", "int", True, min=1, max=12),
            Field("hijri_day", "Hicri gün", "int", True, min=1, max=30),
            Field("rule", "Tarih kuralı", "select", True, DAY_RULES),
            Field("description", "Açıklama", "textarea", True),
            Field("worship", "Tavsiye edilen ibadetler", "textarea"),
            Field("note", "Not", "textarea", help="Tarihlerin yerel gözleme göre değişebileceğini belirtin."),
        ],
    ),
    "article": ContentType(
        "article", "Eğitim içeriği", "Eğitim içerikleri",
        [
            Field("category", "Bölüm", "select", True, ARTICLE_CATEGORIES),
            Field("order", "Sıra", "int", min=0, max=10000),
            Field("summary", "Kısa özet", "textarea", max_length=1000),
            Field("body", "Metin", "textarea", True,
                  help="Paragrafları boş satırla ayırın. '## ' ile başlık, '- ' ile madde yazabilirsiniz."),
            Field("madhhab_note", "Mezhep farklılıkları", "textarea",
                  help="Görüşleri mezhep adıyla ayrı ayrı yazın; birbirine karıştırmayın."),
            Field("steps", "Adımlar (rehberler için)", "steps",
                  help="Her satıra bir adım: Başlık :: Açıklama"),
            Field("quran_refs", "İlgili ayetler", "lines", help="Her satıra bir ayet, ör. 2:255"),
        ],
        category_field="category",
    ),
    "quiz": ContentType(
        "quiz", "Bilgi yarışması sorusu", "Bilgi yarışması",
        [
            Field("category", "Bölüm", "select", True, QUIZ_CATEGORIES),
            Field("question", "Soru", "textarea", True, max_length=1000,
                  help="Tek bir doğru cevabı olan, yoruma açık olmayan soru yazın. Mezhebe bağlı konularda mezhebi belirtin."),
            Field("options", "Seçenekler", "lines", True, help="Her satıra bir seçenek; tam olarak 4 seçenek."),
            Field("correct", "Doğru seçenek no", "int", True, min=1, max=4),
            Field("explanation", "Açıklama", "textarea", True),
            Field("source", "Kaynak", "text", True, max_length=300,
                  help="Cevabın doğrulanabileceği kaynak, ör. 'Buhârî, no. 8' veya 'Bakara 2:255'."),
            Field("difficulty", "Zorluk", "select", True, QUIZ_DIFFICULTY),
        ],
        category_field="category",
        help="Uygulama yalnızca 4 seçenekli ve kaynaklı soruları testlere alır.",
    ),
    "quote": ContentType(
        "quote", "Dini özlü söz", "Dini özlü sözler",
        [
            Field("kind", "Türü", "select", True, QUOTE_KINDS),
            Field("text", "Söz / anlam", "textarea", True, max_length=600,
                  help="Kısa tutun. Ayet ise kullanılan mealin adını 'Kaynak eser' alanına yazın."),
            Field("arabic", "Arapça metin", "arabic"),
            Field("reference", "Referans", "text", True, max_length=200, help="Ör. 'Ra'd 13:28' veya 'Buhârî, no. 6114'."),
            Field("source_work", "Kaynak eser / meal", "text", max_length=200),
            Field("theme", "Arka plan teması", "select", True, QUOTE_THEMES),
            Field("image_url", "Fotoğraf (https)", "text", max_length=500,
                  help="İsteğe bağlı. Yalnızca ticari uygulama içi kullanımı serbest lisanslı görsel."),
            Field("image_license", "Fotoğraf lisansı", "select", options=IMAGE_LICENSES),
            Field("image_author", "Fotoğrafçı / hak sahibi", "text", max_length=200),
            Field("image_source_url", "Fotoğrafın lisans sayfası", "text", max_length=500),
        ],
        help="Filigran lisansın yerine geçmez: fotoğraf eklerseniz lisansı, hak sahibini ve lisans sayfasını girin.",
    ),
    "quote_photo": ContentType(
        "quote_photo", "Söz kartı fotoğrafı", "Söz kartı fotoğrafları",
        [
            Field("theme", "Tema", "select", True, QUOTE_THEMES,
                  help="Uygulama ayet kartlarında aynı temalı fotoğrafı seçer; yoksa başka bir fotoğrafı veya çizimi kullanır."),
            Field("image_url", "Fotoğraf (https)", "text", True, max_length=500,
                  help="Doğrudan JPG bağlantısı (tercihen kendi sunucunuz). En fazla 12 MB; tercihen 4K (uzun kenar 3840 px+)."),
            Field("image_source", "Kaynak", "select", True, PHOTO_SOURCES),
            Field("image_license", "Lisans", "select", True, IMAGE_LICENSES),
            Field("image_author", "Fotoğrafçı / hak sahibi", "text", True, max_length=200),
            Field("image_source_url", "Fotoğrafın kaynak sayfası", "text", True, max_length=500,
                  help="Fotoğrafın indirildiği sayfa; lisans kanıtı olarak saklanır."),
            Field("image_width", "Genişlik (px)", "int", True, min=1, max=20000),
            Field("image_height", "Yükseklik (px)", "int", True, min=1, max=20000),
            Field("note", "Not", "textarea", max_length=500),
        ],
        religious=False,
        help=("Yalnızca ticari kullanımı ve dağıtımı serbest lisanslı fotoğraflar (Unsplash, Pexels, Pixabay, kendi "
              "çekiminiz veya yazılı izin). Tanınabilir kişi, marka/logo, yazı veya dini açıdan uygunsuz öğe içermemeli. "
              "Fotoğraf, kullanıcının paylaştığı JPG'ye işlenir ve hak sahibi görselde yazılır."),
    ),
}

_URL = re.compile(r"^https?://[^\s<>\"]+$", re.I)
_REF = re.compile(r"^(\d{1,3}):(\d{1,3})$")
_KEY = re.compile(r"^[a-z0-9_\-]{2,40}$")


def parse_sources(text: str) -> tuple[list[dict], list[str]]:
    sources, errors = [], []
    for raw in (text or "").splitlines():
        line = raw.strip()
        if not line:
            continue
        parts = [p.strip() for p in line.split("|")]
        title = parts[0]
        url = parts[1] if len(parts) > 1 else ""
        note = parts[2] if len(parts) > 2 else ""
        if not title:
            errors.append(f"Kaynak satırında başlık yok: {line[:60]}")
            continue
        if url and not _URL.match(url):
            errors.append(f"Geçersiz kaynak bağlantısı: {url[:80]}")
            continue
        sources.append({"title": title[:300], "url": url[:500], "note": note[:500]})
    return sources, errors


def sources_to_text(sources: list[dict]) -> str:
    lines = []
    for s in sources or []:
        parts = [s.get("title", ""), s.get("url", ""), s.get("note", "")]
        while parts and not parts[-1]:
            parts.pop()
        lines.append(" | ".join(parts))
    return "\n".join(lines)


def field_to_text(f: Field, value: Any) -> str:
    if value is None:
        return ""
    if f.kind == "lines":
        return "\n".join(value)
    if f.kind == "steps":
        return "\n".join(f"{s.get('title', '')} :: {s.get('text', '')}" for s in value)
    if f.kind == "bool":
        return "1" if value else ""
    return str(value)


def validate(ctype: ContentType, form: dict[str, str]) -> tuple[dict, list[str]]:
    """Converts submitted form strings into typed data. Returns (data, errors)."""
    data: dict[str, Any] = {}
    errors: list[str] = []
    for f in ctype.fields:
        raw = (form.get(f.name) or "").strip()
        if f.kind == "bool":
            data[f.name] = raw in {"1", "on", "true", "yes"}
            continue
        if not raw:
            if f.required:
                errors.append(f"'{f.label}' zorunludur.")
            data[f.name] = [] if f.kind in {"lines", "steps"} else None
            continue
        if len(raw) > f.max_length:
            errors.append(f"'{f.label}' en fazla {f.max_length} karakter olabilir.")
            continue
        if f.kind == "int":
            try:
                value = int(raw)
            except ValueError:
                errors.append(f"'{f.label}' bir sayı olmalı.")
                continue
            if (f.min is not None and value < f.min) or (f.max is not None and value > f.max):
                errors.append(f"'{f.label}' {f.min}-{f.max} aralığında olmalı.")
                continue
            data[f.name] = value
        elif f.kind == "select":
            if raw not in {k for k, _ in f.options}:
                errors.append(f"'{f.label}' için geçersiz seçim.")
                continue
            data[f.name] = raw
        elif f.kind == "lines":
            data[f.name] = [line.strip() for line in raw.splitlines() if line.strip()]
        elif f.kind == "steps":
            steps = []
            for line in raw.splitlines():
                if not line.strip():
                    continue
                title, sep, text = line.partition("::")
                if not sep:
                    errors.append(f"Adım satırı 'Başlık :: Açıklama' biçiminde olmalı: {line[:60]}")
                    continue
                steps.append({"title": title.strip(), "text": text.strip()})
            data[f.name] = steps
        else:
            data[f.name] = raw.replace("\r\n", "\n")
    errors.extend(_type_rules(ctype.key, data))
    return data, errors


def _check_ayah(surah: Any, ayah: Any, label: str) -> list[str]:
    if isinstance(surah, int) and isinstance(ayah, int) and 1 <= surah <= 114:
        if ayah > AYAH_COUNTS[surah - 1]:
            return [f"{label}: {surah}. surede {AYAH_COUNTS[surah - 1]} ayet var."]
    return []


def _type_rules(key: str, d: dict) -> list[str]:
    errors: list[str] = []
    if key == "ayah_note":
        errors += _check_ayah(d.get("surah"), d.get("ayah"), "Ayet no")
        if d.get("nuzul_status") in {"known", "disputed"} and not d.get("nuzul"):
            errors.append("Nüzul sebebi 'biliniyor' veya 'tartışmalı' ise nüzul bilgisini yazın.")
        if d.get("nuzul_status") == "unknown" and d.get("nuzul"):
            errors.append("Nüzul 'bilinmiyor' seçiliyken nüzul metni girilemez.")
    elif key == "tafsir":
        errors += _check_ayah(d.get("surah"), d.get("ayah_to"), "Son ayet")
        if isinstance(d.get("ayah_from"), int) and isinstance(d.get("ayah_to"), int) and d["ayah_from"] > d["ayah_to"]:
            errors.append("İlk ayet son ayetten büyük olamaz.")
        if d.get("is_translation") and not d.get("translator"):
            errors.append("Çeviri metinlerde çevirmen adı zorunludur.")
    elif key == "hadith":
        if d.get("grade") not in {None, "not_graded"} and not d.get("grade_source"):
            errors.append("Sıhhat derecesini veren alim veya eseri yazın.")
        if d.get("context_status") in {"known", "disputed"} and not d.get("context"):
            errors.append("Söyleniş sebebi biliniyorsa bağlam metnini yazın.")
        if d.get("context_status") == "unknown" and d.get("context"):
            errors.append("Söyleniş sebebi 'bilinmiyor' iken bağlam metni girilemez.")
    elif key == "special_day":
        if d.get("key") and not _KEY.match(d["key"]):
            errors.append("Anahtar yalnızca küçük harf, rakam, '-' ve '_' içerebilir.")
    elif key == "article":
        for ref in d.get("quran_refs") or []:
            m = _REF.match(ref)
            if not m:
                errors.append(f"Ayet referansı 'sure:ayet' biçiminde olmalı: {ref}")
            else:
                s, a = int(m.group(1)), int(m.group(2))
                if not 1 <= s <= 114 or a < 1 or a > AYAH_COUNTS[s - 1]:
                    errors.append(f"Geçersiz ayet referansı: {ref}")
    elif key == "quiz":
        options = d.get("options") or []
        if options and len(options) != 4:
            errors.append("Soru tam olarak 4 seçenek içermeli.")
        if options and len({o.strip().lower() for o in options}) != len(options):
            errors.append("Seçenekler birbirinden farklı olmalı.")
        if isinstance(d.get("correct"), int) and options and d["correct"] > len(options):
            errors.append("Doğru seçenek numarası seçenek sayısından büyük olamaz.")
    elif key == "quote":
        image = (d.get("image_url") or "").strip()
        if image:
            if not _URL.match(image) or not image.lower().startswith("https://"):
                errors.append("Fotoğraf bağlantısı https ile başlamalı.")
            if not d.get("image_license"):
                errors.append("Fotoğraf eklendiyse lisans seçilmeli.")
            if not d.get("image_author"):
                errors.append("Fotoğraf eklendiyse hak sahibi yazılmalı.")
            if not _URL.match((d.get("image_source_url") or "").strip()):
                errors.append("Fotoğraf eklendiyse lisansın görüldüğü sayfa bağlantısı zorunludur.")
            if d.get("image_license") in SHARE_ALIKE_LICENSES:
                errors.append("CC BY-SA fotoğraflar paylaşılan söz görsellerinde kullanılamaz (aynı lisansla paylaşım şartı).")
        if d.get("theme") == "horses" and not image:
            errors.append("'Atlar' teması yalnızca lisanslı bir fotoğrafla kullanılabilir.")
    elif key == "quote_photo":
        errors += photo_errors(d)
    return errors


def photo_errors(d: dict) -> list[str]:
    """Checks a quote photo: https link, a licence that matches its source, proof page and resolution."""
    errors: list[str] = []
    image = (d.get("image_url") or "").strip()
    if image and (not _URL.match(image) or not image.lower().startswith("https://")):
        errors.append("Fotoğraf bağlantısı https ile başlamalı.")
    source, license_ = d.get("image_source"), d.get("image_license")
    if license_ in SHARE_ALIKE_LICENSES:
        errors.append("CC BY-SA fotoğraflar paylaşılan söz görsellerinde kullanılamaz (aynı lisansla paylaşım şartı).")
    elif source in SOURCE_LICENSES and license_ and license_ not in SOURCE_LICENSES[source]:
        allowed = ", ".join(sorted(SOURCE_LICENSES[source]))
        errors.append(f"Bu kaynak için lisans şunlardan biri olmalı: {allowed}.")
    page = (d.get("image_source_url") or "").strip()
    if page and not _URL.match(page):
        errors.append("Kaynak sayfası geçerli bir bağlantı olmalı.")
    w, h = d.get("image_width"), d.get("image_height")
    if isinstance(w, int) and isinstance(h, int):
        if min(w, h) < PHOTO_MIN_SHORT or max(w, h) < PHOTO_MIN_LONG:
            errors.append(f"Çözünürlük düşük: en az {PHOTO_MIN_LONG}×{PHOTO_MIN_SHORT} px gerekir "
                          f"(tercihen uzun kenar {PHOTO_4K_LONG} px).")
    return errors


def photo_is_4k(d: dict) -> bool:
    w, h = d.get("image_width"), d.get("image_height")
    return isinstance(w, int) and isinstance(h, int) and max(w, h) >= PHOTO_4K_LONG


def auto_group_key(key: str, data: dict, title: str) -> Optional[str]:
    if key == "ayah_note" and data.get("surah") and data.get("ayah"):
        return f"ayah-{data['surah']}-{data['ayah']}"
    if key == "special_day" and data.get("key"):
        return f"day-{data['key']}"
    return None


def slugify(text: str) -> str:
    table = str.maketrans("çğıöşüâîûÇĞİÖŞÜÂÎÛ", "cgiosuaiuCGIOSUAIU")
    slug = re.sub(r"[^a-z0-9]+", "-", text.translate(table).lower()).strip("-")
    return slug[:60] or "icerik"
