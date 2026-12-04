#!/usr/bin/env python3
"""Production client smoke test for a release jar.

Runs the real client of a loader from the release jar in a vanilla launcher layout, joins a
singleplayer world and watches the log:

1. The production server smoke (prod_server_smoke.py) runs first with the same jar. Its world,
   with the villagers of the villager window, becomes the singleplayer world "os_smoke".
2. The launcher layout in build/prod-smoke/cache/launcher/ gets the vanilla client, its
   libraries and assets from Mojang (SHA-1 checked), and the loader:
   - Fabric: the Fabric Loader client profile from meta.fabricmc.net (libraries from
     maven.fabricmc.net) and Fabric API from Modrinth (SHA-512 checked) in the mods folder.
   - NeoForge: the installer from maven.neoforged.net (SHA-256 checked), run with
     --install-client, and its client profile.
   Asset objects are hard-linked (or copied) from --asset-source stores, for example the Loom
   and NeoForm runtime asset caches in the Gradle user home, after a SHA-1 check of each
   object. Missing objects are downloaded.
3. The client starts in build/prod-smoke/client-<loader>/ as an offline player with
   --quickPlaySingleplayer os_smoke and --offlineDeveloperMode (no Mojang account services).
   The smoke waits for the mod client markers (CLIENT_MARKERS), the shader line with every
   registered post shader loaded and the world join, keeps the client running --settle seconds,
   then stops it with SIGTERM.

Exit codes: 0 pass; 1 when a failure line appears at any time (the client rules in
CLIENT_FAILURES and the server smoke rules), when the client exits early or on a timeout;
2 when the setup fails; the exit code of the server smoke when that fails. The client opens a
window, so it needs a display (on headless Linux run it under xvfb-run). After SIGTERM the
client's Log4j is already shut down, so the shutdown itself prints almost nothing to check.

  python3 -I dev-tools/prod-smoke/prod_client_smoke.py --loader fabric --mc 1.21.11 --jar <path>

--check-log <file> applies the client log rules to a saved log. --dev selects the rules of the
dev client smoke (dev-tools/run_client_smoke.sh): no world join, no server smoke line rules.
  python3 -I dev-tools/prod-smoke/prod_client_smoke.py --check-log build/smoke/client_smoke_fabric.log --dev
"""

import argparse
import concurrent.futures
import hashlib
import json
import os
import platform
import re
import shutil
import subprocess
import sys
import time
import uuid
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

VERSION_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
ASSET_OBJECTS = "https://resources.download.minecraft.net"
WORLD = "os_smoke"
PLAYER = "Smoke"
# Launcher features the smoke turns on: join the world at once, a small window.
FEATURES = {"is_quick_play_singleplayer": True, "has_custom_resolution": True}
WINDOW = ("854", "480")
OPTIONS = (
    "onboardAccessibility:false",
    "pauseOnLostFocus:false",
    "narrator:0",
    "tutorialStep:none",
    "joinedFirstServer:true",
    "skipMultiplayerWarning:true",
    "renderDistance:4",
    "simulationDistance:5",
    "maxFps:60",
    "fullscreen:false",
    "soundCategory_master:0.0",
)
RESET_PATHS = ("saves", "logs", "crash-reports", "config", "mods", "natives", "options.txt", "smoke.log")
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


def current_os():
    """The OS name of the launcher rules."""
    return {"darwin": "osx", "win32": "windows"}.get(sys.platform, "linux")


def current_arch():
    machine = platform.machine().lower()
    return {"amd64": "x86_64", "aarch64": "arm64", "i386": "x86", "i686": "x86"}.get(machine, machine)


def rule_matches(rule, os_name, arch, features):
    os_rule = rule.get("os", {})
    if "name" in os_rule and os_rule["name"] != os_name:
        return False
    if "arch" in os_rule and os_rule["arch"] != arch:
        return False
    if "version" in os_rule and not re.search(os_rule["version"], platform.release()):
        return False
    return all(features.get(name, False) == value for name, value in rule.get("features", {}).items())


def rules_allow(rules, os_name, arch, features):
    """Launcher rules: no rules allow, else the last matching rule decides (nothing matches: disallow)."""
    if not rules:
        return True
    allowed = False
    for rule in rules:
        if rule_matches(rule, os_name, arch, features):
            allowed = rule["action"] == "allow"
    return allowed


