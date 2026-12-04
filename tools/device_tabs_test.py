#!/usr/bin/env python3
"""Tests for tools/device_tabs.py (device.sh tabs, PRO-394): a sample tab table and a sample CDP page list.

Run: python3 -m unittest discover -s tools -p 'device_tabs_test.py'
"""

import sqlite3
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "device_tabs.py"
sys.path.insert(0, str(SCRIPT.parent))

import device_tabs  # noqa: E402

TABS = [
    ("tab-a", "https://example.com/", 0),
    ("tab-b", "https://example.com/", 0),
    ("tab-w", "https://en.wikipedia.org/wiki/Android_(operating_system)", 1),
]
PAGES = (
    "visible https://en.wikipedia.org/wiki/Android_(operating_system)\n"
    "hidden  https://example.com/\n"
    "hidden  https://example.com/\n"
    "hidden  https://example.com/\n"
)


def make_db(path, rows):
    con = sqlite3.connect(path)
    con.execute("CREATE TABLE tabs (id TEXT PRIMARY KEY NOT NULL, url TEXT NOT NULL, isActive INTEGER NOT NULL)")
    con.executemany("INSERT INTO tabs VALUES (?, ?, ?)", rows)
    con.commit()
    con.close()


class DescribeTest(unittest.TestCase):
    def test_duplicate_urls_are_ambiguous_and_the_wikipedia_tab_is_visible(self):
        lines = device_tabs.describe(TABS, device_tabs.read_pages(PAGES))
        self.assertEqual(
            lines,
            [
                "tab-a - ambiguous https://example.com/",
                "tab-b - ambiguous https://example.com/",
                "tab-w active visible https://en.wikipedia.org/wiki/Android_(operating_system)",
            ],
        )

    def test_hidden_single_page_and_no_page(self):
        tabs = [("t1", "https://a.org/", 1), ("t2", "https://b.org/", 0)]
        pages = device_tabs.read_pages("hidden  https://a.org/\n")
        self.assertEqual(
            device_tabs.describe(tabs, pages),
            ["t1 active hidden https://a.org/", "t2 - no-page https://b.org/"],
        )

    def test_two_pages_with_one_url_are_ambiguous(self):
        tabs = [("t1", "https://a.org/", 0)]
        pages = device_tabs.read_pages("visible https://a.org/\nhidden  https://a.org/\n")
        self.assertEqual(device_tabs.describe(tabs, pages), ["t1 - ambiguous https://a.org/"])

    def test_page_lines_without_a_url_and_other_text_are_ignored(self):
        pages = device_tabs.read_pages("NOTE: no install recorded\nhidden  \nvisible https://a.org/\n")
        self.assertEqual(pages, [("visible", "https://a.org/")])


class CliTest(unittest.TestCase):
    def test_reads_the_database_copy_and_prints_one_line_per_tab(self):
        with tempfile.TemporaryDirectory() as folder:
            db = Path(folder) / "jestk_browser.db"
            make_db(db, TABS)
            done = subprocess.run(
                [sys.executable, str(SCRIPT), str(db)], input=PAGES, capture_output=True, text=True,
            )
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertEqual(len(done.stdout.splitlines()), 3)
        self.assertTrue(done.stdout.splitlines()[0].endswith("ambiguous https://example.com/"))

    def test_missing_table_exits_1_with_one_line(self):
        with tempfile.TemporaryDirectory() as folder:
            db = Path(folder) / "empty.db"
            sqlite3.connect(db).close()
            done = subprocess.run(
                [sys.executable, str(SCRIPT), str(db)], input=PAGES, capture_output=True, text=True,
            )
        self.assertEqual(done.returncode, 1)
        self.assertTrue(done.stderr.startswith("tabs: cannot read the tab table"))


if __name__ == "__main__":
    unittest.main()
