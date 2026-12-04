import hashlib
import os
import sys
import tempfile
import time
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import prod_client_smoke as client  # noqa: E402

# A complete production client log in the Fabric layout ("[time] [thread/LEVEL] (logger) message").
FABRIC = """\
[19:31:40] [main/INFO] (FabricLoader/GameProvider) Loading Minecraft 1.21.11 with Fabric Loader 0.20.1
[19:31:44] [Render thread/INFO] (OrangeSunshine) [OrangeSunshine] RENDERERS_OK
[19:31:44] [Render thread/INFO] (OrangeSunshine) [OrangeSunshine] PARTICLES_OK
[19:31:44] [Render thread/INFO] (OrangeSunshine) [OrangeSunshine] SHADERS_OK
[19:31:44] [Render thread/INFO] (OrangeSunshine) [OrangeSunshine] CLIENT_SMOKE_OK — client bootstrap finished
[19:31:47] [Render thread/INFO] (OrangeSunshine) [OrangeSunshine] ENTITY_RENDERER_CHECK_OK 2 entity types have a renderer: [orangesunshine:molotov_cocktail, orangesunshine:reality_rift]
[19:31:47] [Render thread/INFO] (ShaderLoader) [OrangeSunshine] Post-effect shader pipeline: 9 of 9 shaders loaded
[19:31:55] [Server thread/INFO] (Minecraft) Smoke joined the game
"""

# The same in the NeoForge layout ("[time] [thread/LEVEL] [logger/]: message").
NEOFORGE = """\
[19:32:17] [Render thread/INFO] [mo.or.OrangeSunshine/]: [OrangeSunshine] RENDERERS_OK
[19:32:17] [Render thread/INFO] [mo.or.OrangeSunshine/]: [OrangeSunshine] PARTICLES_OK
[19:32:17] [Render thread/INFO] [mo.or.OrangeSunshine/]: [OrangeSunshine] SHADERS_OK
[19:32:18] [resourceLoad/INFO] [mo.or.OrangeSunshine/]: [OrangeSunshine] CLIENT_SMOKE_OK -- NeoForge client registrations applied: [RegisterParticleProvidersEvent: 12 applied]
[19:32:19] [Render thread/INFO] [mo.or.cl.re.sh.ShaderLoader/]: [OrangeSunshine] Post-effect shader pipeline: 9 of 9 shaders loaded
[19:32:19] [Render thread/INFO] [mo.or.OrangeSunshine/]: [OrangeSunshine] ENTITY_RENDERER_CHECK_OK 2 entity types have a renderer: [orangesunshine:molotov_cocktail, orangesunshine:reality_rift]
[19:32:30] [Server thread/INFO] [minecraft/MinecraftServer]: Smoke joined the game
"""

WORLD_LINE = "[19:31:55] [Server thread/INFO] (Minecraft) Smoke joined the game\n"


def check(text, dev=False):
    with tempfile.TemporaryDirectory() as d:
        path = Path(d) / "client.log"
        path.write_text(text, encoding="utf-8")
        return client.check_log(path, dev=dev)