def maven_path(name):
    """The repository path of "group:artifact:version[:classifier][@extension]"."""
    coordinates, _, extension = name.partition("@")
    group, artifact, version, *classifier = coordinates.split(":")
    file_name = f"{artifact}-{version}" + "".join("-" + c for c in classifier) + "." + (extension or "jar")
    return "/".join(group.split(".") + [artifact, version, file_name])


def library_key(library):
    group, artifact, _version, *classifier = library["name"].partition("@")[0].split(":")
    return (group, artifact, *classifier)


def merge_profiles(child, parent):
    """A loader profile on top of the vanilla version it inherits from, as a launcher merges them.

    The loader libraries come first. A parent library with the same group, artifact and
    classifier as a loader library is dropped. The arguments of the parent come first.
    """
    merged = dict(parent)
    merged.update({key: value for key, value in child.items() if key not in ("libraries", "arguments", "inheritsFrom")})
    seen = set()
    merged["libraries"] = []
    for library in child.get("libraries", []) + parent.get("libraries", []):
        key = library_key(library)
        if key not in seen:
            seen.add(key)
            merged["libraries"].append(library)
    merged["arguments"] = {kind: parent.get("arguments", {}).get(kind, []) + child.get("arguments", {}).get(kind, [])
                           for kind in ("game", "jvm")}
    merged["jar"] = child.get("jar") or parent.get("jar") or parent["id"]
    return merged


def library_downloads(profile, os_name, arch):
    """(path in the libraries folder, URL, SHA-1 or None) for each library the rules allow."""
    downloads = []
    for library in profile["libraries"]:
        if not rules_allow(library.get("rules"), os_name, arch, {}):
            continue
        artifact = library.get("downloads", {}).get("artifact")
        if artifact is not None:
            downloads.append((artifact["path"], artifact["url"], artifact.get("sha1")))
        elif "url" in library:
            path = maven_path(library["name"])
            downloads.append((path, library["url"].rstrip("/") + "/" + path, library.get("sha1")))
        else:
            raise server_smoke.SetupError(f"library {library['name']} has no download")
    return downloads


def substitute(text, variables):
    def value(match):
        name = match.group(1)
        if name not in variables:
            raise server_smoke.SetupError(f"no value for ${{{name}}} in the launch arguments")
        return variables[name]
    return re.sub(r"\$\{(\w+)\}", value, text)


def launch_command(profile, java, jvm_extra, variables, os_name, arch, features):
    """java, the extra JVM arguments, the profile JVM arguments, the main class and the game arguments."""
    def expand(arguments):
        expanded = []
        for argument in arguments:
            if isinstance(argument, str):
                expanded.append(argument)
            elif rules_allow(argument.get("rules"), os_name, arch, features):
                value = argument["value"]
                expanded.extend([value] if isinstance(value, str) else value)
        return [substitute(argument, variables) for argument in expanded]

    arguments = profile["arguments"]
    return [java, *jvm_extra, *expand(arguments["jvm"]), profile["mainClass"], *expand(arguments["game"])]


def offline_uuid(name):
    """The offline player UUID, as java.util.UUID.nameUUIDFromBytes("OfflinePlayer:" + name)."""
    return str(uuid.UUID(bytes=hashlib.md5(f"OfflinePlayer:{name}".encode("utf-8")).digest(), version=3))


def write_options(game_dir):
    (game_dir / "options.txt").write_text("\n".join(OPTIONS) + "\n", encoding="utf-8")


def link_assets(index, objects_dir, sources):
    """Fills objects_dir from the asset stores in sources. Returns the (hash, size) pairs still missing.

    An object that is already there with the right size stays. An object from a store is linked
    (or copied) only when its SHA-1 matches.
    """
    missing = []
    for digest, size in dict((obj["hash"], obj["size"]) for obj in index["objects"].values()).items():
        dest = objects_dir / digest[:2] / digest
        if dest.is_file() and dest.stat().st_size == size:
            continue
        for source in sources:
            candidate = Path(source) / "objects" / digest[:2] / digest
            if (candidate.is_file() and candidate.stat().st_size == size
                    and server_smoke.file_digest(candidate, "sha1") == digest):
                dest.parent.mkdir(parents=True, exist_ok=True)
                if dest.exists():
                    dest.unlink()
                try:
                    os.link(candidate, dest)
                except OSError:
                    shutil.copy2(candidate, dest)
                break
        else:
            missing.append((digest, size))
    return missing


