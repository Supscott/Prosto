#!/usr/bin/env python3
"""Builds the promo screenshots of the store listing from plain captures of the app.

    python3 tools/store_screenshots/build.py [--out DIR] [--locale ru-RU]

Input:  raw/<locale>/N.png (1080x2400 device captures), captions.json, style.css,
        icons/ (Material Symbols Rounded, Apache 2.0, from google/material-design-icons).
        Captures are at density 420; 2.png is at 360 with the "address on top" dock, so that eight tabs fit.
        The counters are real: they come from opening news sites first.
Output: fastlane/metadata/android/<locale>/images/phoneScreenshots/N.png, 1440x2560.
9:16 because Google Play refuses a side more than twice the other. Needs Google Chrome (CHROME=<path>).
"""
import argparse
import html
import json
import math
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
# The emulator's status bar is too low for round corners: its CUT rows give way to a BAR high one.
CUT, BAR = 56, 112
CORNER, BEZEL = 132, 26

BLUE, TEAL, AMBER, LAVENDER, NAVY = "#2F6BED", "#087E78", "#FFDDB8", "#DAE1FF", "#1D2B57"
MINT = "#B9F0E4"
INK = {BLUE: "#FFFFFF", TEAL: "#FFFFFF", AMBER: "#4A2F00", LAVENDER: "#001849", MINT: "#00382F"}

# raw: the capture. phone: width and top of the screen on the canvas. lift: the part of the capture shown
# enlarged over the phone (x, y, width, height per locale, corner radius) and its width on the canvas.
# shapes: background figures (points, depth, x, y, size, turn, colour). icon: symbol, colour, points, x, y, size.
# chips: top of the first chip and (symbol, colour) of each; their texts follow the subtitle in captions.json.
SLIDES = [
    {"key": "dock", "raw": 2, "bar": "#EAECF0", "bg": BLUE, "fg": "#FFFFFF", "sub": "#DCE6FF", "phone": (780, 675),
     "lift": ((36, 2193, 1008, {"en-US": 144, "ru-RU": 144}, 72), 1330),
     "shapes": [(12, 0.055, 1250, 1120, 860, 8, "#4A80F6"), (4, 0, 90, 1850, 760, 20, "#2258CC")],
     "icon": ("touch_app", AMBER, 9, 1262, 1290, 310)},
    {"key": "blocking", "raw": 1, "bar": "#FAF8FF", "bg": TEAL, "fg": "#FFFFFF", "sub": "#CFEDE7", "phone": (1040, 680),
     "lift": ((42, 332, 996, {"en-US": 404, "ru-RU": 452}, 74), 1330),
     "shapes": [(4, 0, 110, 1060, 820, 10, "#1B918A"), (12, 0.055, 1400, 1960, 900, 10, "#066963")],
     "chips": (1960, [("web_asset_off", AMBER), ("cookie_off", LAVENDER)])},
    {"key": "workspaces", "raw": 4, "bar": "#FAF8FF", "bg": AMBER, "fg": "#4A2F00", "sub": "#6B4A12", "phone": (1080, 680),
     "shapes": [(4, 0, 1320, 1080, 860, 12, "#FFCB90"), (9, 0.07, 60, 2010, 860, 0, "#FFEBD4")],
     "icon": ("workspaces", TEAL, 8, 205, 2130, 320)},
    {"key": "folders", "raw": 3, "bar": "#FAF8FF", "bg": LAVENDER, "fg": "#001849", "sub": "#33447A", "phone": (1080, 680),
     "shapes": [(9, 0.07, 90, 1070, 860, 10, "#C1CDFF"), (12, 0.055, 1370, 1900, 820, 0, "#EEF1FF")],
     "icon": ("folder", BLUE, 4, 1230, 2330, 330)},
    {"key": "privacy", "raw": 5, "bar": "#121318", "bg": NAVY, "fg": "#FFFFFF", "sub": "#C3CFFF", "phone": (1040, 680),
     "shapes": [(12, 0.055, 1330, 1080, 880, 0, "#2C3E7A"), (4, 0, 80, 1980, 860, 12, "#263569")],
     "chips": (1952, [("visibility_off", LAVENDER), ("no_accounts", AMBER), ("code", MINT)])},
]


def shape(points: int, depth: float, colour: str) -> str:
    """A Material 3 Expressive figure: the clover for 4 points, else a cookie, a circle with soft lobes."""
    if points == 4:
        leaves = "".join(f'<circle cx="{x}" cy="{y}" r="27"/>' for x in (27, 73) for y in (27, 73))
        return f'<svg viewBox="0 0 100 100"><g fill="{colour}">{leaves}<rect x="27" y="27" width="46" height="46"/></g></svg>'
    outline = []
    for step in range(360):
        angle = math.radians(step)
        radius = 50 * (1 - depth + depth * math.cos(points * angle))
        outline.append(f"{50 + radius * math.cos(angle):.2f} {50 + radius * math.sin(angle):.2f}")
    return f'<svg viewBox="0 0 100 100"><path fill="{colour}" d="M{"L".join(outline)}Z"/></svg>'