class ClientLogTest(unittest.TestCase):
    def test_complete_logs_pass(self):
        self.assertEqual(check(FABRIC), 0)
        self.assertEqual(check(NEOFORGE), 0)

    def test_production_needs_the_world_join(self):
        self.assertEqual(check(FABRIC.replace(WORLD_LINE, "")), 1)
        # The dev smoke stops at the title screen.
        self.assertEqual(check(FABRIC.replace(WORLD_LINE, ""), dev=True), 0)

    def test_each_marker_is_required(self):
        for marker in ("RENDERERS_OK", "PARTICLES_OK", "SHADERS_OK", "CLIENT_SMOKE_OK", "ENTITY_RENDERER_CHECK_OK",
                       "Post-effect shader pipeline"):
            with self.subTest(marker):
                text = "".join(line + "\n" for line in FABRIC.splitlines() if marker not in line)
                self.assertEqual(check(text), 1)
                self.assertEqual(check(text, dev=True), 1)

    def test_every_registered_shader_must_load(self):
        # ShaderLoader names both counts, so the smoke keeps no copy of the shader count.
        self.assertEqual(check(FABRIC.replace("9 of 9", "8 of 9")), 1)
        self.assertEqual(check(FABRIC.replace("9 of 9", "0 of 0")), 1)
        self.assertEqual(check(FABRIC.replace("9 of 9 shaders", "9 shaders")), 1)

    def test_client_failure_lines_fail_both_modes(self):
        lines = (
            "[19:31:48] [Render thread/ERROR] (OrangeSunshine) [OrangeSunshine] ENTITY_RENDERER_CHECK_FAIL no renderer for [orangesunshine:x]\n",
            "[19:32:18] [resourceLoad/ERROR] [mo.or.OrangeSunshine/]: [OrangeSunshine] CLIENT_SMOKE_FAIL -- NeoForge client registrations not applied: [RegisterMenuScreensEvent: not fired, 7 queued]\n",
            "[19:31:48] [Render thread/INFO] (Minecraft) #@!@# Game crashed! Crash report saved to: crash-reports/x.txt\n",
            "[19:31:48] [Render thread/WARN] (Minecraft) Buffer needs USAGE_COPY_DST to be a destination for a copy\n",
        )
        for line in lines:
            with self.subTest(line):
                self.assertEqual(check(FABRIC + line), 1)
                self.assertEqual(check(FABRIC + line, dev=True), 1)

    def test_production_fails_on_server_smoke_failure_lines(self):
        lines = (
            "[19:31:45] [Render thread/ERROR] (Minecraft) Something broke\n",
            "[19:31:45] [main/WARN] (mixin) Mixin apply for mod orangesunshine failed orangesunshine.mixin.json:client.MixinCamera from mod orangesunshine -> net.minecraft.class_4184: x\n",
            "[19:31:45] [Render thread/INFO] (Minecraft) [STDERR]: java.lang.NullPointerException: renderer\n",
        )
        for line in lines:
            with self.subTest(line):
                self.assertEqual(check(FABRIC + line), 1)
                # The dev smoke keeps its earlier rules.
                self.assertEqual(check(FABRIC + line, dev=True), 0)


# A vanilla version JSON and a loader profile that inherits from it, cut down to the cases the
# launcher must handle: OS and architecture rules, feature rules, a library that both declare.
VANILLA = {
    "id": "1.21.11",
    "type": "release",
    "mainClass": "net.minecraft.client.main.Main",
    "assetIndex": {"id": "29", "sha1": "c" * 40, "url": "https://piston-meta.mojang.com/v1/packages/x/29.json"},
    "arguments": {
        "game": [
            "--username", "${auth_player_name}",
            {"rules": [{"action": "allow", "features": {"is_demo_user": True}}], "value": "--demo"},
            {"rules": [{"action": "allow", "features": {"is_quick_play_singleplayer": True}}],
             "value": ["--quickPlaySingleplayer", "${quickPlaySingleplayer}"]},
        ],
        "jvm": [
            {"rules": [{"action": "allow", "os": {"name": "osx"}}], "value": ["-XstartOnFirstThread"]},
            {"rules": [{"action": "allow", "os": {"arch": "x86"}}], "value": ["-Xss1M"]},
            "-Djava.library.path=${natives_directory}",
            "-cp", "${classpath}",
        ],
    },
    "libraries": [
        {"name": "org.lwjgl:lwjgl:3.3.3", "downloads": {"artifact": {
            "path": "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar", "sha1": "1" * 40, "size": 1,
            "url": "https://libraries.minecraft.net/org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar"}}},
        {"name": "org.lwjgl:lwjgl:3.3.3:natives-macos-arm64", "downloads": {"artifact": {
            "path": "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-macos-arm64.jar", "sha1": "2" * 40, "size": 1,
            "url": "https://libraries.minecraft.net/org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-macos-arm64.jar"}},
         "rules": [{"action": "allow", "os": {"name": "osx"}}]},
        {"name": "org.lwjgl:lwjgl:3.3.3:natives-linux", "downloads": {"artifact": {
            "path": "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-linux.jar", "sha1": "3" * 40, "size": 1,
            "url": "https://libraries.minecraft.net/org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-linux.jar"}},
         "rules": [{"action": "allow", "os": {"name": "linux"}}]},
        {"name": "org.ow2.asm:asm:9.6", "downloads": {"artifact": {
            "path": "org/ow2/asm/asm/9.6/asm-9.6.jar", "sha1": "4" * 40, "size": 1,
            "url": "https://libraries.minecraft.net/org/ow2/asm/asm/9.6/asm-9.6.jar"}}},
    ],
}

