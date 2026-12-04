#!/usr/bin/env python3
"""Production client smoke test for a release jar.

--check-log <file> applies the client log rules to a saved log. --dev selects the rules of the
dev client smoke (dev-tools/run_client_smoke.sh): no world join, no server smoke line rules.
  python3 -I dev-tools/prod-smoke/prod_client_smoke.py --check-log build/smoke/client_smoke_fabric.log --dev
"""

import argparse
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import prod_server_smoke as server_smoke  # noqa: E402

# Markers that the mod logs while the client loads (PSClient, the loader client entrypoints,
# EntityRendererCheck).
CLIENT_MARKERS = ("RENDERERS_OK", "PARTICLES_OK", "SHADERS_OK", "CLIENT_SMOKE_OK", "ENTITY_RENDERER_CHECK_OK")
# ShaderLoader names how many post shaders loaded and how many are registered, so the smoke keeps
# no copy of the shader count.
SHADER_PREFIX = "Post-effect shader pipeline:"
SHADER_LINE = re.compile(r"Post-effect shader pipeline: (\d+) of (\d+) shaders loaded")
WORLD_JOIN = re.compile(r"\bjoined the game")
# Lines that fail every client smoke: crashes, the 1.21 UBO upload regression and the FAIL markers
# of the mod.
CLIENT_FAILURES = (
    ("crash", re.compile(r'Minecraft has crashed|Fatal error in Fabric Loader|Reported exception thrown'
                         r'|Uncaught exception in thread "main"|Game crashed!', re.IGNORECASE)),
    ("GpuBuffer USAGE_COPY_DST regression", re.compile(r"Buffer needs USAGE_COPY_DST")),
    ("client registrations not applied", re.compile(r"CLIENT_SMOKE_FAIL")),
    ("entity type without a renderer", re.compile(r"ENTITY_RENDERER_CHECK_FAIL")),
)


def log(message):
    print(f"[prod-client-smoke] {message}", flush=True)


class ClientLog:
    """Checks client log lines one by one and tracks the markers.

    The production rules (dev=False) also apply the server smoke line rules and need the world
    join. The dev rules match the dev client smoke, which stops at the title screen.
    """

    def __init__(self, dev=False):
        self.dev = dev
        self.seen = set()
        self.shaders = None
        self.failures = []

    def feed(self, line):
        """Checks one line. Returns a failure description, or None."""
        failure = self._failure(line)
        if failure is not None:
            self.failures.append(failure)
            return failure
        for marker in CLIENT_MARKERS:
            if marker in line:
                self.seen.add(marker)
        if SHADER_PREFIX in line:
            match = SHADER_LINE.search(line)
            self.shaders = (int(match.group(1)), int(match.group(2))) if match else line.strip()
        if WORLD_JOIN.search(line):
            self.seen.add("world join")
        return None

    def _failure(self, line):
        for name, pattern in CLIENT_FAILURES:
            if pattern.search(line):
                return f"{name}: {line.strip()}"
        if not self.dev:
            marker = server_smoke.failure_marker(line)
            if marker is not None:
                return f"{marker}: {line.strip()}"
        return None

    def missing(self):
        """The markers that have not appeared yet."""
        wanted = list(CLIENT_MARKERS) + ([] if self.dev else ["world join"])
        missing = [marker for marker in wanted if marker not in self.seen]
        if self.shaders is None:
            missing.append(SHADER_PREFIX)
        return missing

    def problems(self):
        """Every reason the log fails, or an empty list."""
        problems = list(self.failures)
        problems += [f"missing {marker}" for marker in self.missing()]
        if isinstance(self.shaders, str):
            problems.append(f"shader line without 'N of M shaders loaded': {self.shaders}")
        elif self.shaders is not None:
            loaded, registered = self.shaders
            if registered == 0 or loaded != registered:
                problems.append(f"{loaded} of {registered} post shaders loaded")
        return problems


def check_log(path, dev=False):
    """Applies the client rules to a saved log: 0 when it passes, else 1."""
    client_log = ClientLog(dev)
    with open(path, encoding="utf-8", errors="replace") as saved_log:
        for line in saved_log:
            client_log.feed(line)
    problems = client_log.problems()
    for problem in problems:
        log(f"FAIL: {problem}")
    if problems:
        return 1
    loaded, registered = client_log.shaders
    log(f"PASS: {', '.join(sorted(client_log.seen))}, {loaded} of {registered} post shaders ({path})")
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check-log", type=Path, help="check a saved client log")
    parser.add_argument("--dev", action="store_true", help="with --check-log: the dev client smoke rules")
    args = parser.parse_args()
    if args.check_log is None:
        parser.error("--check-log is required")
    return check_log(args.check_log, dev=args.dev)


if __name__ == "__main__":
    sys.exit(main())
