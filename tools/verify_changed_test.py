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
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
VERIFY = ROOT / "tools/verify.sh"

# Stub for changed_paths: prints the paths given on the command line (bash 3.2 safe: no set -u).
STUB = 'PATHS=("$@")\nchanged_paths() { printf "%s\\n" ${PATHS[@]+"${PATHS[@]}"}; }\n'


def dry_run(*extra):
    result = subprocess.run(
        ["bash", str(VERIFY), "--changed", "--dry-run", *extra],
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

    def test_ui_adds_the_ui_classes_in_either_order(self):
        # PRO-364: "--changed --ui" used to run only the UI set.
        expected = "ui: BottomBarPreviewTest, DockRefinementsTest, TabContextMenuTest"
        self.assertIn(expected, dry_run("--ui"))
        result = subprocess.run(
            ["bash", str(VERIFY), "--ui", "--changed", "--dry-run"],
            cwd=ROOT, capture_output=True, text=True, check=True,
        )
        self.assertIn(expected, result.stdout.splitlines())
        self.assertNotIn(expected, dry_run())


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


GIT = ["git", "-c", "user.name=test", "-c", "user.email=test@example.com", "-c", "commit.gpgsign=false"]


def git(repo, *args):
    return subprocess.run(GIT + list(args), cwd=repo, capture_output=True, text=True, check=True)


def commit_file(repo, path, text, message):
    target = repo / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text)
    git(repo, "add", "-A")
    git(repo, "commit", "-q", "-m", message)


def verify(repo, *args):
    return subprocess.run(
        ["bash", str(repo / "tools/verify.sh"), *args],
        cwd=repo, capture_output=True, text=True,
    )


class VerifyChangedBaseTest(unittest.TestCase):
    """--base selection in a temporary repo: main has two commits, the second adds a test and a
    Kotlin source file, so HEAD~1 selects both and HEAD selects nothing."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        repo = pathlib.Path(self.tmp.name)
        self.repo = repo
        git(repo, "init", "-q")
        git(repo, "symbolic-ref", "HEAD", "refs/heads/main")
        (repo / "tools").mkdir()
        for name in ("verify.sh", "related_tests.py"):
            shutil.copy(ROOT / "tools" / name, repo / "tools" / name)
        commit_file(repo, "app/src/test/java/com/jestk/browser/OldTest.kt", "class OldTest\n", "old")
        commit_file(repo, "app/src/main/java/com/jestk/browser/Foo.kt", "class Foo\n", "source")
        commit_file(repo, "app/src/test/java/com/jestk/browser/NewTest.kt", "class NewTest\n", "new test")

    def tearDown(self):
        self.tmp.cleanup()

    def test_base_selects_the_commits_after_it(self):
        result = verify(self.repo, "--changed", "--dry-run", "--base", "HEAD~2")
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = result.stdout.splitlines()
        self.assertIn("--tests com.jestk.browser.NewTest", lines)
        self.assertIn("lint: would run (Kotlin changed)", lines)

    def test_base_after_the_flags_works_too(self):
        result = verify(self.repo, "--changed", "--base", "HEAD~1", "--dry-run")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("--tests com.jestk.browser.NewTest", result.stdout.splitlines())

    def test_base_head_selects_nothing(self):
        result = verify(self.repo, "--changed", "--dry-run", "--base", "HEAD")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("(no changed test classes", result.stdout)
        self.assertIn("lint: skipped", result.stdout)

    def test_unknown_base_exits_1_before_any_test(self):
        result = verify(self.repo, "--changed", "--dry-run", "--base", "nosuchrev")
        self.assertEqual(result.returncode, 1)
        self.assertIn("nosuchrev", result.stderr)
        self.assertEqual(result.stdout, "")

    def test_clean_main_without_base_warns(self):
        result = verify(self.repo, "--changed", "--dry-run")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("--base ORIG_HEAD", result.stderr)

    def test_branch_without_base_does_not_warn(self):
        git(self.repo, "checkout", "-q", "-b", "feature")
        commit_file(self.repo, "app/src/test/java/com/jestk/browser/BranchTest.kt", "class BranchTest\n", "branch")
        result = verify(self.repo, "--changed", "--dry-run")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertNotIn("--base ORIG_HEAD", result.stderr)
        self.assertIn("--tests com.jestk.browser.BranchTest", result.stdout.splitlines())


if __name__ == "__main__":
    unittest.main()
