#!/usr/bin/env python3
"""Downloads the filter lists named in tools/filterlists/lists.json and ships them as assets.

Each list is fetched over HTTPS, preprocessed (uBlock Origin `!#include` and `!#if` directives
are resolved, because adblock-rust treats them as comments), written to
tools/filterlists/<id>.txt, and copied to
app/src/main/assets/filters/standard/<engine>/<id>.txt for every engine it feeds (Standard
preset only: Strict lists are downloaded at runtime and never ship in the APK).

Preprocessing environment (what a Chromium-based Android WebView can do): `env_chromium`,
`env_mobile` and `ext_ublock` are true; `env_firefox`, `env_safari`, `env_mv3`, `ext_ubol`, `ext_abp`,
`cap_html_filtering` and `cap_ipaddress` are false.

A list marked `"local": true` (tools/filterlists/prosto.txt, Prosto's own site fixes) is edited by
hand: it is never fetched and stays out of the runtime catalog, so the runtime updater leaves the
bundled copy alone.

A list marked `"trusted": true` may use `trusted-*` scriptlets, which can run anything on a page. As in
uBlock Origin, that is for its own lists (uBlockOrigin/uAssets) and for Prosto's site fixes only;
`--check` refuses the mark on any other list.

A list with `"preset": "language"` belongs to the language packs named in `"packs"` (APP-634): the app downloads it when
the user turns such a pack on, or by itself when the phone is in one of the pack's `"languages"`. It is fetched here only
to see that the app can use it, and not kept, unless it is marked `"stored"` (RU AdList: the native tests read it).

`"fetched"` is the time (UTC) of the download that a list comes from. The app gets it as `bundledAt` and uses
a copy it downloaded itself only when that one is newer.

Usage:
    python3 tools/update_filterlists.py            # download, update sha256, refresh assets
    python3 tools/update_filterlists.py --offline  # no download: refresh assets and sha256 from tools/filterlists
    python3 tools/update_filterlists.py --check    # offline: assets match tools/filterlists and sha256,
                                                   # no list is over half of the app's per-list cap
"""

import hashlib
import json
import math
import re
import shutil
import sys
import urllib.request
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urljoin

ROOT = Path(__file__).resolve().parent.parent
LISTS_DIR = ROOT / "tools" / "filterlists"
MANIFEST = LISTS_DIR / "lists.json"
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "filters"
CATALOG = ROOT / "app" / "src" / "main" / "assets" / "adblock" / "lists.json"
UPDATER = ROOT / "app/src/main/java/com/jestk/browser/engine/adblock/FilterListUpdater.kt"

TRUE_FLAGS = {"env_chromium", "env_mobile", "ext_ublock"}
KNOWN_FLAGS = TRUE_FLAGS | {
    "env_firefox", "env_safari", "env_mv3", "ext_ubol", "ext_abp", "ext_devbuild", "cap_html_filtering",
    "cap_ipaddress", "adguard", "adguard_ext_android_cb", "cap_user_stylesheet",
}
USER_AGENT = "ProstoFilterListUpdater/1.0"
TRUSTED_URL = "https://ublockorigin.github.io/uAssets/"
TIME_FORMAT = "%Y-%m-%dT%H:%M:%SZ"


def load_manifest() -> list:
    return json.loads(MANIFEST.read_text(encoding="utf-8"))["lists"]


def load_packs() -> list:
    return json.loads(MANIFEST.read_text(encoding="utf-8"))["packs"]


def save_manifest(lists: list) -> None:
    text = json.dumps({"lists": lists, "packs": load_packs()}, indent=2, ensure_ascii=False)
    MANIFEST.write_text(text + "\n", encoding="utf-8")


def is_stored(entry: dict) -> bool:
    return entry["preset"] != "language" or entry.get("stored", False)


def fetch(url: str) -> str:
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=180) as response:
        return response.read().decode("utf-8")


def evaluate(condition: str) -> bool:
    condition = condition.strip()
    negate = condition.startswith("!")
    flag = condition.lstrip("!")
    if flag not in KNOWN_FLAGS:
        raise ValueError(f"unknown preprocessor flag: {condition!r}")
    return (flag in TRUE_FLAGS) != negate


def preprocess(text: str, base_url: str, depth: int = 0) -> str:
    """Resolves `!#include` (relative to base_url) and `!#if/!#else/!#endif` blocks."""
    if depth > 5:
        raise ValueError("include nesting too deep")
    out = []
    stack = []  # each frame: [parent_active, branch_active]
    for line in text.splitlines():
        stripped = line.strip()
        active = all(frame[1] for frame in stack)
        if stripped.startswith("!#if "):
            stack.append([active, evaluate(stripped[5:])])
        elif stripped == "!#else":
            stack[-1][1] = not stack[-1][1]
        elif stripped == "!#endif":
            stack.pop()
        elif not active:
            continue
        elif stripped.startswith("!#include "):
            target = urljoin(base_url, stripped[len("!#include "):].strip())
            out.append(preprocess(fetch(target), target, depth + 1).rstrip("\n"))
        else:
            out.append(line)
    if stack:
        raise ValueError("unbalanced !#if")
    return "\n".join(out) + "\n"


