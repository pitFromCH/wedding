"""Prepare wedding photos for both prototypes.

Usage:
  uv run --with pillow tools/prepare_photos.py              # build bootstrap/shared/img/
  uv run --with pillow tools/prepare_photos.py --contact DIR # write contact sheets to DIR

Originals in /Fotos are only read, never modified.
"""
import io
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageOps

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "Fotos"
OUT = ROOT / "bootstrap" / "shared" / "img"
MAX_BYTES = 600 * 1024

# Explicit mapping, chosen after looking at the contact sheets (--contact).
# target -> (source file, aspect (w, h), max long edge px, focus x, focus y[, zoom])
# focus = relative point (0..1) the crop is centred on (clamped to the image).
# zoom  = optional; 1 = largest crop with that aspect, 2 = half the size (tighter, e.g. faces).
HERO, SQ, STORY, WIDE, TALL, LAND = (16, 9), (1, 1), (9, 7), (3, 2), (2, 3), (4, 3)
MAPPING = {
    # hero slides (16:9, 1920 px)
    "hero-1": ("16.jpg", HERO, 1920, 0.55, 0.45),
    "hero-2": ("7.jpg", HERO, 1920, 0.5, 0.45),
    "hero-3": ("9.jpg", HERO, 1920, 0.45, 0.45),
    # portraits for round / arch frames (1:1, 800 px)
    "couple": ("3.jpg", SQ, 800, 0.4, 0.45),
    "jana": ("DSC00254.JPG", SQ, 800, 0.36, 0.64, 1.8),
    "claudio": ("DSC00254.JPG", SQ, 800, 0.61, 0.38, 2.0),
    # story timeline (9:7)
    "story-1": ("2016_DSC02456.JPG", STORY, 1200, 0.55, 0.5),
    "story-2": ("Jana.jpg", STORY, 1200, 0.4, 0.5),
    "story-3": ("IMG-2492.jpg", STORY, 1200, 0.45, 0.55),
    "story-4": ("da5ed29b-6725-42c9-bcb5-4dc14bf5bf33.JPG", STORY, 1200, 0.5, 0.55),
    # gallery (mixed formats)
    "gallery-01": ("14.jpg", TALL, 1400, 0.5, 0.6),
    "gallery-02": ("18.jpg", WIDE, 1600, 0.5, 0.5),
    "gallery-03": ("24.jpg", LAND, 1400, 0.55, 0.5),
    "gallery-04": ("27.jpg", TALL, 1400, 0.5, 0.5),
    "gallery-05": ("22.jpg", LAND, 1400, 0.45, 0.5),
    "gallery-06": ("IMG-0923.jpg", SQ, 1200, 0.5, 0.45),
    "gallery-07": ("5.jpg", TALL, 1400, 0.5, 0.5),
    "gallery-08": ("DSC02485.JPG", WIDE, 1600, 0.5, 0.5),
    "gallery-09": ("IMG-1868.jpg", TALL, 1400, 0.5, 0.45),
    "gallery-10": ("Jana01.jpg", LAND, 1400, 0.5, 0.5),
    "gallery-11": ("19.jpg", WIDE, 1600, 0.5, 0.5),
    "gallery-12": ("29.jpg", TALL, 1400, 0.5, 0.6),
    # venues / holiday (3:2) - placeholders, no real venue photos available
    "venue-apero": ("Jana06.jpg", WIDE, 1400, 0.5, 0.45),
    "venue-hochzeit": ("26.jpg", WIDE, 1400, 0.45, 0.5),
    "ferien": ("Jana3.jpg", WIDE, 1400, 0.5, 0.45),
}


def load(name):
    im = Image.open(SRC / name)
    im = ImageOps.exif_transpose(im)
    return im.convert("RGB")


def crop_to(im, aspect, fx, fy, zoom=1.0):
    if not aspect:
        return im
    w, h = im.size
    target = aspect[0] / aspect[1]
    if w / h > target:
        nw, nh = round(h * target), h
    else:
        nw, nh = w, round(w / target)
    nw, nh = round(nw / zoom), round(nh / zoom)
    cx, cy = fx * w, fy * h
    left = min(max(0, round(cx - nw / 2)), w - nw)
    top = min(max(0, round(cy - nh / 2)), h - nh)
    return im.crop((left, top, left + nw, top + nh))


def fit(im, max_edge):
    w, h = im.size
    scale = min(1.0, max_edge / max(w, h))
    if scale < 1:
        im = im.resize((round(w * scale), round(h * scale)), Image.LANCZOS)
    return im


def encode(im):
    q = 82
    while True:
        buf = io.BytesIO()
        im.save(buf, "JPEG", quality=q, optimize=True, progressive=True)
        if buf.tell() < MAX_BYTES or q <= 40:
            return buf.getvalue(), q
        q -= 4


def build():
    OUT.mkdir(parents=True, exist_ok=True)
    for target, (src, aspect, max_edge, fx, fy, *rest) in MAPPING.items():
        im = fit(crop_to(load(src), aspect, fx, fy, *rest), max_edge)
        data, q = encode(im)
        (OUT / f"{target}.jpg").write_bytes(data)
        print(f"{target:16} <- {src:44} {im.size[0]}x{im.size[1]} q={q} {len(data)//1024} KB")
    too_big = [p.name for p in OUT.glob("*.jpg") if p.stat().st_size >= MAX_BYTES]
    if too_big:
        print("TOO BIG:", too_big)
        sys.exit(1)
    print(f"OK: {len(MAPPING)} images, all < 600 KB")


def contact(dest):
    dest = Path(dest)
    dest.mkdir(parents=True, exist_ok=True)
    files = sorted(p.name for p in SRC.iterdir() if p.suffix.lower() in (".jpg", ".jpeg"))
    cell, cols, per = 320, 4, 12
    for s in range(0, len(files), per):
        chunk = files[s:s + per]
        rows = (len(chunk) + cols - 1) // cols
        sheet = Image.new("RGB", (cols * cell, rows * (cell + 24)), "white")
        d = ImageDraw.Draw(sheet)
        for i, name in enumerate(chunk):
            im = load(name)
            im.thumbnail((cell - 8, cell - 8))
            x, y = (i % cols) * cell, (i // cols) * (cell + 24)
            sheet.paste(im, (x + 4, y + 4))
            d.text((x + 6, y + cell + 4), f"{name} {load(name).size}", fill="black")
        p = dest / f"contact-{s // per + 1}.jpg"
        sheet.save(p, quality=85)
        print(p)


if __name__ == "__main__":
    if len(sys.argv) > 2 and sys.argv[1] == "--contact":
        contact(sys.argv[2])
    else:
        build()
