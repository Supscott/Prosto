#!/usr/bin/env python3
"""Self-tests for the TASKS.md rule in invariants_repo.py (run by check_invariants.py)."""

import tempfile
import unittest
from pathlib import Path
from unittest import mock

import invariants_repo


class TasksFileSizeTest(unittest.TestCase):
    def run_rule_on(self, text=None):
        """Runs the rule with TASKS_FILE pointing at a temp file holding `text` (None = no file)."""
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "TASKS.md"
            if text is not None:
                path.write_text(text, encoding="utf-8")
            with mock.patch.object(invariants_repo, "TASKS_FILE", path):
                return invariants_repo.check_tasks_file_size()

    def test_missing_file_is_skipped_in_clean_checkout(self):
        self.assertEqual(self.run_rule_on(None), [])

    def test_short_file_passes(self):
        self.assertEqual(self.run_rule_on("- task\n" * 3), [])

    def test_file_over_limit_fails(self):
        errors = self.run_rule_on("- task\n" * (invariants_repo.MAX_TASKS_LINES + 1))
        self.assertEqual(len(errors), 1)
        self.assertIn("over", errors[0])


if __name__ == "__main__":
    unittest.main()
