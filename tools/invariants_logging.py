"""Logging invariant: no log line writes a URL or a search query in full (PRO-431)."""

import re

from invariants_common import MAIN_DIR, ROOT

LOG_CALL = re.compile(r"\bLog\.(?:v|d|i|w|e|wtf)\(")
# A value written into the message: "$name", "${name...", `+ name` or a bare argument.
LOGGED_NAME = re.compile(
    r"(?:\$\{?\s*|\+\s*|,\s*(?=[\w.]+\s*[,)]))([A-Za-z_][\w.]*)"
)
RAW_NAME = re.compile(r"(?:url|uri|query)$", re.IGNORECASE)


def _call_text(source, start):
    """The call from [start] to its closing parenthesis."""
    depth = 0
    for index in range(source.index("(", start), len(source)):
        if source[index] == "(":
            depth += 1
        elif source[index] == ")":
            depth -= 1
            if depth == 0:
                return source[start:index + 1]
    return source[start:]


def raw_urls_in_log_calls(source):
    """(line, name) for each URL-named value a log call writes as it is."""
    found = []
    for match in LOG_CALL.finditer(source):
        for value in LOGGED_NAME.finditer(_call_text(source, match.start())):
            if RAW_NAME.search(value.group(1)):
                found.append((source.count("\n", 0, match.start()) + 1, value.group(1)))
    return found


def check_no_raw_urls_in_logs():
    errors = []
    for file in (MAIN_DIR / "java").rglob("*.kt"):
        for line, name in raw_urls_in_log_calls(file.read_text(encoding="utf-8")):
            errors.append(
                f"{file.relative_to(ROOT)}:{line}: log call writes '{name}' in full; "
                f"wrap it in UrlForLog.redact() (a query: log its length)"
            )
    return errors
