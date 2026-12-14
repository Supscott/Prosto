#!/usr/bin/env python3
"""Builds the promo screenshots of the store listing from plain captures of the app.

    python3 tools/store_screenshots/build.py [--out DIR] [--locale ru-RU]

Input:  raw/<locale>/N.png (1080x2400 device captures) and captions.json.
Output: fastlane/metadata/android/<locale>/images/phoneScreenshots/N.png, 1440x2560.
9:16 because Google Play refuses a side more than twice the other. Needs Google Chrome (CHROME=<path>).
"""
import argparse
import html
import json
import os
import subprocess
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
FONTS = REPO / "app/src/main/res/font"
CHROME = os.environ.get("CHROME", "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")
WIDTH, HEIGHT = 1440, 2560
RAW_WIDTH, RAW_HEIGHT = 1080, 2400

# raw: the capture. phone: width and top of the screen on the canvas. lift: the part of the capture shown
# enlarged over the phone (x, y, width, height per locale, corner radius) and its width on the canvas.
# badges: top of the first badge; their texts are the captions after the title and the subtitle.
SLIDES = [
    {"key": "dock", "raw": 2, "bg": "#2F6BED", "fg": "#FFFFFF", "sub": "#DCE6FF", "phone": (800, 690),
     "lift": ((42, 2158, 996, {"en-US": 168, "ru-RU": 168}, 84), 1320)},
    {"key": "blocking", "raw": 1, "bg": "#087E78", "fg": "#FFFFFF", "sub": "#CFEDE7", "phone": (1080, 730),
     "lift": ((42, 332, 996, {"en-US": 404, "ru-RU": 452}, 74), 1320), "badges": 2130},
    {"key": "workspaces", "raw": 4, "bg": "#FFDDB8", "fg": "#4A2F00", "sub": "#6B4A12", "phone": (1120, 730)},
    {"key": "folders", "raw": 3, "bg": "#DAE1FF", "fg": "#001849", "sub": "#33447A", "phone": (1200, 730)},
    {"key": "privacy", "raw": 5, "bg": "#1D2B57", "fg": "#FFFFFF", "sub": "#C3CFFF", "phone": (1080, 730), "badges": 2020},
]

CSS = """
@font-face { font-family: Manrope; font-weight: 700; src: url(FONTS/manrope_bold.ttf); }
@font-face { font-family: Inter; font-weight: 500; src: url(FONTS/inter_medium.ttf); }
* { margin: 0; box-sizing: border-box; }
body { width: 1440px; height: 2560px; overflow: hidden; position: relative; }
h1 { position: absolute; top: 150px; left: 60px; right: 60px; text-align: center; white-space: pre-line;
     font: 700 136px/1.1 Manrope; letter-spacing: -0.03em; }
p { position: absolute; top: 500px; left: 60px; right: 60px; text-align: center; font: 500 54px/1.3 Inter;
    letter-spacing: -0.01em; }
.phone { position: absolute; left: 50%; transform: translateX(-50%); border: 18px solid #0B0D12;
         box-sizing: content-box; background-size: 100%; box-shadow: 0 40px 90px rgb(0 0 0 / .28); }
.lift { position: absolute; left: 50%; transform: translateX(-50%); box-shadow: 0 30px 80px rgb(0 0 0 / .38); }
.badges { position: absolute; left: 0; right: 0; display: flex; flex-direction: column; align-items: center; gap: 28px; }
.badges span { display: flex; align-items: center; gap: 24px; padding: 32px 56px 32px 40px; border-radius: 999px;
               background: #DAE1FF; color: #001849; font: 500 54px/1.2 Inter; letter-spacing: -0.01em;
               box-shadow: 0 20px 50px rgb(0 0 0 / .3); }
"""

CHECK = (
    '<svg width="64" height="64" viewBox="0 0 24 24"><circle cx="12" cy="12" r="11" fill="#2F6BED"/>'
    '<path d="M7 12.5l3.3 3.3L17 9" fill="none" stroke="#fff" stroke-width="2.4" stroke-linecap="round"'
    ' stroke-linejoin="round"/></svg>'
)


def page(slide: dict, locale: str, title: str, subtitle: str, *badges: str) -> str:
    raw = HERE / "raw" / locale / f"{slide['raw']}.png"
    width, top = slide["phone"]
    scale = width / RAW_WIDTH
    image = f"background-image: url({raw.as_uri()})"
    body = (
        f'<div class="phone" style="{image}; top: {top}px; width: {width}px; height: {RAW_HEIGHT * scale}px;'
        f' border-radius: {width * 0.05 + 18}px"></div>'
    )
    if "lift" in slide:
        (x, y, w, heights, radius), lift_width = slide["lift"]
        h = heights[locale]
        zoom = lift_width / w
        center = top + 18 + (y + h / 2) * scale
        body += (
            f'<div class="lift" style="{image}; width: {lift_width}px; height: {h * zoom}px;'
            f" top: {center - h * zoom / 2}px; border-radius: {radius * zoom}px;"
            f' background-size: {RAW_WIDTH * zoom}px; background-position: {-x * zoom}px {-y * zoom}px"></div>'
        )
    if badges:
        items = "".join(f"<span>{CHECK}{html.escape(badge)}</span>" for badge in badges)
        body += f'<div class="badges" style="top: {slide["badges"]}px">{items}</div>'
    return (
        f'<!doctype html><meta charset="utf-8"><style>{CSS.replace("FONTS", FONTS.as_uri())}'
        f'body {{ background: {slide["bg"]}; color: {slide["fg"]} }} p {{ color: {slide["sub"]} }}</style>'
        f"<h1>{html.escape(title)}</h1><p>{html.escape(subtitle)}</p>{body}"
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", type=Path, help="write <locale>/N.png here instead of fastlane/")
    parser.add_argument("--locale", help="build one locale only")
    args = parser.parse_args()
    captions = json.loads((HERE / "captions.json").read_text(encoding="utf-8"))
    for locale, texts in captions.items():
        if args.locale and locale != args.locale:
            continue
        out = args.out / locale if args.out else REPO / f"fastlane/metadata/android/{locale}/images/phoneScreenshots"
        out.mkdir(parents=True, exist_ok=True)
        for number, slide in enumerate(SLIDES, 1):
            with tempfile.TemporaryDirectory() as tmp:
                source = Path(tmp) / "slide.html"
                source.write_text(page(slide, locale, *texts[slide["key"]]), encoding="utf-8")
                target = (out / f"{number}.png").resolve()
                subprocess.run(
                    [CHROME, "--headless=new", f"--user-data-dir={tmp}/profile", "--hide-scrollbars",
                     "--force-device-scale-factor=1", f"--window-size={WIDTH},{HEIGHT}",
                     "--allow-file-access-from-files", f"--screenshot={target}", source.as_uri()],
                    check=True, capture_output=True, timeout=90,
                )
                print(target)


if __name__ == "__main__":
    main()