def require_https(url):
    if not url.startswith("https://"):
        raise server_smoke.SetupError(f"refusing a download that is not HTTPS: {url}")
    return url


def install_vanilla(mc, launcher):
    """Puts the version JSON and the client jar of Minecraft mc in launcher/versions/<mc>/. Returns the JSON."""
    manifest = server_smoke.http_json(VERSION_MANIFEST)
    entry = next((v for v in manifest["versions"] if v["id"] == mc), None)
    if entry is None:
        raise server_smoke.SetupError(f"Minecraft {mc} is not in the version manifest")
    version_dir = launcher / "versions" / mc
    json_path = server_smoke.download(require_https(entry["url"]), version_dir / f"{mc}.json", "sha1", entry["sha1"])
    version = json.loads(json_path.read_text(encoding="utf-8"))
    client = version["downloads"]["client"]
    server_smoke.download(require_https(client["url"]), version_dir / f"{mc}.jar", "sha1", client["sha1"])
    return version


def install_assets(version, launcher, sources):
    index_info = version["assetIndex"]
    assets = launcher / "assets"
    index_path = server_smoke.download(require_https(index_info["url"]), assets / "indexes" / f"{index_info['id']}.json",
                                       "sha1", index_info["sha1"])
    index = json.loads(index_path.read_text(encoding="utf-8"))
    missing = link_assets(index, assets / "objects", sources)
    log(f"assets {index_info['id']}: {len(index['objects'])} entries, {len(missing)} objects to download")

    def fetch(item):
        digest, _size = item
        url = f"{ASSET_OBJECTS}/{digest[:2]}/{digest}"
        server_smoke.download(url, assets / "objects" / digest[:2] / digest, "sha1", digest, quiet=True)

    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        list(pool.map(fetch, missing))


def install_libraries(profile, launcher):
    """Downloads the libraries the rules allow (SHA-1 checked). Returns their paths in classpath order."""
    paths = []
    downloaded = 0
    for path, url, sha1 in library_downloads(profile, current_os(), current_arch()):
        dest = launcher / "libraries" / path
        if not url:
            # An installer-generated library: the NeoForge installer has put it there.
            if not dest.is_file():
                raise server_smoke.SetupError(f"{path} has no download URL and is not installed")
        else:
            if sha1 is None:
                # Fabric meta lists no hash for fabric-loader and intermediary. Maven publishes one.
                sha1 = server_smoke.http_get(require_https(url) + ".sha1").decode("ascii").split()[0].lower()
            if not (dest.is_file() and server_smoke.file_digest(dest, "sha1") == sha1):
                downloaded += 1
            server_smoke.download(require_https(url), dest, "sha1", sha1, quiet=True)
        paths.append(str(dest))
    log(f"libraries: {len(paths)} on the classpath, {downloaded} downloaded")
    return paths


def prepare_fabric_client(args, launcher, cache, game_dir):
    loader = server_smoke.fabric_loader_version(args.mc, args.loader_version)
    profile = server_smoke.http_json(f"{server_smoke.FABRIC_META}/versions/loader/{args.mc}/{loader}/profile/json")
    profile_dir = launcher / "versions" / profile["id"]
    profile_dir.mkdir(parents=True, exist_ok=True)
    (profile_dir / f"{profile['id']}.json").write_text(json.dumps(profile, indent=2), encoding="utf-8")
    api = server_smoke.fabric_api(args.mc, args.fabric_api_version, cache)
    shutil.copy2(api, game_dir / "mods" / api.name)
    log(f"Fabric Loader {loader} client profile {profile['id']}")
    return profile


