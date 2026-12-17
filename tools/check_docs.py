#!/usr/bin/env python3
"""Docs consistency gate (T-11): the maintained docs must agree with the code.

Checks, all against the working tree:
1. Room schema version quoted in ARCHITECTURE's diagram/"implements" lines
   equals MeuCoachDatabase.VERSION.
2. "motor atual grava weekly-plan-vN" in ARCHITECTURE/DATA_MODEL equals
   WeeklyPlanGenerator.ENGINE_VERSION.
3. The DATA_MODEL ER diagram has no removed COACH_MESSAGE/COACH_SUMMARY
   entities and does show CHAT_TURNS (Room v21, ADR 0055).
4. The @Test total in TESTING.md equals a fresh count over the canonical
   unit-test scope (app/src/test + core/*/src/test + infra/coach-proxy/src/test).
5. Local Markdown links in top-level docs/ and README.md resolve to files.

Exit 1 with one line per failure. Stdlib only; run from anywhere.
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FAILURES = []


def fail(message: str) -> None:
    FAILURES.append(message)


def read(relative: str) -> str:
    return (ROOT / relative).read_text(encoding="utf-8")


def schema_version() -> int:
    text = read("core/data/src/main/kotlin/com/meucoach/core/data/db/MeuCoachDatabase.kt")
    match = re.search(r"const val VERSION = (\d+)", text)
    assert match, "MeuCoachDatabase.VERSION not found"
    return int(match.group(1))


def weekly_engine() -> str:
    text = read(
        "core/domain/src/main/kotlin/com/meucoach/core/domain/prescription/WeeklyPlanGenerator.kt"
    )
    match = re.search(r'ENGINE_VERSION = "(weekly-plan-v\d+)"', text)
    assert match, "WeeklyPlanGenerator.ENGINE_VERSION not found"
    return match.group(1)


def check_schema_and_engine() -> None:
    version = schema_version()
    architecture = read("docs/ARCHITECTURE.md")
    for pattern in (r"Room v(\d+) / SQLite", r"MeuCoachDatabase` v(\d+)"):
        for found in re.findall(pattern, architecture):
            if int(found) != version:
                fail(f"ARCHITECTURE.md quotes Room v{found}, code is v{version} ({pattern})")
    engine = weekly_engine()
    for doc in ("docs/ARCHITECTURE.md", "docs/DATA_MODEL.md"):
        for found in re.findall(r"motor atual grava `(weekly-plan-v\d+)`", read(doc)):
            if found != engine:
                fail(f"{doc} says the engine writes {found}, code is {engine}")


def check_er_diagram() -> None:
    text = read("docs/DATA_MODEL.md")
    blocks = re.findall(r"```(?:mermaid)?\n(.*?)```", text, re.S)
    diagram = next((b for b in blocks if "erDiagram" in b), None)
    if diagram is None:
        fail("DATA_MODEL.md has no erDiagram block")
        return
    for removed in ("COACH_MESSAGE", "COACH_SUMMARY"):
        if removed in diagram:
            fail(f"DATA_MODEL.md ER diagram still lists removed table {removed} (Room v21)")
    if "CHAT_TURNS" not in diagram:
        fail("DATA_MODEL.md ER diagram is missing CHAT_TURNS")


def count_tests() -> int:
    total = 0
    for scope in (
        "app/src/test",
        "core/model/src/test",
        "core/domain/src/test",
        "core/data/src/test",
        "core/coach-contract/src/test",
        "infra/coach-proxy/src/test",
    ):
        for path in (ROOT / scope).rglob("*.kt"):
            total += path.read_text(encoding="utf-8", errors="ignore").count("@Test")
    return total


def check_test_total() -> None:
    total = count_tests()
    text = read("docs/TESTING.md")
    pt_br = f"{total:,}".replace(",", ".")
    if str(total) not in text and pt_br not in text:
        fail(f"TESTING.md does not state the current @Test total ({total})")


def check_links() -> None:
    docs = [ROOT / "README.md", *sorted((ROOT / "docs").glob("*.md"))]
    for doc in docs:
        for target in re.findall(r"\[[^\]]*\]\(([^)\s]+)\)", doc.read_text(encoding="utf-8")):
            if target.startswith(("http://", "https://", "mailto:", "#")):
                continue
            target = target.split("#", 1)[0].strip("<>")
            if not target:
                continue
            if not (doc.parent / target).exists():
                fail(f"{doc.relative_to(ROOT)}: broken local link -> {target}")


def main() -> int:
    check_schema_and_engine()
    check_er_diagram()
    check_test_total()
    check_links()
    if FAILURES:
        print("docs consistency: FAILED")
        for failure in FAILURES:
            print(f" - {failure}")
        return 1
    print(
        f"docs consistency: OK (Room v{schema_version()}, {weekly_engine()}, "
        f"{count_tests()} @Test, links resolved)"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
