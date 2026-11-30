"""Builds app/src/main/assets/learning/lessons_tr.json (pack v2) from the content modules in this folder
and refuses to write anything inconsistent (§8–§12):

* every Quran reference exists (surah 1–114, ayah within the surah; same table as the server),
* lesson ids, categories and topic keys match the app's CurriculumOutline,
* prophet and caliph pages only use the official headings (+ "Öğrenme notları"),
* no lesson keeps an old category (guides / concepts / ahlak) and no text appears twice,
* every lesson has a body and at least one source.

Usage (from the project root):  python3 tools/content/build_lessons.py [--check]
  --check  validate and compare with the committed JSON without writing (used by the test suite / CI)
"""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(ROOT, "server"))

from qiblio_server.content_types import AYAH_COUNTS  # noqa: E402
import lessons_caliphs  # noqa: E402
import lessons_ilmihal  # noqa: E402
import lessons_prophets  # noqa: E402
import lessons_siyer  # noqa: E402

OUT = os.path.join(ROOT, "app", "src", "main", "assets", "learning", "lessons_tr.json")
OUTLINE = os.path.join(ROOT, "app", "src", "main", "java", "com", "qiblio", "app", "domain", "learning", "CurriculumOutline.kt")
LEGACY = {"guides", "concepts", "ahlak", "ilmihal", "siyer", "history"}
CATEGORIES = {"prophets", "siyer_mekke", "siyer_medine", "ilmihal_common", "ilmihal_hanafi", "ilmihal_shafii", "ilmihal_maliki",
              "ilmihal_hanbali", "ilmihal_compare", "caliphs"}
EXTRA_HEADING = "Öğrenme notları"


def outline_list(name):
    text = open(OUTLINE, encoding="utf-8").read()
    block = re.search(rf"val {name}: List<[^>]+> = listOf\((.*?)\n    \)", text, re.S).group(1)
    return block


def strings_in(block):
    return re.findall(r'"([^"]+)"', block)


def keys_in(block):
    return re.findall(r'OutlineItem\("([a-z_]+)"', block)


def build():
    """Returns (pack, errors, counts)."""
    old = lessons_ilmihal.OLD
    lessons = []

    def intro(old_id, new_id, category, title):
        o = dict(old[old_id])
        o.update({"id": new_id, "category": category, "order": 0, "title": title})
        lessons.append(o)

    intro("pro_kuran", "pro_00_giris", "prophets", "Kur'an'da Adı Geçen Peygamberler")
    intro("siy_mekke", "siy_mekke_00", "siyer_mekke", "Mekke Dönemi: Genel Bakış")
    intro("siy_medine", "siy_medine_00", "siyer_medine", "Medine Dönemi: Genel Bakış")
    intro("his_halifeler", "hal_00_giris", "caliphs", "Dört Halife Dönemi: Genel Bakış")
    lessons += lessons_prophets.P + lessons_siyer.S + lessons_ilmihal.L + lessons_caliphs.C

    errors = []
    ids = [l["id"] for l in lessons]
    dup = {i for i in ids if ids.count(i) > 1}
    if dup:
        errors.append(f"duplicate ids: {sorted(dup)}")
    prophet_headings = set(strings_in(outline_list("prophetHeadings"))) | {EXTRA_HEADING}
    caliph_headings = set(strings_in(outline_list("caliphHeadings"))) | {EXTRA_HEADING}
    mekke, medine = keys_in(outline_list("siyerMekke")), keys_in(outline_list("siyerMedine"))
    topics = set(keys_in(outline_list("ilmihalTopics")))
    paragraphs = {}
    for l in lessons:
        lid, cat = l["id"], l["category"]
        if cat in LEGACY or cat not in CATEGORIES:
            errors.append(f"{lid}: category {cat!r} is not allowed")
        if not l["body"].strip() or not l["sources"]:
            errors.append(f"{lid}: body and at least one source are required")
        for ref in l["quran_refs"]:
            s, a = (int(x) for x in ref.split(":"))
            if not (1 <= s <= 114 and 1 <= a <= AYAH_COUNTS[s - 1]):
                errors.append(f"{lid}: invalid Quran reference {ref}")
        # references written in the text, e.g. "Bakara 2:30–39"
        for s, a, b in re.findall(r"\b(\d{1,3}):(\d{1,3})(?:[–-](\d{1,3}))?", l["body"] + " " + l["madhhab"]):
            s, a, b = int(s), int(a), int(b or a)
            if not (1 <= s <= 114 and 1 <= a <= b <= AYAH_COUNTS[s - 1]):
                errors.append(f"{lid}: invalid reference in text {s}:{a}-{b}")
        headings = [h.strip() for h in re.findall(r"^## (.+)$", l["body"], re.M)]
        if cat == "prophets" and l["order"] > 0:
            bad = [h for h in headings if h not in prophet_headings]
            if bad:
                errors.append(f"{lid}: headings not in the outline: {bad}")
        if cat == "caliphs" and l["order"] > 0:
            bad = [h for h in headings if h not in caliph_headings]
            if bad:
                errors.append(f"{lid}: headings not in the outline: {bad}")
        if cat in ("siyer_mekke", "siyer_medine") and l["order"] > 0:
            keys = mekke if cat == "siyer_mekke" else medine
            key = lid.split("_", 2)[2]
            if key not in keys or keys.index(key) + 1 != l["order"]:
                errors.append(f"{lid}: not in the siyer outline at position {l['order']}")
        if cat.startswith("ilmihal_") and cat not in ("ilmihal_common", "ilmihal_compare"):
            if lid.split("_", 2)[2] not in topics:
                errors.append(f"{lid}: unknown ilmihal topic")
        for p in re.split(r"\n\s*\n", l["body"]):
            p = p.strip()
            if len(p) > 120 and not p.startswith("## Karşılaştırma"):
                if p in paragraphs and paragraphs[p] != lid:
                    errors.append(f"{lid}: paragraph repeated from {paragraphs[p]}: {p[:60]}…")
                paragraphs.setdefault(p, lid)
    counts = {}
    for l in lessons:
        counts[l["category"]] = counts.get(l["category"], 0) + 1
    if counts.get("prophets") != 26:
        errors.append(f"prophets: expected intro + 25 lessons, found {counts.get('prophets')}")
    lessons.sort(key=lambda l: (l["category"], l["order"], l["id"]))
    return {"version": 2, "lang": "tr", "lessons": lessons}, errors, counts


def main():
    pack, errors, counts = build()
    lessons = pack["lessons"]
    if errors:
        print("ERRORS (nothing was written):")
        for e in errors:
            print(" -", e)
        sys.exit(1)
    if "--check" in sys.argv:
        current = json.load(open(OUT, encoding="utf-8"))
        if current != pack:
            print("lessons_tr.json is out of date: run python3 tools/content/build_lessons.py")
            sys.exit(1)
        print(f"OK: {len(lessons)} lessons valid and up to date")
        return
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(pack, f, ensure_ascii=False, indent=1)
        f.write("\n")
    words = sum(len(l["body"].split()) for l in lessons)
    print(f"wrote {os.path.relpath(OUT, ROOT)}: {len(lessons)} lessons, ~{words} words")
    for k in sorted(counts):
        print(f"  {k}: {counts[k]}")


if __name__ == "__main__":
    main()