def symbol(name: str, colour: str) -> str:
    source = (HERE / "icons" / f"{name}.svg").read_text(encoding="utf-8")
    return source.replace("<svg ", f'<svg class="symbol" fill="{colour}" ', 1)


def phone(slide: dict, image: str) -> str:
    width, top = slide["phone"]
    k = width / RAW_WIDTH
    height = (RAW_HEIGHT - CUT + BAR) * k
    bezel = BEZEL * k
    ink = "#FFFFFF" if slide["key"] == "privacy" else "#1A1B20"
    middle = BAR * k / 2
    return (
        f'<div class="phone" style="top: {top}px; width: {width + 2 * bezel}px; height: {height + 2 * bezel}px;'
        f' border-radius: {(CORNER + BEZEL) * k}px">'
        f'<div class="key" style="top: {height * 0.235}px; height: {height * 0.055}px"></div>'
        f'<div class="key" style="top: {height * 0.325}px; height: {height * 0.125}px"></div>'
        f'<div class="screen" style="inset: {bezel}px; border-radius: {CORNER * k}px; background: {slide["bar"]}">'
        f'<div class="shot" style="{image}; top: {BAR * k}px; height: {(RAW_HEIGHT - CUT) * k}px;'
        f' background-position: 0 {-CUT * k}px"></div>'
        f'<div class="time" style="color: {ink}; left: {74 * k}px; top: {middle + 4 * k}px; font-size: {40 * k}px;'
        f' line-height: 0">10:00</div>'
        f'<div class="status" style="right: {66 * k}px; top: {middle - 20 * k}px; gap: {4 * k}px">'
        + "".join(
            symbol(name, ink).replace('height="48"', f'height="{42 * k}"').replace('width="48"', f'width="{42 * k}"')
            for name in ("signal_wifi_4_bar", "battery_full")
        )
        + f'</div><div class="camera" style="top: {middle}px; width: {58 * k}px; height: {58 * k}px"></div></div></div>'
    )


def lift(slide: dict, locale: str, image: str) -> str:
    (x, y, w, heights, radius), lift_width = slide["lift"]
    width, top = slide["phone"]
    k, h, zoom = width / RAW_WIDTH, heights[locale], lift_width / w
    center = top + (BEZEL + BAR - CUT + y + h / 2) * k
    return (
        f'<div class="lift" style="{image}; width: {lift_width}px; height: {h * zoom}px;'
        f" top: {center - h * zoom / 2}px; border-radius: {radius * zoom}px;"
        f' background-size: {RAW_WIDTH * zoom}px; background-position: {-x * zoom}px {-y * zoom}px"></div>'
    )


def page(slide: dict, locale: str, title: str, subtitle: str, *chips: str) -> str:
    image = f"background-image: url({(HERE / 'raw' / locale / f'{slide['raw']}.png').as_uri()})"
    body = ""
    for points, depth, x, y, size, turn, colour in slide["shapes"]:
        body += (
            f'<div class="shape" style="left: {x - size / 2}px; top: {y - size / 2}px; width: {size}px;'
            f' transform: rotate({turn}deg)">{shape(points, depth, colour)}</div>'
        )
    body += f"<h1>{html.escape(title)}</h1><p>{html.escape(subtitle)}</p>" + phone(slide, image)
    if "lift" in slide:
        body += lift(slide, locale, image)
    if "icon" in slide:
        name, colour, points, x, y, size = slide["icon"]
        body += (
            f'<div class="icon" style="left: {x}px; top: {y}px; width: {size}px; height: {size}px">'
            f"{shape(points, 0.07, colour)}{symbol(name, INK[colour])}</div>"
        )
    if "chips" in slide:
        top, looks = slide["chips"]
        body += f'<div class="chips" style="top: {top}px">'
        for text, (name, colour) in zip(chips, looks, strict=True):
            body += (
                f'<div class="chip" style="background: {colour}; color: {INK[colour]}">'
                f"<div>{shape(9, 0.07, INK[colour])}{symbol(name, colour)}</div>{html.escape(text)}</div>"
            )
        body += "</div>"
    fonts = "".join(
        f"@font-face {{ font-family: {family}; font-weight: {weight}; src: url({(FONTS / name).as_uri()}); }}"
        for family, weight, name in (
            ("Manrope", 700, "manrope_bold.ttf"), ("Inter", 500, "inter_medium.ttf"), ("Inter", 600, "inter_semibold.ttf"),
        )
    )
    style = (HERE / "style.css").read_text(encoding="utf-8")
    colours = f'body {{ background: {slide["bg"]}; color: {slide["fg"]} }} p {{ color: {slide["sub"]} }}'
    return f'<!doctype html><meta charset="utf-8"><style>{fonts}{style}{colours}</style>{body}'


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
