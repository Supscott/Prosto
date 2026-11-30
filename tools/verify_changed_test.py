#!/usr/bin/env python3
"""`tools/verify.sh --changed --dry-run` prints the final class list it would run (PRO-193).

The "related tests:" notes on stderr count hits per source file, with overlaps and a truncated
name list, so the count and names of the classes that actually run come from the final
`classes (N): A, B` line. This checks that line against the `--tests <fqcn>` pairs above it.

`changed_lint_reason` (PRO-268) decides whether --changed runs Android Lint. Its text is taken
out of verify.sh and run in bash with a stub `changed_paths`, so the cases do not depend on the
files changed in the working tree and need no Gradle.
"""
import pathlib
import subprocess
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
VERIFY = ROOT / "tools/verify.sh"

# Stub for changed_paths: prints the paths given on the command line (bash 3.2 safe: no set -u).
STUB = 'PATHS=("$@")\nchanged_paths() { printf "%s\\n" ${PATHS[@]+"${PATHS[@]}"}; }\n'


def dry_run():
    result = subprocess.run(
        ["bash", str(VERIFY), "--changed", "--dry-run"],
        cwd=ROOT, capture_output=True, text=True, check=True,
    )
    return result.stdout.splitlines()


def lint_reason(paths):
    """The reason changed_lint_reason prints for the given changed paths ("" when none)."""
    body = subprocess.run(
        ["sed", "-n", "/^changed_lint_reason()/,/^}/p", str(VERIFY)],
        capture_output=True, text=True, check=True,
    ).stdout
    assert body.strip(), "changed_lint_reason not found in verify.sh"
    script = STUB + body + "\nchanged_lint_reason\n"
    result = subprocess.run(
        ["bash", "-c", script, "bash"] + list(paths),
        cwd=ROOT, capture_output=True, text=True, check=True,
    )
    return result.stdout.strip()


class VerifyChangedClassListTest(unittest.TestCase):
    def test_class_line_matches_the_tests_pairs(self):
        lines = dry_run()
        pairs = [line for line in lines if line.startswith("--tests ")]
        class_lines = [line for line in lines if line.startswith("classes (")]
        if not pairs:
            self.assertEqual(class_lines, [], "no classes to run, so no class line")
            return
        self.assertEqual(len(class_lines), 1, lines)
        header, names = class_lines[0].split(": ", 1)
        self.assertEqual(header, f"classes ({len(pairs)})")
        expected = [pair.split(" ", 1)[1].rsplit(".", 1)[1] for pair in pairs]
        self.assertEqual(names.split(", "), expected)

    def test_dry_run_has_a_lint_line(self):
        lint_lines = [line for line in dry_run() if line.startswith("lint: ")]
        self.assertEqual(len(lint_lines), 1, lint_lines)
        self.assertRegex(lint_lines[0], r"^lint: (skipped|would run \(.+\))$")


class VerifyChangedLintReasonTest(unittest.TestCase):
    def test_kotlin_under_app_src_runs_lint(self):
        cases = [
            "app/src/main/java/com/jestk/browser/ui/Foo.kt",
            "app/src/test/java/com/jestk/browser/ui/FooTest.kt",
            "app/src/androidTest/java/com/jestk/browser/FooTest.kt",
        ]
        for path in cases:
            with self.subTest(path=path):
                self.assertEqual(lint_reason([path]), "Kotlin changed")

    def test_existing_reasons_still_apply(self):
        cases = {
            "app/src/main/AndroidManifest.xml": "manifest changed",
            "app/src/main/res/values/strings.xml": "resources changed",
            "app/build.gradle.kts": "build files changed",
            "gradle/libs.versions.toml": "build files changed",
            "app/lint.xml": "lint config changed",
        }
        for path, reason in cases.items():
            with self.subTest(path=path):
                self.assertEqual(lint_reason([path]), reason)

    def test_docs_tools_and_assets_skip_lint(self):
        cases = [
            ["app/src/main/assets/scripts/x.js"],
            ["docs/specs/notes.md", "tools/verify.sh", "AGENTS.md"],
            ["tools/some_tool.kt"],
            [],
        ]
        for paths in cases:
            with self.subTest(paths=paths):
                self.assertEqual(lint_reason(paths), "")

    def test_first_matching_path_gives_the_reason(self):
        self.assertEqual(
            lint_reason(["app/src/main/assets/scripts/x.js", "app/src/main/java/A.kt"]),
            "Kotlin changed",
        )


if __name__ == "__main__":
    unittest.main()
