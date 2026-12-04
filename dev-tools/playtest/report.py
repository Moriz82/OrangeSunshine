"""Merge playtest results into build/playtest/REPORT.md.

Inputs (relative to --root, default: the repository root):
  build/playtest/*/results.json, <loader>/build/playtest/*/results.json
      {"suite", "passed", "failed", "skipped", "failures": [{"test", "message"}]}
      An optional "skips": [{"test", "message"}] list is shown under "Known gaps"
      (the registry coverage GameTests write <loader>/build/playtest/server/results.json).
  <loader>/build/gametest/junit.xml
      JUnit XML written by the GameTest runners, reported as suite server-<loader>
      (Fabric API's report file, vanilla's --report on NeoForge).
Every suite of EXPECTED_SUITES is listed: one without results shows as not run, with the
command that writes it. A suite that did not run does not change the exit code.
Exit code: 1 when any suite has failures, else 0.
Run with: python3 -I dev-tools/playtest/report.py
"""
import argparse
import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

LOADERS = ("fabric", "neoforge")

# Every playtest suite, with the command that writes its results. The client suites get the
# suffix -common-mods with -PcommonMods=true. The compat suite runs only with that profile.
EXPECTED_SUITES = (
    ("server-fabric", "./gradlew :fabric:runGametest"),
    ("server-neoforge", "./gradlew :neoforge:runGameTestServer"),
    ("fabric-client-sp", "./gradlew :fabric:runClientGameTest"),
    ("fabric-client-ds", "./gradlew :fabric:runClientGameTest"),
    ("fabric-client-sp-common-mods", "./gradlew :fabric:runClientGameTest -PcommonMods=true"),
    ("fabric-client-ds-common-mods", "./gradlew :fabric:runClientGameTest -PcommonMods=true"),
    ("fabric-client-compat-common-mods", "./gradlew :fabric:runClientGameTest -PcommonMods=true"),
    ("neoforge-client", "./gradlew :neoforge:runClientPlaytest"),
    ("neoforge-client-common-mods", "./gradlew :neoforge:runClientPlaytest -PcommonMods=true"),
)


def unreadable(suite, path, err):
    msg = "unreadable results: %s: %s" % (path, err)
    return {"suite": suite, "passed": 0, "failed": 1, "skipped": 0,
            "failures": [{"test": "(results file)", "message": msg}]}


def fallback_suite(path, loader):
    """The suite of a results file that names none or cannot be read: its folder name. The
    known-gap file of a loader (<loader>/build/playtest/server/results.json) is
    server-<loader>-known-gaps, so the two loaders stay apart."""
    if loader and path.parent.name == "server":
        return "server-%s-known-gaps" % loader
    return path.parent.name


def read_json(path, suite=None):
    suite = suite or path.parent.name
    try:
        return _read_json(path, suite)
    except (OSError, ValueError, TypeError, AttributeError) as err:
        return unreadable(suite, path, err)


def _read_json(path, suite):
    data = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(data, dict):
        raise ValueError("top level is not an object")
    failures = [f if isinstance(f, dict) else {"test": "?", "message": str(f)}
                for f in data.get("failures", [])]
    skips = [s if isinstance(s, dict) else {"test": "?", "message": str(s)}
             for s in data.get("skips", [])]
    return {
        "suite": data.get("suite") or suite,
        "passed": int(data.get("passed", 0)),
        "failed": int(data.get("failed", 0)),
        "skipped": int(data.get("skipped", 0)),
        "failures": failures,
        "skips": skips,
    }


def read_junit(path, suite):
    try:
        return _read_junit(path, suite)
    except (OSError, ET.ParseError) as err:
        return unreadable(suite, path, err)


def _read_junit(path, suite):
    root = ET.parse(path).getroot()
    cases = [root] if root.tag == "testcase" else list(root.iter("testcase"))
    row = {"suite": suite, "passed": 0, "failed": 0, "skipped": 0, "failures": []}
    for case in cases:
        name = case.get("name", "?")
        bad = case.find("failure")
        if bad is None:
            bad = case.find("error")
        if bad is not None:
            row["failed"] += 1
            row["failures"].append({"test": name, "message": bad.get("message") or (bad.text or "").strip()})
        elif case.find("skipped") is not None:
            row["skipped"] += 1
        else:
            row["passed"] += 1
    return row


def collect(root):
    rows = []
    for loader in (None,) + LOADERS:
        pattern_dir = (root if loader is None else root / loader) / "build" / "playtest"
        if pattern_dir.is_dir():
            for path in sorted(pattern_dir.glob("*/results.json")):
                rows.append(read_json(path, fallback_suite(path, loader)))
    for loader in LOADERS:
        junit = root / loader / "build" / "gametest" / "junit.xml"
        if junit.is_file():
            rows.append(read_junit(junit, "server-" + loader))
    return rows


def cell(text):
    return str(text).replace("|", "\\|").replace("\n", " ")


def not_run(rows):
    found = {r["suite"] for r in rows}
    return [(suite, command) for suite, command in EXPECTED_SUITES if suite not in found]


def render(rows):
    lines = ["# Playtest report", "", "| Suite | Passed | Failed | Skipped |", "|---|---|---|---|"]
    for r in rows:
        lines.append("| %s | %d | %d | %d |" % (cell(r["suite"]), r["passed"], r["failed"], r["skipped"]))
    if not rows:
        lines.append("| (no results found) | 0 | 0 | 0 |")
    missing = not_run(rows)
    for suite, _ in missing:
        lines.append("| %s | - | - | - |" % cell(suite))
    lines += ["", "## Failures", ""]
    any_failure = False
    for r in rows:
        for f in r["failures"]:
            any_failure = True
            lines.append("- `%s` / `%s`: %s" % (r["suite"], f.get("test", "?"), cell(f.get("message", ""))))
    if not any_failure:
        lines.append("None.")
    skips = [(r["suite"], s) for r in rows for s in r.get("skips", [])]
    if skips:
        lines += ["", "## Known gaps", ""]
        for suite, s in skips:
            lines.append("- `%s` / `%s`: %s" % (suite, s.get("test", "?"), cell(s.get("message", ""))))
    if missing:
        lines += ["", "## Not run", ""]
        for suite, command in missing:
            lines.append("- `%s`: no results. Run `%s`." % (suite, command))
    return "\n".join(lines) + "\n"


def build_report(root, rows=None):
    root = Path(root)
    if rows is None:
        rows = collect(root)
    out = root / "build" / "playtest" / "REPORT.md"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(render(rows), encoding="utf-8")
    return out


def main(argv=None):
    default_root = Path(__file__).resolve().parents[2]
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--root", default=str(default_root))
    args = ap.parse_args(argv)
    rows = collect(Path(args.root))
    print(build_report(args.root, rows))
    return 1 if any(r["failed"] for r in rows) else 0


if __name__ == "__main__":
    sys.exit(main())
