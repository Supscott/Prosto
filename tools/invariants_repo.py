"""Repository-hygiene invariants: no local home paths in tracked files, and executable tracked scripts."""

import os
import subprocess

from invariants_common import ROOT


def check_no_local_home_paths():
    """The repo is public: no tracked file (binaries included) may carry a macOS home path.

    Use repo-relative paths, or derive the main checkout from `git rev-parse --git-common-dir`.
    Native libraries are built with --remap-path-prefix (tools/build_native.sh).
    """
    pattern = "/" + "Users/[^/[:space:]]+/"
    result = subprocess.run(
        ["git", "grep", "-l", "-E", pattern],
        cwd=ROOT, capture_output=True, text=True,
    )
    return [
        f"{path}: contains a local home path ({pattern}); use a repo-relative path"
        for path in result.stdout.splitlines()
    ]


def check_script_modes():
    """Every tools/**/*.sh with a shebang must be executable.

    Tracked scripts are checked by their index mode (`git ls-files -s`), so a missing
    `git update-index --chmod=+x` shows up even when the working copy is executable.
    New scripts not yet staged are checked by their file mode, so the check fails
    before the commit rather than after it (PRO-318).
    """
    result = subprocess.run(
        ["git", "ls-files", "-s", "--", "tools"],
        cwd=ROOT, capture_output=True, text=True,
    )
    errors = []
    untracked = subprocess.run(
        ["git", "ls-files", "--others", "--exclude-standard", "--", "tools"],
        cwd=ROOT, capture_output=True, text=True,
    )
    for rel in untracked.stdout.splitlines():
        path = ROOT / rel
        if not rel.endswith(".sh") or not path.is_file():
            continue
        with open(path, "rb") as handle:
            if not handle.readline().startswith(b"#!"):
                continue
        if not os.access(path, os.X_OK):
            errors.append(f"{rel}: has a shebang but is not executable; run chmod +x before git add")
    for line in result.stdout.splitlines():
        # Format: "<mode> <object> <stage>\t<path>"
        meta, _, rel = line.partition("\t")
        mode = meta.split()[0] if meta else ""
        # A tracked script deleted in the working tree has no first line to read.
        if not rel.endswith(".sh") or not (ROOT / rel).is_file():
            continue
        with open(ROOT / rel, "rb") as handle:
            first_line = handle.readline()
        if not first_line.startswith(b"#!"):
            continue
        if mode != "100755":
            errors.append(f"{rel}: has a shebang but index mode is {mode}; run chmod +x and git update-index --chmod=+x")
    return errors