# The Fabric meta profile layout: maven coordinates with a repository URL, a hash only for some.
FABRIC_PROFILE = {
    "id": "fabric-loader-0.20.1-1.21.11",
    "inheritsFrom": "1.21.11",
    "mainClass": "net.fabricmc.loader.impl.launch.knot.KnotClient",
    "arguments": {"game": [], "jvm": ["-DFabricMcEmu= net.minecraft.client.main.Main "]},
    "libraries": [
        {"name": "org.ow2.asm:asm:9.10.1", "url": "https://maven.fabricmc.net/", "sha1": "5" * 40},
        {"name": "net.fabricmc:intermediary:1.21.11", "url": "https://maven.fabricmc.net/"},
    ],
}

QUICK_PLAY = {"is_quick_play_singleplayer": True}


def variables(**extra):
    values = {"auth_player_name": "Smoke", "quickPlaySingleplayer": "os_smoke", "natives_directory": "/game/natives",
              "classpath": "a.jar" + os.pathsep + "b.jar"}
    values.update(extra)
    return values


class RulesTest(unittest.TestCase):
    def test_no_rules_allow(self):
        self.assertTrue(client.rules_allow(None, "osx", "arm64", {}))
        self.assertTrue(client.rules_allow([], "linux", "x86_64", {}))

    def test_os_name(self):
        rules = [{"action": "allow", "os": {"name": "osx"}}]
        self.assertTrue(client.rules_allow(rules, "osx", "arm64", {}))
        self.assertFalse(client.rules_allow(rules, "linux", "x86_64", {}))

    def test_last_matching_rule_wins(self):
        rules = [{"action": "allow"}, {"action": "disallow", "os": {"name": "osx"}}]
        self.assertFalse(client.rules_allow(rules, "osx", "arm64", {}))
        self.assertTrue(client.rules_allow(rules, "windows", "x86_64", {}))

    def test_arch(self):
        rules = [{"action": "allow", "os": {"arch": "x86"}}]
        self.assertFalse(client.rules_allow(rules, "osx", "arm64", {}))
        self.assertTrue(client.rules_allow(rules, "windows", "x86", {}))

    def test_features(self):
        rules = [{"action": "allow", "features": {"is_quick_play_singleplayer": True}}]
        self.assertTrue(client.rules_allow(rules, "osx", "arm64", QUICK_PLAY))
        self.assertFalse(client.rules_allow(rules, "osx", "arm64", {}))


