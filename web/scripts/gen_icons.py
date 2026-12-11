"""Renders the PWA icons from the Android launcher icon (white note on the launcher green).

Source: android/app/src/main/res/drawable/ic_launcher_foreground.xml (108x108 viewport) and the
ic_launcher_background color. The note stays inside the adaptive-icon safe zone, which is also inside the
maskable-icon safe zone, so the same full-bleed image serves "any" and "maskable".
Run: python web/scripts/gen_icons.py  (needs Pillow)
"""
from __future__ import annotations

import re
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "android/app/src/main/res"
OUT = ROOT / "web/public/icons"


def read_sources() -> tuple[str, str]:
    fg = (RES / "drawable/ic_launcher_foreground.xml").read_text(encoding="utf-8")
    bg = (RES / "values/colors.xml").read_text(encoding="utf-8")
    path = re.search(r'android:pathData="([^"]+)"', fg).group(1)
    color = re.search(r'name="ic_launcher_background">(#[0-9A-Fa-f]{6})<', bg).group(1)
    return path, color


def flatten(d: str, steps: int = 24) -> list[list[tuple[float, float]]]:
    """Absolute M/L/C/Z path → polygons (cubics sampled)."""
    tokens = re.findall(r"[MLCZ]|-?\d*\.?\d+", d)
    polys: list[list[tuple[float, float]]] = []
    cur: list[tuple[float, float]] = []
    i, cmd = 0, ""
    num = lambda: float(tokens[i])  # noqa: E731
    while i < len(tokens):
        if tokens[i] in "MLCZ":
            cmd = tokens[i]
            i += 1
            if cmd == "Z":
                if cur:
                    polys.append(cur)
                cur = []
                continue
        if cmd == "M":
            if cur:
                polys.append(cur)
            cur = [(float(tokens[i]), float(tokens[i + 1]))]
            i += 2
            cmd = "L"
        elif cmd == "L":
            cur.append((float(tokens[i]), float(tokens[i + 1])))
            i += 2
        elif cmd == "C":
            p0 = cur[-1]
            p1, p2, p3 = [(float(tokens[i + k]), float(tokens[i + k + 1])) for k in (0, 2, 4)]
            i += 6
            for s in range(1, steps + 1):
                t = s / steps
                mt = 1 - t
                cur.append((
                    mt**3 * p0[0] + 3 * mt * mt * t * p1[0] + 3 * mt * t * t * p2[0] + t**3 * p3[0],
                    mt**3 * p0[1] + 3 * mt * mt * t * p1[1] + 3 * mt * t * t * p2[1] + t**3 * p3[1],
                ))
    if cur:
        polys.append(cur)
    return polys


def render(size: int, path: str, color: str) -> Image.Image:
    ss = 4  # supersampling for smooth edges
    big = size * ss
    img = Image.new("RGB", (big, big), color)
    draw = ImageDraw.Draw(img)
    k = big / 108
    for poly in flatten(path):
        draw.polygon([(x * k, y * k) for x, y in poly], fill="white")
    return img.resize((size, size), Image.LANCZOS)


def main() -> None:
    path, color = read_sources()
    OUT.mkdir(parents=True, exist_ok=True)
    for size in (180, 192, 512):
        render(size, path, color).save(OUT / f"icon-{size}.png", optimize=True)
    svg = (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">'
        f'<rect width="108" height="108" rx="24" fill="{color}"/>'
        f'<path fill="#fff" d="{path}"/></svg>\n'
    )
    (OUT / "icon.svg").write_text(svg, encoding="utf-8")
    print(f"icons: {color}, sizes 180/192/512 + svg")


if __name__ == "__main__":
    main()
