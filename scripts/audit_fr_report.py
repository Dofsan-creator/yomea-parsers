#!/usr/bin/env python3
"""Join French-only audit evidence. No network, no domain discovery, no repair."""
import argparse
import collections
import csv
import json
import pathlib
import re
import xml.etree.ElementTree as ET

FIXTURES = {
    "SCANVF": ("scanVfEmptyQueryLoadsLatestReleases",),
    "LELMANGA": ("lelMangaRequiresPagesInsideTheReader",),
    "REVOLUTIONSCANTRAD": ("revolutionKeepsSavedIdsAndResolvesChaptersOnTheConfiguredHost",),
    "MANGAKAWAII": ("mangaKawaiiPreservesAlternativeTitles",),
    "WEBTOONS_FR": ("webtoonsFrenchScheduleDistinguishesFridayFromFinished",),
    "TOOMICSFR": ("toomicsFrenchRoutesKeepHistoricalIds",),
    "FURYOSOCIETY": ("furyoSearchUsesAlphabeticalCatalogueAndKeepsIds",),
    "MANGAMOINS": ("mangaMoinsFiltersLocalTitlesAndAuthors",),
    "PEPPER_CARROT_FR": ("frenchEditionOrderCreditsAndSearch", "incompleteEpisodeCannotBeSaved"),
    "WIKISOURCE_FR": ("curatedCatalogueAndReadingContract", "apiErrorDoesNotBecomeAnEmptyBook"),
    "LIRESCAN": ("catalogueSearchDetailsAndPages", "neverUsesScriptOrBlankPageAsImage", "preservesPageOrderAndDecodesEscapes"),
    "MANGASORIGINES": ("originesBackupsStillFindTheirSeriesAndChapters", "missingOrReservedPageCannotCompleteAChapter"),
    "MANGA_SCANTRAD": ("mangaScantradReadsPublishedImageAttributeWithoutChangingTheQuery",),
    "FMTEAM": ("pizzaReaderKeepsTheFirstAndLastPageAndSkipsUnavailableChapters",),
    "HNISCANTRAD": ("pizzaReaderKeepsTheFirstAndLastPageAndSkipsUnavailableChapters",),
    "SCANTRADUNION": ("scantradUnionSearchDoesNotIncludeChapterText", "scantradUnionDistinguishesAbandonedSeries"),
    "LELSCANVF": ("lelScanUsesCardTitleWithoutChangingTheId",),
    "RIMUSCANS": ("rimuUsesPublicLinksAndOmitsLockedChapters",),
}
LIVE = {"PEPPER_CARROT_FR": "officialFrenchPages", "WIKISOURCE_FR": "officialTexts"}

def rows(path):
    with path.open(encoding="utf-8-sig", newline="") as f:
        result = list(csv.DictReader(f))
    indexed = {row["id"]: row for row in result}
    if len(indexed) != len(result):
        raise ValueError("Duplicate source ID in " + path.name)
    return indexed

def junit(folder):
    result = {}
    for path in sorted(folder.glob("TEST-*.xml")):
        if path.stat().st_size > 8 * 1024 * 1024:
            raise ValueError("Unexpected XML size")
        for case in ET.parse(path).getroot().iter("testcase"):
            if ".site.fr." not in case.get("classname", ""):
                continue
            name = case.get("name", "").split("(")[0]
            status = "SKIPPED" if case.find("skipped") is not None else (
                "FAILED" if case.find("failure") is not None or case.find("error") is not None else "PASSED")
            result[name] = status
    return result

def cell(value):
    value = str(value)
    return "'" + value if value.startswith(("=", "+", "-", "@", "\t", "\r")) else value

