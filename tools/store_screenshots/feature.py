#!/usr/bin/env python3
"""Builds the store listing's 512x512 icon and 1024x500 feature graphic, in the look of the screenshots.

    python3 tools/store_screenshots/feature.py

Input:  the mark of assets/logo.svg, raw/<locale>/2.png (its dock), and the fonts and figures of build.py.
Output: fastlane/metadata/android/<locale>/images/icon.png and featureGraphic.png. Needs Google Chrome (CHROME=<path>).
"""
import re
import subprocess
import tempfile
from pathlib import Path

from build import CHROME, TEAL, FONTS, HERE, REPO, shape

WIDTH, HEIGHT = 1024, 500
# The dock in the raw capture (x, y, width, height, corner radius) and its width on the graphic.
DOCK, DOCK_WIDTH = (48, 2124, 984, 192, 96), 800
TAGLINES = {"en-US": "All your tabs in sight", "ru-RU": "Все вкладки на виду"}
# Background figures: points, depth, centre x and y, size, turn, colour.
SHAPES = [(12, 0.055, 960, 60, 430, 8, "#1B918A"), (4, 0, 40, 450, 380, 20, "#066963")]


def mark(size: int, view: str) -> str:
    """The "c" of the brand logo in white, without its tile."""
    path = re.search(r'<path d="([^"]+)"', (REPO / "assets/logo.svg").read_text(encoding="utf-8"))[1]
    return f'<svg width="{size}" height="{size}" viewBox="{view}"><path fill="#FFFFFF" d="{path}"/></svg>'


def icon() -> str:
    """A full square: Google Play rounds the corners itself."""
    return f'<!doctype html><style>body {{ margin: 0; background: {TEAL} }} svg {{ display: block }}</style>{mark(512, "0 0 80 80")}'


def page(locale: str) -> str:
    fonts = "".join(
        f"@font-face {{ font-family: {family}; font-weight: {weight}; src: url({(FONTS / name).as_uri()}); }}"
        for family, weight, name in (("Manrope", 700, "manrope_bold.ttf"), ("Inter", 500, "inter_medium.ttf"))
    )
    figures = "".join(
        f'<div style="position: absolute; left: {x - size / 2}px; top: {y - size / 2}px; width: {size}px;'
        f' transform: rotate({turn}deg)">{shape(points, depth, colour)}</div>'
        for points, depth, x, y, size, turn, colour in SHAPES
    )
    x, y, w, h, radius = DOCK
    zoom = DOCK_WIDTH / w
    raw = (HERE / "raw" / locale / "2.png").as_uri()
    return (
        f'<!doctype html><meta charset="utf-8"><style>{fonts}'
        f"* {{ margin: 0; box-sizing: border-box; }}"
        f"body {{ width: {WIDTH}px; height: {HEIGHT}px; overflow: hidden; position: relative;"
        f" background: {TEAL}; color: #FFFFFF; }}"
        ".brand { position: absolute; top: 62px; left: 0; right: 0; display: flex; justify-content: center;"
        " align-items: center; gap: 28px; font: 700 112px/1 Manrope; letter-spacing: -0.035em; }"
        ".brand svg { margin-right: -4px; }"
        "p { position: absolute; top: 224px; left: 40px; right: 40px; text-align: center; color: #CFEDE7;"
        " font: 500 40px/1.3 Inter; letter-spacing: -0.01em; }"
        ".dock { position: absolute; left: 50%; transform: translateX(-50%); top: 320px;"
        " box-shadow: 0 22px 50px rgb(0 0 0 / .34); }"
        f"</style>{figures}"
        f'<div class="brand">{mark(112, "16 14 48 52")}Prosto</div>'
        f"<p>{TAGLINES[locale]}</p>"
        f'<div class="dock" style="width: {DOCK_WIDTH}px; height: {h * zoom}px; border-radius: {radius * zoom}px;'
        f" background-image: url({raw}); background-size: {1080 * zoom}px;"
        f' background-position: {-x * zoom}px {-y * zoom}px"></div>'
    )


def render(markup: str, target: Path, width: int, height: int) -> None:
    with tempfile.TemporaryDirectory() as tmp:
        source = Path(tmp) / "page.html"
        source.write_text(markup, encoding="utf-8")
        subprocess.run(
            [CHROME, "--headless=new", f"--user-data-dir={tmp}/profile", "--hide-scrollbars",
             "--force-device-scale-factor=1", f"--window-size={width},{height}",
             "--allow-file-access-from-files", f"--screenshot={target}", source.as_uri()],
            check=True, capture_output=True, timeout=90,
        )
        print(target)


def main() -> None:
    for locale in TAGLINES:
        images = REPO / f"fastlane/metadata/android/{locale}/images"
        render(icon(), images / "icon.png", 512, 512)
        render(page(locale), images / "featureGraphic.png", WIDTH, HEIGHT)


if __name__ == "__main__":
    main()
