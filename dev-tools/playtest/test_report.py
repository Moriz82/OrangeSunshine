import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import report  # noqa: E402

JUNIT = """<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="gametest" tests="3" failures="1" errors="0" skipped="1">
  <testcase name="orangesunshine:ok" classname="gt"/>
  <testcase name="orangesunshine:bad" classname="gt"><failure message="expected 3 but was 2">trace</failure></testcase>
  <testcase name="orangesunshine:opt" classname="gt"><skipped/></testcase>
</testsuite>
"""

# What vanilla's JUnitLikeTestReporter writes (NeoForge runGameTestServer --report): a testsuite
# inside a testsuite, the failure text in the message attribute, optional tests as skipped.
VANILLA_JUNIT = """<?xml version="1.0" encoding="UTF-8" standalone="no"?><testsuite><testsuite time="5.9" \
timestamp="2026-12-04T04:00:34Z"><testcase classname="minecraft:empty" name="orangesunshine:ok" time="0.0"/>\
<testcase classname="minecraft:empty" name="orangesunshine:bad" time="0.1"><failure message="(1, 2, 3) 2 problems on tick 0"/>\
</testcase><testcase classname="minecraft:empty" name="orangesunshine:opt" time="0.0"><skipped message="optional"/></testcase>\
</testsuite></testsuite>
"""


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


