"""Motion invariant: easing curves and durations come from ui/theme/Motion.kt (Material 3 tokens)."""

import re

from invariants_common import MAIN_DIR, ROOT

UI_DIR = MAIN_DIR / "java" / "com" / "jestk" / "browser" / "ui"

# Files (or folders) under ui/ that keep their own curves, and why.
EXCEPTIONS = {
    "theme/Motion.kt": "the tokens",
    "navigation/TabSwitchAnimation.kt": "tab switch, tuned by hand",
    "views/TabSwitchPageCard.kt": "tab switch, tuned by hand",
    "views/TabSwitchExitPlan.kt": "tab switch, tuned by hand",
    "overlays/SearchOpenTransition.kt": "flight of the Home search field, tuned by hand (APP-586)",
    "app/DockHost.kt": "the dock's slide, in step with the page's edge",
    "views/PageViewportInsets.kt": "the page's edge, in step with the dock's slide",
    "overlays/FullscreenVideoLayer.kt": "the player, tuned by hand",
    "overlays/TutorialSceneModel.kt": "drawn tutorial scenes, not a transition of the UI",
    "festive/": "the festive theme, tuned by hand",
}

COMMENTS = re.compile(r"/\*.*?\*/|//[^\n]*", re.S)
MATERIAL2_CURVE = re.compile(r"\b(FastOutSlowInEasing|LinearOutSlowInEasing|FastOutLinearInEasing)\b")
TWEEN_CALL = re.compile(r"(?<!\.)\btween\s*(?:<[^()]*?>)?\s*\(")


def _arguments(source, start):
    """The text from [start] to the parenthesis that closes the call."""
    depth = 1
    for i in range(start, len(source)):
        depth += {"(": 1, ")": -1}.get(source[i], 0)
        if depth == 0:
            return source[start:i]
    return source[start:]


def own_motion_specs(source):
    """(line, what) of each Material 2 curve and each tween with a curve of its own; a linear tween is fine."""
    code = COMMENTS.sub(lambda m: re.sub(r"[^\n]", " ", m.group()), source)
    found = [(m.start(), m.group(1)) for m in MATERIAL2_CURVE.finditer(code)]
    for call in TWEEN_CALL.finditer(code):
        arguments = _arguments(code, call.end())
        if "LinearEasing" not in arguments and not MATERIAL2_CURVE.search(arguments):
            found.append((call.start(), "tween()"))
    return [(code.count("\n", 0, at) + 1, what) for at, what in sorted(found)]


def check_motion_tokens():
    """Animations take their curve and duration from Motion (APP-605)."""
    errors = []
    for file in sorted(UI_DIR.rglob("*.kt")):
        path = file.relative_to(UI_DIR).as_posix()
        if any(path == kept or (kept.endswith("/") and path.startswith(kept)) for kept in EXCEPTIONS):
            continue
        for lineno, what in own_motion_specs(file.read_text(encoding="utf-8")):
            errors.append(
                f"{file.relative_to(ROOT)}:{lineno}: {what} uses its own curve; take the spec from ui/theme/Motion.kt"
            )
    return errors