def prepare_neoforge_client(args, launcher, cache):
    version, installer = server_smoke.neoforge_installer(args.mc, args.loader_version, cache)
    profile_id = f"neoforge-{version}"
    profile_path = launcher / "versions" / profile_id / f"{profile_id}.json"
    if not profile_path.is_file():
        # The installer wants a launcher folder with a profile list.
        profiles = launcher / "launcher_profiles.json"
        if not profiles.is_file():
            profiles.write_text('{"profiles": {}}\n', encoding="utf-8")
        log(f"installing the NeoForge {version} client into {launcher}")
        result = subprocess.run([args.java, "-jar", str(installer), "--install-client", str(launcher)],
                                cwd=launcher, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                text=True, encoding="utf-8", errors="replace", timeout=900)
        (launcher / "neoforge-installer-output.log").write_text(result.stdout, encoding="utf-8")
        if result.returncode != 0 or not profile_path.is_file():
            raise server_smoke.SetupError(
                f"NeoForge installer failed (exit {result.returncode}), see {launcher / 'neoforge-installer-output.log'}")
    log(f"NeoForge {version} client profile {profile_id}")
    return json.loads(profile_path.read_text(encoding="utf-8"))


def reset_game_dir(game_dir):
    game_dir.mkdir(parents=True, exist_ok=True)
    for name in RESET_PATHS:
        path = game_dir / name
        if path.is_dir():
            shutil.rmtree(path)
        elif path.exists():
            path.unlink()
    for name in ("mods", "saves", "natives"):
        (game_dir / name).mkdir()


def run_client(command, game_dir, timeout, settle, stop_timeout=30):
    """Starts the client, waits for every marker and the world join, lets it run settle seconds, stops it.

    Every line goes through the client rules (ClientLog) while the client starts, runs and stops.
    """
    log_path = game_dir / "smoke.log"
    client_log = ClientLog()
    process = subprocess.Popen(
        command, cwd=game_dir, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        text=True, encoding="utf-8", errors="replace", bufsize=1, start_new_session=(os.name != "nt"))
    try:
        with open(log_path, "w", encoding="utf-8") as client_output:
            session = server_smoke.ServerSession(process, client_output, check=client_log.feed)
            try:
                deadline = time.monotonic() + timeout
                while client_log.missing():
                    line = session.take(deadline)
                    if line is session.TIMEOUT:
                        raise server_smoke.SmokeFailure(f"no {', '.join(client_log.missing())} within {timeout} s")
                    if line is None:
                        raise server_smoke.SmokeFailure(
                            f"client exited with code {process.wait()} before {', '.join(client_log.missing())}")
                log(f"markers and world join seen, the client keeps running for {settle} s")
                session.pump(settle, time.monotonic() + settle, "the settle time")
                log("stopping the client (SIGTERM)")
                server_smoke.stop_process(process)
                stop_deadline = time.monotonic() + stop_timeout
                while session.take(stop_deadline) not in (None, session.TIMEOUT):
                    pass
            except server_smoke.SmokeFailure as failure:
                log(f"FAIL: {failure} (log: {log_path})")
                return 1
        problems = client_log.problems()
        for problem in problems:
            log(f"FAIL: {problem} (log: {log_path})")
        if problems:
            return 1
        loaded, registered = client_log.shaders
        log(f"PASS: {', '.join(sorted(client_log.seen))}, {loaded} of {registered} post shaders, "
            f"no failure line (log: {log_path})")
        return 0
    finally:
        server_smoke.stop_process(process)


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--loader", choices=["fabric", "neoforge"])
    parser.add_argument("--mc", help="Minecraft version, for example 1.21.11")
    parser.add_argument("--jar", type=Path, help="the release jar to test")
    parser.add_argument("--check-log", type=Path, help="check a saved client log instead of starting a client")
    parser.add_argument("--dev", action="store_true", help="with --check-log: the dev client smoke rules")
    parser.add_argument("--loader-version", help="Fabric Loader or NeoForge version (default: newest stable)")
    parser.add_argument("--fabric-api-version", help="Fabric API version on Modrinth (default: newest for --mc)")
    parser.add_argument("--java", default=server_smoke.default_java(), help="java executable (default: $JAVA_HOME/bin/java)")
    parser.add_argument("--asset-source", type=Path, action="append", default=[],
                        help="an asset store with an objects/ folder to link verified objects from (repeatable)")
    parser.add_argument("--timeout", type=int, default=600, help="seconds to wait for the markers and the world join")
    parser.add_argument("--settle", type=int, default=20, help="seconds the client keeps running after that")
    parser.add_argument("--xmx", default="4G", help="client heap size (default 4G)")
    parser.add_argument("--work-dir", type=Path, default=server_smoke.ROOT / "build" / "prod-smoke")
    return parser