class ReportTest(unittest.TestCase):
    def test_merges_suites_and_junit(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "fabric/build/playtest/client/results.json", json.dumps(
                {"suite": "client-fabric", "passed": 4, "failed": 0, "skipped": 1, "failures": []}))
            write(root / "neoforge/build/playtest/client/results.json", json.dumps(
                {"suite": "client-neoforge", "passed": 2, "failed": 1, "skipped": 0,
                 "failures": [{"test": "title-screen", "message": "no title screen after 60 s"}]}))
            write(root / "fabric/build/gametest/junit.xml", JUNIT)
            out = report.build_report(root)
            text = out.read_text(encoding="utf-8")
            self.assertEqual(out, root / "build/playtest/REPORT.md")
            self.assertIn("| client-fabric | 4 | 0 | 1 |", text)
            self.assertIn("| client-neoforge | 2 | 1 | 0 |", text)
            self.assertIn("| server-fabric | 1 | 1 | 1 |", text)
            self.assertIn("no title screen after 60 s", text)
            self.assertIn("expected 3 but was 2", text)
            self.assertIn("orangesunshine:bad", text)
            self.assertIn("| server-neoforge | - | - | - |", text)

    def test_exit_code_reflects_failures(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "build/playtest/a/results.json", json.dumps(
                {"suite": "a", "passed": 1, "failed": 0, "skipped": 0, "failures": []}))
            self.assertEqual(report.main(["--root", str(root)]), 0)
            write(root / "build/playtest/b/results.json", json.dumps(
                {"suite": "b", "passed": 0, "failed": 1, "skipped": 0,
                 "failures": [{"test": "t", "message": "m"}]}))
            self.assertEqual(report.main(["--root", str(root)]), 1)

    def test_empty_root(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            self.assertEqual(report.main(["--root", str(root)]), 0)
            self.assertIn("no results found", (root / "build/playtest/REPORT.md").read_text(encoding="utf-8"))

    def test_malformed_json_keeps_other_suites(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "build/playtest/good/results.json", json.dumps(
                {"suite": "good", "passed": 3, "failed": 0, "skipped": 0, "failures": []}))
            write(root / "build/playtest/bad/results.json", "{not json")
            write(root / "build/playtest/odd/results.json", json.dumps(
                {"suite": "odd", "passed": 0, "failed": 1, "skipped": 0, "failures": ["plain string", 7]}))
            self.assertEqual(report.main(["--root", str(root)]), 1)
            text = (root / "build/playtest/REPORT.md").read_text(encoding="utf-8")
            self.assertIn("| good | 3 | 0 | 0 |", text)
            self.assertIn("unreadable results:", text)
            self.assertIn("bad", text)
            self.assertIn("plain string", text)

    def test_malformed_junit(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "fabric/build/gametest/junit.xml", "<testsuite><testcase")
            write(root / "neoforge/build/gametest/junit.xml", JUNIT)
            self.assertEqual(report.main(["--root", str(root)]), 1)
            text = (root / "build/playtest/REPORT.md").read_text(encoding="utf-8")
            self.assertIn("| server-fabric | 0 | 1 | 0 |", text)
            self.assertIn("unreadable results:", text)
            self.assertIn("| server-neoforge | 1 | 1 | 1 |", text)

    def test_reads_vanilla_nested_junit(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "neoforge/build/gametest/junit.xml", VANILLA_JUNIT)
            self.assertEqual(report.main(["--root", str(root)]), 1)
            text = (root / "build/playtest/REPORT.md").read_text(encoding="utf-8")
            self.assertIn("| server-neoforge | 1 | 1 | 1 |", text)
            self.assertIn("`server-neoforge` / `orangesunshine:bad`: (1, 2, 3) 2 problems on tick 0", text)

    def test_lists_known_gaps(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "fabric/build/playtest/server/results.json", json.dumps(
                {"suite": "server-fabric-known-gaps", "passed": 0, "failed": 0, "skipped": 2, "failures": [],
                 "skips": [{"test": "every_item_obtainable / ammonia", "message": "no source [RC-6]"},
                           {"test": "every_recipe_craftable / x", "message": "a|b"}]}))
            self.assertEqual(report.main(["--root", str(root)]), 0)
            text = (root / "build/playtest/REPORT.md").read_text(encoding="utf-8")
            self.assertIn("| server-fabric-known-gaps | 0 | 0 | 2 |", text)
            self.assertIn("## Known gaps", text)
            self.assertIn("- `server-fabric-known-gaps` / `every_item_obtainable / ammonia`: no source [RC-6]", text)
            self.assertIn("a\\|b", text)

    def test_names_broken_known_gap_files_by_loader(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "fabric/build/playtest/server/results.json", "{not json")
            write(root / "neoforge/build/playtest/server/results.json", json.dumps(
                {"passed": 0, "failed": 0, "skipped": 1, "failures": [],
                 "skips": [{"test": "every_item_obtainable / ammonia", "message": "no source [RC-6]"}]}))
            self.assertEqual(report.main(["--root", str(root)]), 1)
            text = (root / "build/playtest/REPORT.md").read_text(encoding="utf-8")
            self.assertIn("| server-fabric-known-gaps | 0 | 1 | 0 |", text)
            self.assertIn("- `server-fabric-known-gaps` / `(results file)`: unreadable results:", text)
            self.assertIn("| server-neoforge-known-gaps | 0 | 0 | 1 |", text)
            self.assertIn("- `server-neoforge-known-gaps` / `every_item_obtainable / ammonia`: no source [RC-6]", text)
            self.assertNotIn("| server |", text)

    def test_lists_every_expected_suite(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "fabric/build/playtest/fabric-client-sp/results.json", json.dumps(
                {"suite": "fabric-client-sp", "passed": 5, "failed": 0, "skipped": 0, "failures": []}))
            write(root / "neoforge/build/playtest/neoforge-client-common-mods/results.json", json.dumps(
                {"suite": "neoforge-client-common-mods", "passed": 2, "failed": 0, "skipped": 0, "failures": []}))
            self.assertEqual(report.main(["--root", str(root)]), 0)
            text = (root / "build/playtest/REPORT.md").read_text(encoding="utf-8")
            for suite, command in report.EXPECTED_SUITES:
                if suite in ("fabric-client-sp", "neoforge-client-common-mods"):
                    self.assertNotIn("| %s | - | - | - |" % suite, text)
                    self.assertNotIn("`%s`: no results" % suite, text)
                else:
                    self.assertIn("| %s | - | - | - |" % suite, text)
                    self.assertIn("- `%s`: no results. Run `%s`." % (suite, command), text)
            self.assertIn("| fabric-client-sp | 5 | 0 | 0 |", text)
            self.assertIn("| neoforge-client-common-mods | 2 | 0 | 0 |", text)
            self.assertIn("## Not run", text)

    def test_no_not_run_section_when_every_suite_ran(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            for suite, _ in report.EXPECTED_SUITES:
                if suite.startswith("server-"):
                    write(root / suite[len("server-"):] / "build/gametest/junit.xml", JUNIT.replace(
                        '<failure message="expected 3 but was 2">trace</failure>', ""))
                else:
                    loader = suite.split("-")[0]
                    write(root / loader / "build/playtest" / suite / "results.json", json.dumps(
                        {"suite": suite, "passed": 1, "failed": 0, "skipped": 0, "failures": []}))
            self.assertEqual(report.main(["--root", str(root)]), 0)
            text = (root / "build/playtest/REPORT.md").read_text(encoding="utf-8")
            self.assertNotIn("Not run", text)
            self.assertNotIn("| - | - | - |", text)

    def test_no_known_gaps_section_without_skips(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            write(root / "build/playtest/a/results.json", json.dumps(
                {"suite": "a", "passed": 1, "failed": 0, "skipped": 0, "failures": []}))
            report.main(["--root", str(root)])
            self.assertNotIn("Known gaps", (root / "build/playtest/REPORT.md").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
