"""Exports the transparent 1024 px icon masters to Android density buckets (§17).

Each icon goes to res/drawable-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic3d_<name>.webp at 48/72/96/144/192 px (a 48 dp
base), lossy WebP with an alpha channel. Android picks the bucket for the screen, so memory stays small.

Usage:  python3 tools/icons/export_android.py <masters_dir> <res_dir>
"""
import glob
import os
import re
import sys

from PIL import Image

BUCKETS = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def main(src, res):
    files = sorted(glob.glob(os.path.join(src, "*_transparent.png")))
    if not files:
        sys.exit("no *_transparent.png masters in " + src)
    total = 0
    for f in files:
        name = re.sub(r"^\d+_", "", os.path.basename(f)).replace("_transparent.png", "")
        im = Image.open(f).convert("RGBA")
        for bucket, px in BUCKETS.items():
            out_dir = os.path.join(res, "drawable-" + bucket)
            os.makedirs(out_dir, exist_ok=True)
            out = os.path.join(out_dir, name + ".webp")
            im.resize((px, px), Image.LANCZOS).save(out, "WEBP", quality=90, method=6)
            total += os.path.getsize(out)
    print(f"{len(files)} icons x {len(BUCKETS)} densities, {total // 1024} KB")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
