#!/usr/bin/env python3
"""Keeps Kotlin source files from growing past the size limit.

New files must stay within MAX_LINES. Files that were already larger are listed in
file_size_baseline.json with their size at the time; they may shrink but never grow. After
splitting a large file, run `python3 tools/file_size_ratchet.py --update` to lower its entry
(the update never raises a limit and drops files that fit again). Without arguments `--update`
touches only the files changed vs main (plus the working tree); `--update FILE...` only the named
files; `--update --all` every entry.

Scope: the Kotlin sources under app/src/main, plus the Python tools directly under tools/ and
under tools/hooks/ (tools/*.py is not recursive on purpose: fixtures and filter lists stay out).

Import lines do not count: Kotlin `import` and `package` lines, and top-level Python `import` and
`from ... import` lines, are skipped, so a new import never trips the limit.
"""

import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE_DIR = ROOT / "app" / "src" / "main"
TOOLS_DIR = ROOT / "tools"
BASELINE = Path(__file__).resolve().parent / "file_size_baseline.json"
MAX_LINES = 500
PY_IMPORT = re.compile(r"^(import\s+\S|from\s+\S+\s+import\s)")


def _sources():
    return (
        sorted(SOURCE_DIR.rglob("*.kt"))
        + sorted(TOOLS_DIR.glob("*.py"))
        + sorted((TOOLS_DIR / "hooks").glob("*.py"))
    )


def counted_lines(text, suffix):
    """Number of lines that count toward the limit: everything except import and package lines."""
    count = 0
    for line in text.splitlines():
        if suffix == ".py":
            if PY_IMPORT.match(line):
                continue
        elif line.startswith("import ") or line.startswith("package "):
            continue
        count += 1
    return count


def _line_counts():
    return {
        str(file.relative_to(ROOT)): counted_lines(file.read_text(encoding="utf-8"), file.suffix)
        for file in _sources()
    }


def _load_baseline():
    return json.loads(BASELINE.read_text(encoding="utf-8")) if BASELINE.exists() else {}


def check_file_sizes():
    baseline = _load_baseline()
    errors = []
    for path, lines in _line_counts().items():
        limit = max(baseline.get(path, 0), MAX_LINES)
        if lines > limit:
            if path in baseline:
                errors.append(
                    f"{path}: {lines} lines, grew past its baseline of {limit}. Move the new code "
                    f"into a separate file instead of growing this one."
                )
            else:
                errors.append(f"{path}: {lines} lines, over the {MAX_LINES}-line limit for source files.")
    return errors


def changed_files():
    """Repo-relative paths changed vs main: the branch commits, the working tree and untracked files."""
    commands = [
        ["git", "diff", "--name-only", "main...HEAD"],
        ["git", "diff", "--name-only", "HEAD"],
        ["git", "ls-files", "--others", "--exclude-standard"],
    ]
    paths = set()
    for command in commands:
        result = subprocess.run(command, cwd=ROOT, capture_output=True, text=True, check=True)
        paths.update(line.strip() for line in result.stdout.splitlines() if line.strip())
    return paths


def update_baseline(only=None):
    """Lowers baseline entries to current sizes; never raises one and never adds a file.

    `only` limits the update to those repo-relative paths; None updates every entry. Entries
    outside `only` keep their value.
    """
    counts = _line_counts()
    old = _load_baseline()
    new = dict(old)
    for path, limit in old.items():
        if only is not None and path not in only:
            continue
        if path in counts and counts[path] > MAX_LINES:
            new[path] = min(limit, counts[path])
        else:
            del new[path]
    BASELINE.write_text(json.dumps(new, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    for path in sorted(set(old) - set(new)):
        print(f"  dropped {path} (fits the limit now or was removed)")
    for path in sorted(new):
        if new[path] < old[path]:
            print(f"  lowered {path}: {old[path]} -> {new[path]}")


def _named_paths(args):
    """Repo-relative paths for the file arguments of --update (relative to the cwd or the repo)."""
    paths = set()
    for arg in args:
        resolved = (Path.cwd() / arg).resolve()
        try:
            paths.add(str(resolved.relative_to(ROOT)))
        except ValueError:
            sys.exit(f"ERROR: {arg} is outside the repository")
    return paths


if __name__ == "__main__":
    if "--update" in sys.argv:
        # --update: only the files changed vs main (and in the working tree).
        # --update FILE...: only the named files. --update --all: every baseline entry (the old way).
        args = [arg for arg in sys.argv[1:] if arg != "--update"]
        if "--all" in args:
            update_baseline()
        elif args:
            update_baseline(_named_paths(args))
        else:
            update_baseline(changed_files())
        sys.exit(0)
    problems = check_file_sizes()
    for problem in problems:
        print(f"FAIL: {problem}")
    sys.exit(1 if problems else 0)
