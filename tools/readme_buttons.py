#!/usr/bin/env python3
"""Builds the README link buttons: assets/readme/{light,dark}/<name>.svg.

Each button is a pill with an icon in a circle and two lines of text. The text is converted to
outlines with the app's own Inter font (app/src/main/res/font), because GitHub shows an SVG as an
image and loads no fonts. README.md picks the variant with <picture> and prefers-color-scheme.

Icons live in tools/readme_buttons/icons: Simple Icons (CC0) and Material Symbols Rounded
(Apache 2.0), downloaded as they are. Edit BUTTONS below and rerun.

Needs fontTools (`pip install fonttools`, a venv is fine):
    python3 tools/readme_buttons.py
"""

import re
from pathlib import Path

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parent.parent
ICONS = ROOT / "tools" / "readme_buttons" / "icons"
FONTS = ROOT / "app" / "src" / "main" / "res" / "font"
OUT = ROOT / "assets" / "readme"

WIDTH, HEIGHT = 360, 96
ICON_BOX, ICON_SIZE = 60, 30
TEXT_X = 18 + ICON_BOX + 16
TEXT_MAX = WIDTH - TEXT_X - 26

# name, icon, small line, main line, primary
BUTTONS = [
    ("download-apk", "android", "Download", "prosto.apk", True),
    ("obtainium", "obtainium", "Get it on", "Obtainium", False),
    ("google-play", "googleplay", "Closed test on", "Google Play", False),
    ("website", "language", "Website", "prostobrowser.com", False),
    ("ko-fi", "kofi", "Support on", "Ko-fi", False),
    ("report-issue", "bug_report", "Found a bug?", "Report it", False),
]

# Material 3 roles from the app's blue scheme.
THEMES = {
    "light": {
        "tonal": dict(bg="#E3EAFC", circle="#0B57D0", icon="#FFFFFF", small="#44474F", main="#0B1D45"),
        "primary": dict(bg="#0B57D0", circle="#FFFFFF", icon="#0B57D0", small="#D8E2FF", main="#FFFFFF"),
    },
    "dark": {
        "tonal": dict(bg="#262B38", circle="#A8C7FA", icon="#062E6F", small="#C4C6D0", main="#E2E6F3"),
        "primary": dict(bg="#A8C7FA", circle="#062E6F", icon="#A8C7FA", small="#0B3A86", main="#062E6F"),
    },
}


class Outliner:
    def __init__(self, path):
        self.font = TTFont(path)
        self.glyphs = self.font.getGlyphSet()
        self.cmap = self.font.getBestCmap()
        self.upm = self.font["head"].unitsPerEm

    def width(self, text, size):
        return sum(self.glyphs[self.cmap[ord(c)]].width for c in text) * size / self.upm

    def path(self, text, size, x, baseline):
        scale = size / self.upm
        pen = SVGPathPen(self.glyphs)
        advance = 0
        for c in text:
            glyph = self.glyphs[self.cmap[ord(c)]]
            glyph.draw(TransformPen(pen, (scale, 0, 0, -scale, x + advance * scale, baseline)))
            advance += glyph.width
        return pen.getCommands()


def icon(name, x, y, color):
    svg = (ICONS / f"{name}.svg").read_text()
    view_box = re.search(r'viewBox="([^"]+)"', svg).group(1)
    paths = "".join(f'<path d="{d}"/>' for d in re.findall(r'<path[^>]* d="([^"]+)"', svg))
    return (f'<svg x="{x}" y="{y}" width="{ICON_SIZE}" height="{ICON_SIZE}" viewBox="{view_box}" '
            f'fill="{color}">{paths}</svg>')


def button(regular, bold, icon_name, small, main, colors, title):
    main_size = 25
    while bold.width(main, main_size) > TEXT_MAX:
        main_size -= 0.5
    cx, cy = 18 + ICON_BOX / 2, HEIGHT / 2
    return "".join([
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{WIDTH}" height="{HEIGHT}" '
        f'viewBox="0 0 {WIDTH} {HEIGHT}" role="img" aria-label="{title}">',
        f"<title>{title}</title>",
        f'<rect width="{WIDTH}" height="{HEIGHT}" rx="{HEIGHT / 2}" fill="{colors["bg"]}"/>',
        f'<circle cx="{cx}" cy="{cy}" r="{ICON_BOX / 2}" fill="{colors["circle"]}"/>',
        icon(icon_name, cx - ICON_SIZE / 2, cy - ICON_SIZE / 2, colors["icon"]),
        f'<path fill="{colors["small"]}" d="{regular.path(small, 15, TEXT_X, 40)}"/>',
        f'<path fill="{colors["main"]}" d="{bold.path(main, main_size, TEXT_X, 69)}"/>',
        "</svg>\n",
    ])


def main():
    regular = Outliner(FONTS / "inter_medium.ttf")
    bold = Outliner(FONTS / "inter_bold.ttf")
    for theme, roles in THEMES.items():
        folder = OUT / theme
        folder.mkdir(parents=True, exist_ok=True)
        for name, icon_name, small, main_text, primary in BUTTONS:
            colors = roles["primary" if primary else "tonal"]
            svg = button(regular, bold, icon_name, small, main_text, colors, f"{small} {main_text}")
            (folder / f"{name}.svg").write_text(svg)
    print(f"Wrote {len(BUTTONS) * len(THEMES)} buttons to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