def main():
    p = argparse.ArgumentParser()
    p.add_argument("--reports", type=pathlib.Path, required=True)
    p.add_argument("--junit", type=pathlib.Path, required=True)
    p.add_argument("--revision", required=True)
    p.add_argument("--live-junit", type=pathlib.Path)
    p.add_argument("--live-revision")
    args = p.parse_args()
    if not re.fullmatch("[a-f0-9]{40}", args.revision):
        p.error("Full revision required")
    if args.live_junit and args.live_revision != args.revision:
        p.error("Live evidence must be from the exact same revision")
    directory = args.reports
    required = ["french-audit.csv", "french-domains.csv", "french-preflight.csv", "summary.txt"]
    missing = [n for n in required if not (directory / n).is_file()]
    if missing:
        directory.mkdir(parents=True, exist_ok=True)
        (directory / "audit-incomplete.json").write_text(json.dumps({"revision": args.revision, "missing": missing}, indent=2), encoding="utf-8")
        raise SystemExit("Audit incomplete: " + ", ".join(missing))
    registry = rows(directory / "french-audit.csv")
    domains = rows(directory / "french-domains.csv")
    preflight = rows(directory / "french-preflight.csv")
    summary = dict(line.split("=", 1) for line in (directory / "summary.txt").read_text().splitlines() if "=" in line)
    if not args.revision.startswith(summary.get("revision", "!")):
        raise ValueError("Registry revision mismatch")
    if not (registry.keys() == domains.keys() == preflight.keys()):
        raise ValueError("French report IDs differ")
    if any(v["locale"].lower().replace("_", "-").split("-")[0] != "fr" for v in registry.values()):
        raise ValueError("Non-French source present: review scope before continuing")
    if len(registry) != int(summary["french_locale"]):
        raise ValueError("French count mismatch")
    tests = junit(args.junit)
    live = junit(args.live_junit) if args.live_junit else {}
    result = []
    for key, source in sorted(registry.items()):
        d, s = domains[key], preflight[key]
        fixture = FIXTURES.get(key, ())
        fixtures_status = ";".join(n + ":" + tests.get(n, "NOT_RUN") for n in fixture)
        live_status = live.get(LIVE.get(key, ""), "NOT_RUN")
        live_scope = {"PEPPER_CARROT_FR": "two French episodes", "WIKISOURCE_FR": "four curated texts"}.get(key, "")
        if live_status != "PASSED":
            live_scope = ""
        issues = []
        if source["registry_broken"] == "true":
            issues.append("REGISTRY_BROKEN")
        if d.get("user_report"):
            issues.append(d["user_report"])
        if s["inspection_status"] != "INSPECTED" or s["identity"] != "OK":
            issues.append("CONFIGURATION_ERROR")
        if s["domain_syntax"] != "OK":
            issues.append("DOMAIN_SYNTAX_REVIEW")
        if s["config_key_duplicates"]:
            issues.append("DUPLICATE_CONFIG_KEYS")
        if s["default_matches_config"] != "true":
            issues.append("DEFAULT_DOMAIN_REVIEW")
        if any(tests.get(n) == "FAILED" for n in fixture) or live_status == "FAILED":
            issues.append("TEST_FAILURE")
        result.append({
            "id": key, "title": source["title"], "locale": source["locale"],
            "content_type": source["content_type"], "engine": s["engine"],
            "registry_broken": source["registry_broken"],
            "domain_syntax": s["domain_syntax"],
            "domain_migration": "NOT_VERIFIED",
            "search_declared": s["search_declared"],
            "sort_orders": s["sort_orders"],
            "issues": ";".join(issues),
            "fixture_evidence": fixtures_status or "NO_MAPPED_FIXTURE",
            "live_evidence": live_status,
            "live_scope": live_scope,
            "access_review": "OPEN_CONTENT_TEST_SCOPE" if key in LIVE else "REQUIRED",
            "catalogue_live": "NOT_TESTED" if live_status != "PASSED" else "TEST_SCOPE_PASSED",
            "reading_live": "NOT_TESTED" if live_status == "NOT_RUN" else live_status,
            "device_test": "NOT_TESTED",
            "revision": args.revision,
            "next_action": "REVIEW_FINDINGS" if issues else "REVIEW_ACCESS_AND_EVIDENCE",
        })
    with (directory / "french-diagnostic.csv").open("w", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(result[0]))
        w.writeheader()
        w.writerows({k: cell(v) for k, v in r.items()} for r in result)
    counts = collections.Counter(issue for r in result for issue in r["issues"].split(";") if issue)
    data = {"revision": args.revision, "scope": "fr", "sources": len(result), "findings": dict(sorted(counts.items())),
            "offline_test_statuses": dict(collections.Counter(tests.values())),
            "live_passed_in_test_scope": sum(r["live_evidence"] == "PASSED" for r in result),
            "device_validated": 0,
            "note": "Counts may overlap; static inspection and fixtures do not prove live availability."}
    (directory / "french-diagnostic-summary.json").write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(data, ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
