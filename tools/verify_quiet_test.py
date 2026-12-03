#!/usr/bin/env python3
"""`quiet_unless_failed` in tools/verify.sh (PRO-288): the Gradle runs of the tests and Lint go
through it, so a passing run prints nothing and a failing run prints its last 40 lines.

The function text is taken out of verify.sh with sed and run in bash, so these cases need no
Gradle. Each script runs under `set -euo pipefail`, as verify.sh does.
"""
import pathlib
import subprocess
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
VERIFY = ROOT / "tools/verify.sh"
HELPER = ROOT / "tools/quiet_unless_failed.sh"


def function_text():
    body = subprocess.run(
        ["sed", "-n", "/^quiet_unless_failed()/,/^}/p", str(HELPER)],
        capture_output=True, text=True, check=True,
    ).stdout
    assert body.strip(), "quiet_unless_failed not found in tools/quiet_unless_failed.sh"
    return body


def run_script(caller_lines):
    """Runs the function, then the caller lines, in a strict bash script."""
    script = "set -euo pipefail\n" + function_text() + "\n".join(caller_lines) + "\n"
    return subprocess.run(["bash", "-c", script], cwd=ROOT, capture_output=True, text=True)


NOISY = "for i in $(seq 1 60); do echo line$i; done; echo boom >&2; exit {code}"


class QuietUnlessFailedTest(unittest.TestCase):
    def test_passing_command_prints_nothing_and_returns_zero(self):
        result = run_script([
            "quiet_unless_failed sh -c '" + NOISY.format(code=0) + "'",
            "echo after",
        ])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout, "after\n")
        self.assertEqual(result.stderr, "")

    def test_failing_command_prints_last_40_lines_of_stdout_and_stderr(self):
        result = run_script([
            "quiet_unless_failed sh -c '" + NOISY.format(code=4) + "' || rc=$?",
            'echo "rc=$rc"',
        ])
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = result.stdout.splitlines()
        self.assertEqual(lines[-1], "rc=4")
        printed = lines[:-1]
        self.assertEqual(len(printed), 40)
        self.assertEqual(printed[0], "line22")
        self.assertEqual(printed[-1], "boom")

    def test_failing_command_stops_set_e_script_with_its_own_code(self):
        result = run_script([
            "quiet_unless_failed sh -c 'echo nope; exit 7'",
            "echo after",
        ])
        self.assertEqual(result.returncode, 7)
        self.assertEqual(result.stdout, "nope\n")

    def test_verify_sh_sends_tests_and_lint_through_the_helper(self):
        text = VERIFY.read_text()
        self.assertIn("quiet_unless_failed run_with_timeout ./gradlew -q testDebugUnitTest", text)
        self.assertIn("quiet_unless_failed run_with_timeout ./gradlew -q :app:lintDebug", text)
        self.assertNotIn("2>&1 | tail -40", text)


if __name__ == "__main__":
    unittest.main()
