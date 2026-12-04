#!/usr/bin/env python3
"""Production server smoke test for a release jar.

Installs a real dedicated server for the loader from official sources, puts the release jar
in its mods folder, starts it with "nogui" and watches the log:

- exit 0 when "Done (" appears within the timeout (default 300 s),
- exit 1 when a failure line (see FAILURE_PATTERNS) appears first, when the server exits
  early, or on timeout,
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
# Paths in a server directory that are reset before every run.
RESET_PATHS = ("world", "logs", "crash-reports", "config", "mods", "server.properties", "eula.txt", "smoke.log")


class SetupError(Exception):
    pass


def failure_marker(line):
    """Returns the name of the first FAILURE_PATTERNS entry that matches line, or None."""
    return next((name for name, pattern in FAILURE_PATTERNS if pattern.search(line)), None)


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


def http_json(url):
    return json.loads(http_get(url))


def file_digest(path, algorithm):
    digest = hashlib.new(algorithm)
    with open(path, "rb") as file:
        for chunk in iter(lambda: file.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def download(url, dest, algorithm=None, expected=None):
    """Downloads url to dest unless a cached copy with the expected hash exists."""
    if dest.is_file() and (expected is None or file_digest(dest, algorithm) == expected):
        log(f"cached {dest.name}")
        return dest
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
            "",
        ]),
        encoding="utf-8",
    )


def prepare_fabric(args, server_dir, cache):
    mc = args.mc
    loader_version = args.loader_version or next(
        entry["loader"]["version"] for entry in http_json(f"{FABRIC_META}/versions/loader/{mc}")
        if entry["loader"]["stable"])
    installer_version = args.installer_version or next(
        entry["version"] for entry in http_json(f"{FABRIC_META}/versions/installer") if entry["stable"])
    launcher = download(
        f"{FABRIC_META}/versions/loader/{mc}/{loader_version}/{installer_version}/server/jar",
        cache / f"fabric-server-mc.{mc}-loader.{loader_version}-launcher.{installer_version}.jar")

    query = urllib.parse.urlencode({"loaders": json.dumps(["fabric"]), "game_versions": json.dumps([mc])})
    versions = http_json(f"{MODRINTH_API}/project/fabric-api/version?{query}")
    if args.fabric_api_version:
        versions = [v for v in versions if v["version_number"] == args.fabric_api_version]
    if not versions:
        raise SetupError(f"Modrinth has no Fabric API {args.fabric_api_version or ''} for Minecraft {mc}")
    api_file = next(f for f in versions[0]["files"] if f["primary"])
    if urllib.parse.urlparse(api_file["url"]).hostname != MODRINTH_CDN_HOST:
        raise SetupError(f"unexpected Fabric API download host: {api_file['url']}")
    fabric_api = download(api_file["url"], cache / api_file["filename"], "sha512", api_file["hashes"]["sha512"])

    log(f"Fabric loader {loader_version}, installer {installer_version}, Fabric API {versions[0]['version_number']}")
    shutil.copy2(fabric_api, server_dir / "mods" / fabric_api.name)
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


def prepare_neoforge(args, server_dir, cache, java):
    version = args.loader_version or latest_neoforge(args.mc)
    base = f"{NEOFORGE_MAVEN}/{version}/neoforge-{version}-installer.jar"
    sha256 = http_get(base + ".sha256").decode("ascii").split()[0].lower()
    installer = download(base, cache / f"neoforge-{version}-installer.jar", "sha256", sha256)

    args_file = Path("libraries/net/neoforged/neoforge") / version / ("win_args.txt" if os.name == "nt" else "unix_args.txt")
    if not (server_dir / args_file).is_file():
        log(f"installing NeoForge {version} server into {server_dir}")
        result = subprocess.run([java, "-jar", str(installer), "--install-server", str(server_dir)],
                                cwd=server_dir, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                text=True, encoding="utf-8", errors="replace", timeout=900)
        (server_dir / "installer-output.log").write_text(result.stdout, encoding="utf-8")
        if result.returncode != 0 or not (server_dir / args_file).is_file():
            raise SetupError(f"NeoForge installer failed (exit {result.returncode}), see installer-output.log")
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
    for name in ("SIGTERM", "SIGHUP"):
        if hasattr(signal, name):
            signal.signal(getattr(signal, name), signal.SIG_IGN)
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


def run_server(command, server_dir, timeout):
    log("starting: " + " ".join(command))
    log_path = server_dir / "smoke.log"
    process = subprocess.Popen(
        command, cwd=server_dir, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        text=True, encoding="utf-8", errors="replace", bufsize=1, start_new_session=(os.name != "nt"))
    try:
        lines = queue.Queue()

        def read_output():
            for output_line in process.stdout:
                lines.put(output_line)
            lines.put(None)

        threading.Thread(target=read_output, daemon=True).start()
        with open(log_path, "w", encoding="utf-8") as server_log:
            def echo(text):
                server_log.write(text)
                sys.stdout.write(text)
                sys.stdout.flush()

            deadline = time.monotonic() + timeout
            while True:
                remaining = deadline - time.monotonic()
                if remaining <= 0:
                    log(f"FAIL: no '{DONE_MARKER}' within {timeout} s (log: {log_path})")
                    return 1
                try:
                    line = lines.get(timeout=min(remaining, 1.0))
                except queue.Empty:
                    continue
                if line is None:
                    log(f"FAIL: server exited with code {process.wait()} before '{DONE_MARKER}' (log: {log_path})")
                    return 1
                echo(line)
                marker = failure_marker(line)
                if marker is not None:
                    # Keep a few seconds of output so the stack trace is in the log.
                    context_deadline = time.monotonic() + 5
                    while time.monotonic() < context_deadline:
                        try:
                            extra = lines.get(timeout=0.5)
                        except queue.Empty:
                            continue
                        if extra is None:
                            break
                        echo(extra)
                    log(f"FAIL: {marker}: {line.strip()} (log: {log_path})")
                    return 1
                if DONE_MARKER in line:
                    log(f"PASS: server reached '{DONE_MARKER}' (log: {log_path})")
                    try:
                        process.stdin.write("stop\n")
                        process.stdin.flush()
                        process.wait(timeout=60)
                    except (OSError, subprocess.TimeoutExpired):
                        pass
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


def main():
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
    args = parser.parse_args()
    if args.check_log is not None:
        return check_log(args.check_log)
    missing = [name for name in ("loader", "mc", "jar") if getattr(args, name) is None]
    if missing:
        parser.error("the following arguments are required: " + ", ".join("--" + name for name in missing))
    for name in ("SIGTERM", "SIGHUP"):
        if hasattr(signal, name):
            signal.signal(getattr(signal, name), exit_on_signal)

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
