"""Generates app/src/main/res/values*/strings.xml from the per-language dictionaries in this folder.

Usage (from the project root):   python3 tools/i18n/gen.py

Each language lives in one central file (en.py, tr.py, ...) plus the layers v2/<code>.py and
v3/<code>.py and v4/<code>.py (added in later development rounds), which together define:
    S            – dict of string key -> text
    HIJRI_MONTHS – the 12 Hijri month names

The script refuses to write anything inconsistent. It checks that:
  * every R.string / @string key used in the source code exists in English,
  * every language has exactly the same keys as English (no silent fallback to another language),
  * format placeholders (%1$s, %2$d ...) are identical in every translation,
  * no value is empty and there are exactly 12 Hijri month names,
and it applies Android escaping (apostrophes, quotes, &, <, leading @ or ?).

To add a language: copy en.py to <code>.py, translate every value, add the code and its resource
folder(s) to LANGS below, add the language to AppLanguage.kt and res/xml/locales_config.xml, then
run this script until it prints OK.
"""
import importlib.util
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SRC = os.path.join(ROOT, "app", "src", "main")

# language code -> resource folder(s). Indonesian is written to both the legacy "in" folder
# (Android 13 and lower) and the modern "id" folder (newer Android versions).
LANGS = {
    "en": ["values"],
    "tr": ["values-tr"],
    "ar": ["values-ar"],
    "de": ["values-de"],
    "fr": ["values-fr"],
    "es": ["values-es"],
    "ru": ["values-ru"],
    "ur": ["values-ur"],
    "id": ["values-in", "values-id"],
    "ms": ["values-ms"],
    "fa": ["values-fa"],
    "bn": ["values-bn"],
}
NON_TRANSLATABLE = {"app_name"}
PLACEHOLDER = re.compile(r"%(\d+\$)?[sd]")
LITERAL_PERCENT = re.compile(r"%(?!(\d+\$)?[sd])")


def load(code):
    path = os.path.join(HERE, f"{code}.py")
    spec = importlib.util.spec_from_file_location(f"lang_{code}", path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    strings = dict(mod.S)
    # v2 (platform) and v3 (2026 development round) strings live in tools/i18n/v2|v3/<code>.py and are
    # merged here; a key defined in two layers is an error.
    for layer in ("v2", "v3", "v4"):
        extra_path = os.path.join(HERE, layer, f"{code}.py")
        if not os.path.exists(extra_path):
            continue
        spec2 = importlib.util.spec_from_file_location(f"lang_{layer}_{code}", extra_path)
        mod2 = importlib.util.module_from_spec(spec2)
        spec2.loader.exec_module(mod2)
        dup = set(strings) & set(mod2.S)
        if dup:
            raise SystemExit(f"[{code}] keys defined twice ({layer} and an earlier layer): {sorted(dup)}")
        strings.update(mod2.S)
    return strings, mod.HIJRI_MONTHS


def escape(text):
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    text = text.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    text = text.replace("\n", "\\n")
    if text.startswith("@") or text.startswith("?"):
        text = "\\" + text
    return text


def placeholders(text):
    return sorted(m.group(0) for m in PLACEHOLDER.finditer(text))


def keys_used_in_code():
    used = set()
    pattern = re.compile(r"(?:R\.string\.|@string/)([A-Za-z0-9_]+)")
    for folder, _, files in os.walk(SRC):
        if os.path.join("src", "main", "res") in folder:
            continue  # generated files themselves
        for name in files:
            if name.endswith((".kt", ".xml")):
                with open(os.path.join(folder, name), encoding="utf-8") as f:
                    used.update(pattern.findall(f.read()))
    # AndroidManifest.xml lives directly in src/main
    return used


def main():
    available = [c for c in LANGS if os.path.exists(os.path.join(HERE, f"{c}.py"))]
    base, _ = load("en")
    errors = []

    used = keys_used_in_code()
    missing = sorted(used - set(base))
    if missing:
        errors.append(f"[en] keys used in code but missing: {missing}")
    unused = sorted(set(base) - used)
    if unused:
        print(f"note: {len(unused)} keys defined but not referenced in code: {unused}")

    outputs = {}
    for code in available:
        strings, months = load(code)
        if code != "en":
            missing = sorted(set(base) - set(strings) - NON_TRANSLATABLE)
            extra = sorted(set(strings) - set(base))
            if missing:
                errors.append(f"[{code}] missing keys: {missing}")
            if extra:
                errors.append(f"[{code}] unknown keys: {extra}")
        for key, value in strings.items():
            if key in base and placeholders(value) != placeholders(base[key]):
                errors.append(f"[{code}] placeholder mismatch in '{key}': {value!r}")
            if not value.strip():
                errors.append(f"[{code}] empty value for '{key}'")
            if LITERAL_PERCENT.search(value):
                errors.append(f"[{code}] literal % in '{key}' (write %% or rephrase)")
            if len(PLACEHOLDER.findall(value)) > 1 and any("$" not in m.group(0) for m in PLACEHOLDER.finditer(value)):
                errors.append(f"[{code}] use positional placeholders (%1$s) in '{key}'")
        if len(months) != 12 or any(not m.strip() for m in months):
            errors.append(f"[{code}] HIJRI_MONTHS must have 12 non-empty items")

        lines = [
            '<?xml version="1.0" encoding="utf-8"?>',
            f"<!-- Generated by tools/i18n/gen.py from tools/i18n/{code}.py. Edit the source file, not this one. -->",
            "<resources>",
        ]
        for key in base:
            if code != "en" and key in NON_TRANSLATABLE:
                continue
            value = base[key] if code == "en" else strings.get(key)
            if value is None:
                continue
            attrs = ' translatable="false"' if key in NON_TRANSLATABLE else ""
            lines.append(f'    <string name="{key}"{attrs}>{escape(value)}</string>')
        lines.append('    <string-array name="hijri_months">')
        for m in months:
            lines.append(f"        <item>{escape(m)}</item>")
        lines.append("    </string-array>")
        lines.append("</resources>")
        outputs[code] = ("\n".join(lines) + "\n", len(strings))

    if errors:
        print("\nERRORS (nothing was written):")
        for e in errors:
            print(" -", e)
        sys.exit(1)

    for code, (content, count) in outputs.items():
        for folder_name in LANGS[code]:
            folder = os.path.join(RES, folder_name)
            os.makedirs(folder, exist_ok=True)
            with open(os.path.join(folder, "strings.xml"), "w", encoding="utf-8") as f:
                f.write(content)
            print(f"wrote {folder_name}/strings.xml ({count} strings)")
    print("OK: all languages complete and consistent:", ", ".join(available))


if __name__ == "__main__":
    main()
