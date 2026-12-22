#!/usr/bin/env python3
"""Production server smoke test for a release jar.

Installs a real dedicated server for the loader from official sources, puts the release jar
in its mods folder, starts it with "nogui" and watches the log. After "Done (" it runs the
villager window on the console (see VILLAGER_COMMANDS), then sends "stop":

- exit 0 when "Done (" appears within the timeout (default 300 s), the villager window passes
  and the server stops with exit code 0, all without a failure line,
- exit 1 when a failure line (see FAILURE_PATTERNS) appears at any time, when the server exits
  early, when the worker villager keeps its job, or on a timeout,
- exit 2 when the setup (download, install) fails,
- exit 128 + signal number on SIGTERM or SIGHUP (the server is stopped first).

Sources:
- Fabric: server launcher from meta.fabricmc.net, Fabric API from Modrinth (SHA-512 checked).
- NeoForge: installer from maven.neoforged.net (SHA-256 checked), run with --install-server.
The installers download the vanilla server from Mojang themselves.

Downloads are cached in build/prod-smoke/cache/. Each loader's server lives in
build/prod-smoke/<loader>/. The world, logs, config and mods are reset on every run; the
installed libraries are kept. The server listens on 127.0.0.1 only, with online-mode=false.
It writes eula=true (owner ruling R5: test run dirs only).

Run with an isolated interpreter, for example:
  python3 -I dev-tools/prod-smoke/prod_server_smoke.py --loader fabric --mc 1.21.11 --jar <path>

--check-log <file> applies the same rules to a saved server log, without starting a server:
  python3 -I dev-tools/prod-smoke/prod_server_smoke.py --check-log build/prod-smoke/fabric/smoke.log
"""

import argparse
import hashlib
import json
import os
import queue
import re
import shutil
import signal
import socket
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
USER_AGENT = "prod-server-smoke/1.0 (python-urllib)"
FABRIC_META = "https://meta.fabricmc.net/v2"
MODRINTH_API = "https://api.modrinth.com/v2"
MODRINTH_CDN_HOST = "cdn.modrinth.com"
NEOFORGE_MAVEN = "https://maven.neoforged.net/releases/net/neoforged/neoforge"