def catalog_text(lists: list) -> str:
    """The metadata the app needs (CB-13): id, engines, preset and URL of every list, when the bundled copy was
    downloaded, the language packs, and the trusted ids."""
    entries = []
    for e in lists:
        if e.get("local"):
            continue
        entries.append({k: e[k] for k in ("id", "engine", "preset", "packs", "url") if k in e})
        if e["preset"] == "standard":
            entries[-1]["bundledAt"] = e.get("fetched")
    trusted = [e["id"] for e in lists if e.get("trusted")]
    return json.dumps({"lists": entries, "packs": load_packs(), "trusted": trusted}, indent=2, ensure_ascii=False) + "\n"


def is_time(text) -> bool:
    try:
        return datetime.strptime(text or "", TIME_FORMAT).strftime(TIME_FORMAT) == text
    except ValueError:
        return False


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def asset_paths(entry: dict):
    # Only the Standard preset ships in the APK; Strict lists are downloaded at runtime when the
    # user picks Strict (CB-13), so they stay in tools/filterlists only.
    if entry["preset"] != "standard":
        return
    for engine in entry["engine"]:
        yield ASSETS / entry["preset"] / engine / f"{entry['id']}.txt"


def update(offline: bool = False) -> int:
    lists = load_manifest()
    for entry in lists:
        if offline or entry.get("local"):
            continue
        print(f"fetching {entry['id']} <- {entry['url']}")
        started = datetime.now(timezone.utc).strftime(TIME_FORMAT)
        text = preprocess(fetch(entry["url"]), entry["url"])
        head = text.lstrip()[:200]
        if "<html" in head.lower() or "<!doctype" in head.lower() or len(text) < 1000:
            print(f"  {entry['id']}: response does not look like a filter list")
            return 1
        if not is_stored(entry):
            continue
        (LISTS_DIR / f"{entry['id']}.txt").write_text(text, encoding="utf-8")
        entry["fetched"] = started
    shutil.rmtree(ASSETS, ignore_errors=True)
    for entry in filter(is_stored, lists):
        source = LISTS_DIR / f"{entry['id']}.txt"
        entry["sha256"] = sha256(source)
        for target in asset_paths(entry):
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, target)
    save_manifest(lists)
    CATALOG.parent.mkdir(parents=True, exist_ok=True)
    CATALOG.write_text(catalog_text(lists), encoding="utf-8")
    return 0


def app_size_cap() -> int:
    """The runtime updater's per-list cap, read from its `const val MAX_BYTES = a * b * c`."""
    match = re.search(r"const val MAX_BYTES = (\d+(?: \* \d+)*)\s*$", UPDATER.read_text(encoding="utf-8"), re.M)
    if not match:
        raise ValueError(f"MAX_BYTES not found in {UPDATER.relative_to(ROOT)}")
    return math.prod(int(factor) for factor in match.group(1).split("*"))


def check() -> int:
    errors = []
    expected_assets = set()
    # Half the cap: the app also caps the raw download, which is larger than the stored text.
    size_limit = app_size_cap() // 2
    packs = {pack["id"] for pack in load_packs()}
    used = {pack for entry in load_manifest() for pack in entry.get("packs", [])}
    if packs != used:
        errors.append(f"packs without a list, or lists of an unknown pack: {sorted(packs ^ used)}")
    for entry in load_manifest():
        if (entry["preset"] == "language") != bool(entry.get("packs")):
            errors.append(f"{entry['id']}: \"packs\" goes with the preset \"language\"")
        if not entry.get("local") and not entry["url"].startswith("https://"):
            errors.append(f"{entry['id']}: url is not HTTPS")
        if not is_stored(entry):
            continue
        source = LISTS_DIR / f"{entry['id']}.txt"
        if not source.exists():
            errors.append(f"missing tools/filterlists/{source.name}")
            continue
        if sha256(source) != entry.get("sha256"):
            errors.append(f"{source.name}: sha256 differs from lists.json")
        if source.stat().st_size > size_limit:
            errors.append(
                f"{source.name}: {source.stat().st_size} bytes, over half of the app's per-list cap "
                f"({size_limit}); raise MAX_BYTES in {UPDATER.name}"
            )
        if not entry.get("local") and not is_time(entry.get("fetched")):
            errors.append(f"{entry['id']}: \"fetched\" is not a time like 2026-01-31T12:00:00Z")
        if entry.get("trusted") and not (entry.get("local") or entry["url"].startswith(TRUSTED_URL)):
            errors.append(f"{entry['id']}: only a local list or one from {TRUSTED_URL} may be trusted")
        for target in asset_paths(entry):
            expected_assets.add(target)
            if not target.exists() or target.read_bytes() != source.read_bytes():
                errors.append(f"{target.relative_to(ROOT)} does not match {source.name}")
    if not CATALOG.exists() or CATALOG.read_text(encoding="utf-8") != catalog_text(load_manifest()):
        errors.append(f"{CATALOG.relative_to(ROOT)} does not match lists.json")
    for existing in ASSETS.rglob("*.txt"):
        if existing not in expected_assets:
            errors.append(f"{existing.relative_to(ROOT)} is not listed in lists.json")
    for error in errors:
        print(error)
    if errors:
        print("run tools/update_filterlists.py")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(check() if "--check" in sys.argv else update(offline="--offline" in sys.argv))