def smoke(args):
    jar = args.jar.resolve()
    if not jar.is_file():
        log(f"release jar not found: {jar}")
        return 2
    work_dir = args.work_dir.resolve()
    cache = work_dir / "cache"
    launcher = cache / "launcher"
    game_dir = work_dir / f"client-{args.loader}"

    log("step 1: the production server smoke creates the world")
    server_args = ["--loader", args.loader, "--mc", args.mc, "--jar", str(jar), "--java", args.java,
                   "--work-dir", str(work_dir)]
    if args.loader_version:
        server_args += ["--loader-version", args.loader_version]
    if args.fabric_api_version:
        server_args += ["--fabric-api-version", args.fabric_api_version]
    code = server_smoke.smoke(server_smoke.build_parser().parse_args(server_args))
    if code != 0:
        log(f"FAIL: the production server smoke failed (exit {code}), so the client has no world")
        return code

    log("step 2: the launcher layout")
    try:
        reset_game_dir(game_dir)
        shutil.copytree(work_dir / args.loader / "world", game_dir / "saves" / WORLD)
        launcher.mkdir(parents=True, exist_ok=True)
        vanilla = install_vanilla(args.mc, launcher)
        install_assets(vanilla, launcher, args.asset_source)
        if args.loader == "fabric":
            loader_profile = prepare_fabric_client(args, launcher, cache, game_dir)
        else:
            loader_profile = prepare_neoforge_client(args, launcher, cache)
        if loader_profile.get("inheritsFrom") != args.mc:
            raise server_smoke.SetupError(f"{loader_profile['id']} inherits from {loader_profile.get('inheritsFrom')}, not {args.mc}")
        shutil.copy2(jar, game_dir / "mods" / jar.name)
        profile = merge_profiles(loader_profile, vanilla)
        classpath = install_libraries(profile, launcher)
        classpath.append(str(launcher / "versions" / profile["jar"] / f"{profile['jar']}.jar"))
        write_options(game_dir)
        variables = {
            "auth_player_name": PLAYER,
            "auth_uuid": offline_uuid(PLAYER),
            "auth_access_token": "0",
            "auth_xuid": "0",
            "clientid": "0",
            "version_name": profile["id"],
            "version_type": profile.get("type", "release"),
            "game_directory": str(game_dir),
            "assets_root": str(launcher / "assets"),
            "assets_index_name": profile["assetIndex"]["id"],
            "library_directory": str(launcher / "libraries"),
            "natives_directory": str(game_dir / "natives"),
            "classpath": os.pathsep.join(classpath),
            "classpath_separator": os.pathsep,
            "launcher_name": "prod-client-smoke",
            "launcher_version": "1",
            "resolution_width": WINDOW[0],
            "resolution_height": WINDOW[1],
            "quickPlaySingleplayer": WORLD,
        }
        command = launch_command(profile, args.java, [f"-Xmx{args.xmx}"], variables,
                                 current_os(), current_arch(), FEATURES)
        command.append("--offlineDeveloperMode")
    except server_smoke.SetupError as error:
        log(f"SETUP FAILED: {error}")
        return 2

    log(f"step 3: the {args.loader} client with {jar.name} joins '{WORLD}'")
    shown = [f"<{len(classpath)} classpath entries>" if part == variables["classpath"] else part for part in command]
    log("starting: " + " ".join(shown))
    return run_client(command, game_dir, args.timeout, args.settle)


def main():
    parser = build_parser()
    args = parser.parse_args()
    if args.check_log is not None:
        return check_log(args.check_log, dev=args.dev)
    missing = [name for name in ("loader", "mc", "jar") if getattr(args, name) is None]
    if missing:
        parser.error("the following arguments are required: " + ", ".join("--" + name for name in missing))
    server_smoke.exit_on_signals()
    return smoke(args)


if __name__ == "__main__":
    sys.exit(main())
