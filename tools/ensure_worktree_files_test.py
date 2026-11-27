#!/usr/bin/env python3
"""Tests for tools/ensure_worktree_files.sh (PRO-215).

Runs the sourced ensure_worktree_files function against temp directories, passing the main
checkout explicitly so the real git repository is never touched.
Run: python3 tools/ensure_worktree_files_test.py
"""
import os
import pathlib
import subprocess
import tempfile
import unittest

SCRIPT = pathlib.Path(__file__).resolve().parent / "ensure_worktree_files.sh"


def run_ensure(root: pathlib.Path, main_root: pathlib.Path) -> subprocess.CompletedProcess:
    # Source the script (its direct-run block is skipped because $0 differs) and call the function.
    cmd = f'source "$1"; ensure_worktree_files "$2" "$3"'
    return subprocess.run(
        ["bash", "-c", cmd, "bash", str(SCRIPT), str(root), str(main_root)],
        capture_output=True,
        text=True,
    )


class EnsureWorktreeFilesTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        base = pathlib.Path(self._tmp.name)
        self.main = base / "main"
        self.wt = base / "worktree"
        self.main.mkdir()
        self.wt.mkdir()

    def tearDown(self):
        self._tmp.cleanup()

    def test_copies_both_when_main_has_both(self):
        (self.main / "local.properties").write_text("sdk.dir=/x\n")
        (self.main / "TASKS.md").write_text("# tasks\n")
        result = run_ensure(self.wt, self.main)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue((self.wt / "local.properties").exists())
        self.assertTrue((self.wt / "TASKS.md").exists())

    def test_missing_tasks_md_is_skipped_silently(self):
        # PRO-215: a main checkout without TASKS.md must not fail (verify.sh runs this under set -e).
        (self.main / "local.properties").write_text("sdk.dir=/x\n")
        result = run_ensure(self.wt, self.main)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue((self.wt / "local.properties").exists())
        self.assertFalse((self.wt / "TASKS.md").exists())
        self.assertEqual(result.stderr, "")
        self.assertNotIn("TASKS.md", result.stdout)

    def test_missing_local_properties_fails(self):
        (self.main / "TASKS.md").write_text("# tasks\n")
        result = run_ensure(self.wt, self.main)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("local.properties is missing", result.stderr)
        self.assertTrue((self.wt / "TASKS.md").exists())

    def test_existing_files_are_not_overwritten(self):
        (self.main / "local.properties").write_text("main\n")
        (self.wt / "local.properties").write_text("worktree\n")
        result = run_ensure(self.wt, self.main)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual((self.wt / "local.properties").read_text(), "worktree\n")

    def test_same_root_never_copies_onto_itself(self):
        (self.wt / "local.properties").write_text("sdk.dir=/x\n")
        result = run_ensure(self.wt, self.wt)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertFalse((self.wt / "TASKS.md").exists())


if __name__ == "__main__":
    unittest.main()
