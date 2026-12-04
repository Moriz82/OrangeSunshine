import sys
import tempfile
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


if __name__ == "__main__":
    unittest.main()