class ProfileTest(unittest.TestCase):
    def test_maven_path(self):
        self.assertEqual(client.maven_path("net.fabricmc:intermediary:1.21.11"),
                         "net/fabricmc/intermediary/1.21.11/intermediary-1.21.11.jar")
        self.assertEqual(client.maven_path("net.neoforged:mergetool:2.0.0:api"),
                         "net/neoforged/mergetool/2.0.0/mergetool-2.0.0-api.jar")
        self.assertEqual(client.maven_path("a.b:c:1@zip"), "a/b/c/1/c-1.zip")

    def test_merge_puts_the_loader_first_and_drops_duplicates(self):
        merged = client.merge_profiles(FABRIC_PROFILE, VANILLA)
        self.assertEqual([lib["name"] for lib in merged["libraries"]], [
            "org.ow2.asm:asm:9.10.1", "net.fabricmc:intermediary:1.21.11", "org.lwjgl:lwjgl:3.3.3",
            "org.lwjgl:lwjgl:3.3.3:natives-macos-arm64", "org.lwjgl:lwjgl:3.3.3:natives-linux"])
        self.assertEqual(merged["mainClass"], FABRIC_PROFILE["mainClass"])
        self.assertEqual(merged["id"], FABRIC_PROFILE["id"])
        self.assertEqual(merged["jar"], "1.21.11")
        self.assertEqual(merged["assetIndex"]["id"], "29")
        self.assertEqual(merged["arguments"]["jvm"][-1], "-DFabricMcEmu= net.minecraft.client.main.Main ")
        self.assertEqual(merged["arguments"]["game"], VANILLA["arguments"]["game"])

    def test_library_downloads_follow_the_rules(self):
        merged = client.merge_profiles(FABRIC_PROFILE, VANILLA)
        downloads = client.library_downloads(merged, "osx", "arm64")
        self.assertEqual(downloads, [
            ("org/ow2/asm/asm/9.10.1/asm-9.10.1.jar", "https://maven.fabricmc.net/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar", "5" * 40),
            ("net/fabricmc/intermediary/1.21.11/intermediary-1.21.11.jar",
             "https://maven.fabricmc.net/net/fabricmc/intermediary/1.21.11/intermediary-1.21.11.jar", None),
            ("org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar", "https://libraries.minecraft.net/org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar", "1" * 40),
            ("org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-macos-arm64.jar",
             "https://libraries.minecraft.net/org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-macos-arm64.jar", "2" * 40),
        ])

    def test_launch_command(self):
        merged = client.merge_profiles(FABRIC_PROFILE, VANILLA)
        command = client.launch_command(merged, "/jdk/bin/java", ["-Xmx4G"], variables(), "osx", "arm64", QUICK_PLAY)
        main = command.index(FABRIC_PROFILE["mainClass"])
        self.assertEqual(command[:2], ["/jdk/bin/java", "-Xmx4G"])
        jvm, game = command[2:main], command[main + 1:]
        self.assertIn("-XstartOnFirstThread", jvm)
        self.assertNotIn("-Xss1M", jvm)
        self.assertEqual(jvm[jvm.index("-cp") + 1], "a.jar" + os.pathsep + "b.jar")
        self.assertIn("-Djava.library.path=/game/natives", jvm)
        self.assertEqual(game, ["--username", "Smoke", "--quickPlaySingleplayer", "os_smoke"])

    def test_launch_command_without_the_feature_or_on_linux(self):
        merged = client.merge_profiles(FABRIC_PROFILE, VANILLA)
        command = client.launch_command(merged, "java", [], variables(), "linux", "x86_64", {})
        self.assertNotIn("-XstartOnFirstThread", command)
        self.assertNotIn("--quickPlaySingleplayer", command)

    def test_unknown_placeholder_fails(self):
        merged = client.merge_profiles(FABRIC_PROFILE, VANILLA)
        values = variables()
        del values["natives_directory"]
        with self.assertRaises(client.server_smoke.SetupError):
            client.launch_command(merged, "java", [], values, "osx", "arm64", QUICK_PLAY)

    def test_offline_uuid_matches_java(self):
        # java.util.UUID.nameUUIDFromBytes("OfflinePlayer:Smoke".getBytes(UTF_8)), as the vanilla server computes it.
        self.assertEqual(client.offline_uuid("Smoke"), "29ce51dd-0c61-3f2f-b62b-b6f22b2ff44b")

    def test_options_keep_the_client_quiet_and_running(self):
        with tempfile.TemporaryDirectory() as d:
            client.write_options(Path(d))
            options = (Path(d) / "options.txt").read_text(encoding="utf-8").splitlines()
        for option in ("onboardAccessibility:false", "pauseOnLostFocus:false", "soundCategory_master:0.0"):
            self.assertIn(option, options)


