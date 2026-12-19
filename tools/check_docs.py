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
6. Every DOI in SPORTS_SCIENCE.md §13 has offline metadata in
   tools/evidence_metadata.json (DOI -> title/year) and the printed reference
   carries that title and year. No network access.

Exit 1 with one line per failure. Stdlib only; run from anywhere.
"""

import html
import json
import re
import sys
import unicodedata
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


def normalize_title(text: str) -> str:
    text = html.unescape(re.sub(r"<[^>]+>", "", text)).replace("\u00a0", " ")
    text = unicodedata.normalize("NFKD", text)
    return " ".join(re.findall(r"[a-z0-9]+", text.lower()))


def contains_title(reference: str, title: str) -> bool:
    expected = normalize_title(title).split()
    printed = normalize_title(reference).split()
    if not expected:
        return False
    return any(
        printed[index : index + len(expected)] == expected
        for index in range(len(printed) - len(expected) + 1)
    )


def check_evidence_metadata() -> int:
    text = read("docs/SPORTS_SCIENCE.md")
    section = text.split("## 13. Registro de evidências", 1)[1].split("## 14.", 1)[0]
    rows = []
    for line in section.splitlines():
        if not line.startswith("| `EV-"):
            continue
        cells = [cell.strip() for cell in line.split("|")]
        if len(cells) < 3:
            continue
        evidence_id = cells[1].strip("`")
        reference = cells[2]
        doi_match = re.search(r"doi:\s*([^\s|]+)", reference)
        doi = doi_match.group(1).rstrip(".,;") if doi_match else None
        rows.append((evidence_id, reference, doi))

    try:
        fixture = json.loads(read("tools/evidence_metadata.json"))
    except (OSError, json.JSONDecodeError) as error:
        fail(f"tools/evidence_metadata.json: cannot read fixture ({error})")
        return 0
    entries = fixture.get("entries")
    if not isinstance(entries, dict):
        fail("tools/evidence_metadata.json: missing 'entries' object")
        return 0
    by_doi = {str(doi).lower(): (doi, entry) for doi, entry in entries.items()}

    seen = set()
    checked = 0
    for evidence_id, reference, doi in rows:
        if doi is None:
            continue
        checked += 1
        found = by_doi.get(doi.lower())
        if found is None:
            fail(
                f"SPORTS_SCIENCE.md §13 {evidence_id}: DOI {doi} is missing from "
                "tools/evidence_metadata.json"
            )
            continue
        canonical_doi, entry = found
        seen.add(canonical_doi.lower())
        if entry.get("evidenceId") != evidence_id:
            fail(
                f"SPORTS_SCIENCE.md §13 {evidence_id}: fixture maps DOI {doi} "
                f"to {entry.get('evidenceId')}"
            )
        title = str(entry.get("title", ""))
        if not contains_title(reference, title):
            fail(
                f"SPORTS_SCIENCE.md §13 {evidence_id}: title does not match metadata "
                f"for DOI {doi} ({title})"
            )
        year = entry.get("year")
        if not isinstance(year, int) or not re.search(rf"(?<!\d){year}(?!\d)", reference):
            fail(
                f"SPORTS_SCIENCE.md §13 {evidence_id}: year {year} not printed for DOI {doi}"
            )
    for key, (canonical_doi, entry) in by_doi.items():
        if key not in seen:
            fail(
                f"tools/evidence_metadata.json: DOI {canonical_doi} "
                f"({entry.get('evidenceId')}) is not used by SPORTS_SCIENCE.md §13"
            )
    return checked


def main() -> int:
    check_schema_and_engine()
    check_er_diagram()
    check_test_total()
    check_links()
    evidence_dois = check_evidence_metadata()
    if FAILURES:
        print("docs consistency: FAILED")
        for failure in FAILURES:
            print(f" - {failure}")
        return 1
    print(
        f"docs consistency: OK (Room v{schema_version()}, {weekly_engine()}, "
        f"{count_tests()} @Test, links resolved, {evidence_dois} evidence DOIs)"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