DONE_MARKER = "Done ("
# A line fails the smoke when it is an ERROR or FATAL log line ("[main/ERROR]" on Fabric,
# "[main/ERROR] [logger/]" on NeoForge), an uncaught exception, the first line of a stack trace
# (a throwable class name at the start of the line, also after "Caused by: "), a System.err line
# with a throwable class name or a stack frame ("[STDERR]: " on Fabric, "[STDERR/]: " on
# NeoForge), a Mixin failure that Mixin logs at WARN, or a known fatal message. Any other WARN or
# INFO line that only mentions an exception in its text does not fail it.
THROWABLE_NAME = r"(?:[A-Za-z_$][\w$]*\.)+[A-Za-z_$][\w$]*(?:Exception|Error|Throwable)"
FAILURE_PATTERNS = (
    ("ERROR log line", re.compile(r"\[[^\]]*/(?:ERROR|FATAL)\]")),
    ("uncaught exception", re.compile(r"Exception in ")),
    ("stack trace", re.compile(r"^(?:Caused by: )?" + THROWABLE_NAME + r"(?::|\s*$)")),
    ("STDERR exception", re.compile(r"\[STDERR[\]/].*?(?:" + THROWABLE_NAME + r"\b|\bat [\w$.<>/]+\()")),
    ("Mixin apply failed", re.compile(r"Mixin apply (?:for mod \S+ )?failed")),
    ("Mixin target not found", re.compile(r"@Mixin target \S+ was not found")),
    ("NoClassDefFoundError", re.compile(r"NoClassDefFoundError")),
)
# Whole lines that no rule above may fail. On Linux, Minecraft asks Netty for kqueue, which exists
# only on macOS and BSD. Netty logs at DEBUG that the platform is not supported. To print that stack
# trace, the DebugFile appender of NeoForge loads each class in it, and kqueue.Native has already
# failed to initialize, so Log4j writes a stack trace of its own. The server starts normally after
# it, and no mod code takes part. Only these exact lines are allowed.
KQUEUE_UNAVAILABLE = "java.lang.NoClassDefFoundError: Could not initialize class io.netty.channel.kqueue.Native"
ALLOWED_LINES = frozenset((
    "org.apache.logging.log4j.core.appender.AppenderLoggingException: " + KQUEUE_UNAVAILABLE,
    "Caused by: " + KQUEUE_UNAVAILABLE,
    "Caused by: java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: "
    'Only supported on OSX/BSD [in thread "Server thread"]',
))
# The villager window. After "Done (" the smoke force-loads the spawn chunk (since 1.21.9 no chunk
# stays loaded without a player), summons two villagers there and lets the server tick
# VILLAGER_TICKS game ticks. Villager brains load the targets of the villager-task mixins
# (MixinLoseJobOnSiteLossTask, MixinVillagerTaskListProvider) only now, so a bad remap shows up here
# and not at startup. The worker has a profession, level 1 and 0 xp but no job site:
# ResetProfession (the target of MixinLoseJobOnSiteLossTask) takes its job on its first brain tick.
# It floats at y 300 without gravity, out of reach of the job sites of a village near spawn. The
# smoke checks that it lost its job, which proves that its brain ran. The other villager is plain.
VILLAGER_TICKS = 200
WORKER_TAG = "os_smoke_worker"
# The game names a summoned villager after its profession: "Summoned new Farmer" for the worker,
# "Summoned new Villager" for a villager without one. The worker must arrive as a Farmer, or the
# check that it lost its job proves nothing.
SUMMONED = re.compile(r"Summoned new (\w+)")
# (command, response pattern, name the response must report or None)
VILLAGER_COMMANDS = (
    ("forceload add ~ ~", re.compile(r"to be force loaded"), None),
    ('summon minecraft:villager ~ 300 ~ {NoGravity:1b,Xp:0,VillagerData:{profession:"minecraft:farmer",'
     'level:1,type:"minecraft:plains"},Tags:["' + WORKER_TAG + '"]}', SUMMONED, "Farmer"),
    ('summon minecraft:villager ~ ~ ~ {Tags:["os_smoke_plain"]}', SUMMONED, "Villager"),
)
TIME_QUERY = "time query gametime"
TIME_RESPONSE = re.compile(r"The time is (\d+)")
WORKER_QUERY = f"data get entity @e[type=minecraft:villager,tag={WORKER_TAG},limit=1] VillagerData.profession"
DATA_RESPONSE = re.compile(r'has the following entity data: "?([\w:.-]+)"?')
# Paths in a server directory that are reset before every run.
RESET_PATHS = ("world", "logs", "crash-reports", "config", "mods", "server.properties", "eula.txt", "smoke.log")


class SetupError(Exception):
    pass


def failure_marker(line):
    """Returns the name of the first FAILURE_PATTERNS entry that matches line, or None."""
    if line.rstrip() in ALLOWED_LINES:
        return None
    return next((name for name, pattern in FAILURE_PATTERNS if pattern.search(line)), None)


def failure_description(line):
    """Returns "<rule>: <line>" when line is a failure line, or None."""
    marker = failure_marker(line)
    return None if marker is None else f"{marker}: {line.strip()}"


def check_log(log_path):
    """Applies the smoke rules to a saved log: 0 when it has "Done (" and no failure line, else 1.

    The whole log counts: a smoke run goes on after "Done (" (villager window, shutdown).
    """
    done_line = None
    with open(log_path, encoding="utf-8", errors="replace") as saved_log:
        for number, line in enumerate(saved_log, start=1):
            marker = failure_marker(line)
            if marker is not None:
                log(f"FAIL: {marker} at line {number}: {line.strip()}")
                return 1
            if done_line is None and DONE_MARKER in line:
                done_line = number
    if done_line is None:
        log(f"FAIL: no '{DONE_MARKER}' in {log_path}")
        return 1
    log(f"PASS: '{DONE_MARKER}' at line {done_line}, no failure line")
    return 0


def log(message):
    print(f"[prod-smoke] {message}", flush=True)


def http_get(url):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    try:
        with urllib.request.urlopen(request, timeout=120) as response:
            return response.read()
    except OSError as error:
        raise SetupError(f"GET {url} failed: {error}") from error