class AssetsTest(unittest.TestCase):
    def test_link_assets_verifies_each_source_object(self):
        good, bad = b"good object", b"bad object"
        good_hash, bad_hash = hashlib.sha1(good).hexdigest(), hashlib.sha1(bad).hexdigest()
        index = {"objects": {"minecraft/sounds/a.ogg": {"hash": good_hash, "size": len(good)},
                             "minecraft/lang/b.json": {"hash": bad_hash, "size": len(bad)}}}
        with tempfile.TemporaryDirectory() as d:
            source = Path(d) / "source"
            for digest, content in ((good_hash, good), (bad_hash, b"corrupted!")):
                path = source / "objects" / digest[:2] / digest
                path.parent.mkdir(parents=True)
                path.write_bytes(content)
            objects = Path(d) / "assets" / "objects"
            missing = client.link_assets(index, objects, [Path(d) / "no-such-store", source])
            self.assertEqual(missing, [(bad_hash, len(bad))])
            linked = objects / good_hash[:2] / good_hash
            self.assertEqual(linked.read_bytes(), good)
            self.assertFalse((objects / bad_hash[:2] / bad_hash).exists())
            # A second run keeps the object it has.
            self.assertEqual(client.link_assets(index, objects, []), [(bad_hash, len(bad))])



class SetupErrorTest(unittest.TestCase):
    """Setup problems end as SetupError (exit 2), not as a traceback."""

    def test_malformed_profile_json(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "neoforge-21.11.48.json"
            path.write_text('{"id": "neoforge-21.11.48", "libraries": [', encoding="utf-8")
            with self.assertRaises(client.server_smoke.SetupError):
                client.read_json(path)

    def test_malformed_downloaded_json(self):
        # The Fabric profile, the version manifest and the Modrinth answer come through http_json.
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "profile.json"
            path.write_text("<html>maintenance</html>", encoding="utf-8")
            with self.assertRaises(client.server_smoke.SetupError):
                client.server_smoke.http_json(path.as_uri())

    def test_installer_timeout(self):
        with tempfile.TemporaryDirectory() as d:
            installer = Path(d) / "slow-installer"
            installer.write_text("#!/bin/sh\nexec sleep 30\n", encoding="utf-8")
            installer.chmod(0o755)
            output_log = Path(d) / "installer-output.log"
            started = time.monotonic()
            with self.assertRaises(client.server_smoke.SetupError):
                client.server_smoke.run_installer([str(installer)], Path(d), output_log, timeout=0.5)
            self.assertLess(time.monotonic() - started, 10)
            self.assertTrue(output_log.is_file())


FAKE_CLIENT = Path(__file__).resolve().parent / "fake_client.py"


class RunClientTest(unittest.TestCase):
    """run_client against fake_client.py: markers, world join, settle time, then SIGTERM."""

    def run_fake(self, *options, timeout=20):
        with tempfile.TemporaryDirectory() as d:
            game_dir = Path(d)
            command = [sys.executable, "-I", str(FAKE_CLIENT), *options]
            started = time.monotonic()
            code = client.run_client(command, game_dir, timeout=timeout, settle=0.5, stop_timeout=5)
            return code, (game_dir / "smoke.log").read_text(encoding="utf-8"), time.monotonic() - started

    def test_complete_client_passes_and_is_stopped(self):
        code, client_log, _ = self.run_fake()
        self.assertEqual(code, 0)
        self.assertIn("joined the game", client_log)
        self.assertIn("fake client got SIGTERM", client_log)

    def test_fail_marker_fails_at_once(self):
        code, _, seconds = self.run_fake("--fail-marker")
        self.assertEqual(code, 1)
        self.assertLess(seconds, 15)

    def test_production_line_rules_apply(self):
        code, _, _ = self.run_fake("--stderr-exception")
        self.assertEqual(code, 1)

    def test_exit_before_the_world_join_fails(self):
        code, _, _ = self.run_fake("--exit-early")
        self.assertEqual(code, 1)

    def test_missing_world_join_times_out(self):
        code, _, _ = self.run_fake("--no-join", timeout=3)
        self.assertEqual(code, 1)

    def test_error_while_stopping_fails(self):
        code, client_log, _ = self.run_fake("--error-on-stop")
        self.assertEqual(code, 1)
        self.assertIn("fake client got SIGTERM", client_log)


if __name__ == "__main__":
    unittest.main()