def parse_json(text, source):
    try:
        return json.loads(text)
    except ValueError as error:
        raise SetupError(f"{source} is not valid JSON: {error}") from error


def http_json(url):
    return parse_json(http_get(url), url)


def run_installer(command, cwd, output_log, timeout=900):
    """Runs an installer, writes its output to output_log and returns its exit code.

    A timeout or a missing executable is a SetupError.
    """
    try:
        result = subprocess.run(command, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                text=True, encoding="utf-8", errors="replace", timeout=timeout)
    except subprocess.TimeoutExpired as error:
        partial = error.stdout or ""
        if isinstance(partial, bytes):
            partial = partial.decode("utf-8", errors="replace")
        output_log.write_text(partial, encoding="utf-8")
        raise SetupError(f"installer did not finish within {timeout} s, see {output_log}") from error
    except OSError as error:
        raise SetupError(f"cannot run the installer: {error}") from error
    output_log.write_text(result.stdout, encoding="utf-8")
    return result.returncode


def file_digest(path, algorithm):
    digest = hashlib.new(algorithm)
    with open(path, "rb") as file:
        for chunk in iter(lambda: file.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def download(url, dest, algorithm=None, expected=None, quiet=False):
    """Downloads url to dest unless a cached copy with the expected hash exists."""
    if dest.is_file() and (expected is None or file_digest(dest, algorithm) == expected):
        if not quiet:
            log(f"cached {dest.name}")
        return dest
    if not quiet:
        log(f"downloading {url}")
    dest.parent.mkdir(parents=True, exist_ok=True)
    partial = dest.with_name(dest.name + ".part")
    partial.write_bytes(http_get(url))
    if expected is not None:
        actual = file_digest(partial, algorithm)
        if actual != expected:
            partial.unlink()
            raise SetupError(f"{algorithm} mismatch for {url}: expected {expected}, got {actual}")
    partial.replace(dest)
    return dest


def reset_server_dir(server_dir):
    server_dir.mkdir(parents=True, exist_ok=True)
    for name in RESET_PATHS:
        path = server_dir / name
        if path.is_dir():
            shutil.rmtree(path)
        elif path.exists():
            path.unlink()
    (server_dir / "mods").mkdir()


def free_port(preferred):
    for port in (preferred, 0):
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
            try:
                probe.bind(("127.0.0.1", port))
            except OSError:
                log(f"port {port} is in use, asking the OS for a free port")
                continue
            return probe.getsockname()[1]
    raise SetupError("no free TCP port")


def write_server_files(server_dir, port):
    (server_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (server_dir / "server.properties").write_text(
        "\n".join([
            f"server-port={port}",
            "server-ip=127.0.0.1",
            "online-mode=false",
            "enable-rcon=false",
            "enable-query=false",
            "motd=prod-server-smoke",
            # Keep ticking with no player online (villager window).
            "pause-when-empty-seconds=0",
            "",
        ]),
        encoding="utf-8",
    )


def fabric_loader_version(mc, version=None):
    """The given Fabric Loader version, or the newest stable one for Minecraft mc."""
    return version or next(
        entry["loader"]["version"] for entry in http_json(f"{FABRIC_META}/versions/loader/{mc}")
        if entry["loader"]["stable"])


def fabric_api(mc, version, cache):
    """Downloads Fabric API from Modrinth (SHA-512 checked): the given version, or the newest for mc."""
    query = urllib.parse.urlencode({"loaders": json.dumps(["fabric"]), "game_versions": json.dumps([mc])})
    versions = http_json(f"{MODRINTH_API}/project/fabric-api/version?{query}")
    if version:
        versions = [v for v in versions if v["version_number"] == version]
    if not versions:
        raise SetupError(f"Modrinth has no Fabric API {version or ''} for Minecraft {mc}")
    api_file = next(f for f in versions[0]["files"] if f["primary"])
    if urllib.parse.urlparse(api_file["url"]).hostname != MODRINTH_CDN_HOST:
        raise SetupError(f"unexpected Fabric API download host: {api_file['url']}")
    log(f"Fabric API {versions[0]['version_number']}")
    return download(api_file["url"], cache / api_file["filename"], "sha512", api_file["hashes"]["sha512"])


def prepare_fabric(args, server_dir, cache):
    mc = args.mc
    loader_version = fabric_loader_version(mc, args.loader_version)
    installer_version = args.installer_version or next(
        entry["version"] for entry in http_json(f"{FABRIC_META}/versions/installer") if entry["stable"])
    launcher = download(
        f"{FABRIC_META}/versions/loader/{mc}/{loader_version}/{installer_version}/server/jar",
        cache / f"fabric-server-mc.{mc}-loader.{loader_version}-launcher.{installer_version}.jar")
    api = fabric_api(mc, args.fabric_api_version, cache)
    log(f"Fabric loader {loader_version}, installer {installer_version}")
    shutil.copy2(api, server_dir / "mods" / api.name)
    return [str(launcher)]


def latest_neoforge(mc):
    # Minecraft 1.21.11 maps to NeoForge 21.11.x, Minecraft 1.21 to 21.0.x.
    parts = mc.split(".")
    prefix = f"{parts[1]}.{parts[2] if len(parts) > 2 else '0'}."
    # Plain text match: no XML parser for downloaded data.
    metadata = http_get(f"{NEOFORGE_MAVEN}/maven-metadata.xml").decode("utf-8")
    versions = [v for v in re.findall(r"<version>([^<]+)</version>", metadata)
                if v.startswith(prefix) and "beta" not in v]
    if not versions:
        raise SetupError(f"no NeoForge release for Minecraft {mc}")
    return versions[-1]


def neoforge_installer(mc, version, cache):
    """Downloads the NeoForge installer (SHA-256 checked). Returns the version and the installer path."""
    version = version or latest_neoforge(mc)
    base = f"{NEOFORGE_MAVEN}/{version}/neoforge-{version}-installer.jar"
    sha256 = http_get(base + ".sha256").decode("ascii").split()[0].lower()
    return version, download(base, cache / f"neoforge-{version}-installer.jar", "sha256", sha256)


def prepare_neoforge(args, server_dir, cache, java):
    version, installer = neoforge_installer(args.mc, args.loader_version, cache)

    args_file = Path("libraries/net/neoforged/neoforge") / version / ("win_args.txt" if os.name == "nt" else "unix_args.txt")
    if not (server_dir / args_file).is_file():
        log(f"installing NeoForge {version} server into {server_dir}")
        code = run_installer([java, "-jar", str(installer), "--install-server", str(server_dir)],
                             server_dir, server_dir / "installer-output.log")
        if code != 0 or not (server_dir / args_file).is_file():
            raise SetupError(f"NeoForge installer failed (exit {code}), see installer-output.log")
    log(f"NeoForge {version}")
    return ["@user_jvm_args.txt", "@" + args_file.as_posix()]


def exit_on_signal(signum, frame):
    """Turns SIGTERM and SIGHUP into SystemExit, so the finally block in run_server stops the server."""
    raise SystemExit(128 + signum)


def group_alive(group):
    try:
        os.killpg(group, 0)
    except ProcessLookupError:
        return False
    except PermissionError:
        return True
    return True


def signal_group(group, signum):
    try:
        os.killpg(group, signum)
    except ProcessLookupError:
        pass


def stop_process(process):
    """Stops the server and every process in its process group.

    The group is signalled even when the lead process already exited, because a child it
    started can still hold the port.
    """
    # A second SIGTERM or SIGHUP must not interrupt the cleanup. Every wait below is bounded.
    # The previous handlers come back afterwards: a process started later inherits ignored
    # signals, and a JVM that inherits an ignored SIGTERM does not shut down on it.
    names = [name for name in ("SIGTERM", "SIGHUP") if hasattr(signal, name)]
    previous = {name: signal.signal(getattr(signal, name), signal.SIG_IGN) for name in names}
    try:
        stop_process_group(process)
    finally:
        for name, handler in previous.items():
            signal.signal(getattr(signal, name), handler)


def stop_process_group(process):
    if os.name == "nt":
        if process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=30)
            except subprocess.TimeoutExpired:
                log("server did not stop, killing it")
                process.kill()
                process.wait(timeout=30)
        return

    # start_new_session=True made the server the leader of process group process.pid.
    group = process.pid
    # Reap a leader that already exited: macOS answers killpg() for a group that holds only a
    # zombie with EPERM, not ESRCH.
    process.poll()
    signal_group(group, signal.SIGTERM)
    deadline = time.monotonic() + 30
    # poll() reaps the exited leader, so a zombie leader does not keep the group alive.
    while process.poll() is None or group_alive(group):
        if time.monotonic() >= deadline:
            log("server did not stop, killing its process group")
            signal_group(group, signal.SIGKILL)
            try:
                process.wait(timeout=30)
            except subprocess.TimeoutExpired:
                pass
            break
        time.sleep(0.2)


class SmokeFailure(Exception):
    pass


class ServerSession:
    """Reads the server output line by line, writes it to smoke.log and stdout and checks each line."""

    TIMEOUT = object()

    def __init__(self, process, server_log, check=failure_description):
        self.process = process
        self.server_log = server_log
        # check(line) returns a failure description or None.
        self.check = check
        self.lines = queue.Queue()
        threading.Thread(target=self._read_output, daemon=True).start()

    def _read_output(self):
        for line in self.process.stdout:
            self.lines.put(line)
        self.lines.put(None)

    def echo(self, text):
        self.server_log.write(text)
        sys.stdout.write(text)
        sys.stdout.flush()

    def take(self, deadline):
        """Returns the next checked line, None when the server exited, or TIMEOUT at the deadline.

        Raises SmokeFailure on a failure line, after a few seconds more output for the log.
        """
        while True:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                return self.TIMEOUT
            try:
                line = self.lines.get(timeout=min(remaining, 1.0))
            except queue.Empty:
                continue
            if line is None:
                return None
            self.echo(line)
            failure = self.check(line)
            if failure is not None:
                self._echo_context(5)
                raise SmokeFailure(failure)
            return line

    def _echo_context(self, seconds):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            try:
                extra = self.lines.get(timeout=0.5)
            except queue.Empty:
                continue
            if extra is None:
                return
            self.echo(extra)

    def wait_for(self, pattern, deadline, what):
        """Reads lines until one matches pattern and returns the match."""
        while True:
            line = self.take(deadline)
            if line is self.TIMEOUT:
                raise SmokeFailure(f"no {what} in time")
            if line is None:
                raise SmokeFailure(f"server exited with code {self.process.wait()} before {what}")
            match = pattern.search(line)
            if match:
                return match

    def pump(self, seconds, deadline, what="the villager window"):
        """Reads and checks lines for the given time."""
        until = min(time.monotonic() + seconds, deadline)
        while True:
            line = self.take(until)
            if line is self.TIMEOUT:
                return
            if line is None:
                raise SmokeFailure(f"process exited with code {self.process.wait()} during {what}")

    def send(self, command):
        self.echo(f"[prod-smoke] > {command}\n")
        try:
            self.process.stdin.write(command + "\n")
            self.process.stdin.flush()
        except OSError as error:
            raise SmokeFailure(f"cannot send '{command}': {error}") from error

    def stop(self, deadline):
        """Sends "stop" and reads the output until the server exits."""
        self.send("stop")
        while True:
            line = self.take(deadline)
            if line is self.TIMEOUT:
                raise SmokeFailure("server did not stop in time")
            if line is None:
                code = self.process.wait()
                if code != 0:
                    raise SmokeFailure(f"server exited with code {code} after stop")
                return


def query_gametime(session, deadline):
    session.send(TIME_QUERY)
    return int(session.wait_for(TIME_RESPONSE, deadline, "game time").group(1))


def villager_window(session, poll_seconds, deadline):
    """Summons the villagers, lets the server tick VILLAGER_TICKS game ticks and checks the worker."""
    for command, response, expected in VILLAGER_COMMANDS:
        session.send(command)
        match = session.wait_for(response, deadline, f"response to '{command}'")
        if expected is not None and match.group(1) != expected:
            raise SmokeFailure(f"'{command}' summoned a {match.group(1)}, not a {expected}")
    start = now = query_gametime(session, deadline)
    while now - start < VILLAGER_TICKS:
        session.pump(poll_seconds, deadline)
        now = query_gametime(session, deadline)
    session.send(WORKER_QUERY)
    profession = session.wait_for(DATA_RESPONSE, deadline, "worker profession").group(1)
    if profession != "minecraft:none":
        raise SmokeFailure(f"the worker villager still has the profession {profession} after {now - start} ticks,"
                           " so its brain did not run")
    log(f"villager window: {now - start} ticks (game time {start} to {now}), the worker villager lost its job")


def run_server(command, server_dir, timeout, poll_seconds=1.0, window_timeout=180, stop_timeout=60):
    log("starting: " + " ".join(command))
    log_path = server_dir / "smoke.log"
    process = subprocess.Popen(
        command, cwd=server_dir, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        text=True, encoding="utf-8", errors="replace", bufsize=1, start_new_session=(os.name != "nt"))
    try:
        with open(log_path, "w", encoding="utf-8") as server_log:
            session = ServerSession(process, server_log)
            try:
                session.wait_for(re.compile(re.escape(DONE_MARKER)), time.monotonic() + timeout,
                                 f"'{DONE_MARKER}' within {timeout} s")
                log(f"server reached '{DONE_MARKER}', starting the villager window")
                villager_window(session, poll_seconds, time.monotonic() + window_timeout)
                session.stop(time.monotonic() + stop_timeout)
            except SmokeFailure as failure:
                log(f"FAIL: {failure} (log: {log_path})")
                return 1
        log(f"PASS: '{DONE_MARKER}', villager window and stop without a failure line (log: {log_path})")
        return 0
    finally:
        stop_process(process)


def default_java():
    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        candidate = Path(java_home) / "bin" / ("java.exe" if os.name == "nt" else "java")
        if candidate.is_file():
            return str(candidate)
    return "java"


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--loader", choices=["fabric", "neoforge"])
    parser.add_argument("--mc", help="Minecraft version, for example 1.21.11")
    parser.add_argument("--jar", type=Path, help="the release jar to test")
    parser.add_argument("--check-log", type=Path, help="check a saved server log instead of starting a server")
    parser.add_argument("--loader-version", help="Fabric Loader or NeoForge version (default: newest stable)")
    parser.add_argument("--installer-version", help="Fabric installer version (default: newest stable)")
    parser.add_argument("--fabric-api-version", help="Fabric API version on Modrinth (default: newest for --mc)")
    parser.add_argument("--java", default=default_java(), help="java executable (default: $JAVA_HOME/bin/java)")
    parser.add_argument("--port", type=int, default=25599)
    parser.add_argument("--timeout", type=int, default=300, help="seconds to wait for 'Done (' (default 300)")
    parser.add_argument("--xmx", default="2G", help="server heap size (default 2G)")
    parser.add_argument("--work-dir", type=Path, default=ROOT / "build" / "prod-smoke")
    return parser


def exit_on_signals():
    for name in ("SIGTERM", "SIGHUP"):
        if hasattr(signal, name):
            signal.signal(getattr(signal, name), exit_on_signal)


def main():
    parser = build_parser()
    args = parser.parse_args()
    if args.check_log is not None:
        return check_log(args.check_log)
    missing = [name for name in ("loader", "mc", "jar") if getattr(args, name) is None]
    if missing:
        parser.error("the following arguments are required: " + ", ".join("--" + name for name in missing))
    exit_on_signals()
    return smoke(args)


def smoke(args):
    """Installs the server for args.loader in args.work_dir/<loader> and runs the smoke. Returns the exit code."""
    jar = args.jar.resolve()
    if not jar.is_file():
        log(f"release jar not found: {jar}")
        return 2
    cache = args.work_dir / "cache"
    server_dir = args.work_dir / args.loader
    cache.mkdir(parents=True, exist_ok=True)

    try:
        reset_server_dir(server_dir)
        if args.loader == "fabric":
            launch = prepare_fabric(args, server_dir, cache)
            launch = ["-jar"] + launch
        else:
            launch = prepare_neoforge(args, server_dir, cache, args.java)
        shutil.copy2(jar, server_dir / "mods" / jar.name)
        port = free_port(args.port)
        write_server_files(server_dir, port)
    except SetupError as error:
        log(f"SETUP FAILED: {error}")
        return 2

    log(f"testing {jar.name} on {args.loader}, port {port}")
    return run_server([args.java, f"-Xmx{args.xmx}"] + launch + ["nogui"], server_dir, args.timeout)


if __name__ == "__main__":
    sys.exit(main())
