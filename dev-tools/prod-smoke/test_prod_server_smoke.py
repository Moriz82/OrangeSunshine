import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import prod_server_smoke as smoke  # noqa: E402

# Log lines in the formats the two loaders print. Fabric keeps the vanilla layout
# ("[time] [thread/LEVEL]: message"), NeoForge adds the logger ("[time] [thread/LEVEL] [logger/]: message").
FABRIC_START = "[14:02:01] [main/INFO]: Loading Minecraft 1.21.11 with Fabric Loader 0.20.1\n"
DONE = "[14:02:09] [Server thread/INFO]: Done (7.912s)! For help, type \"help\"\n"
NEOFORGE_DONE = "[03Dec2026 14:02:09.001] [Server thread/INFO] [minecraft/DedicatedServer]: Done (7.912s)! For help, type \"help\"\n"

FIXTURES = {
    # Existing rules.
    "ERROR log line": "[14:02:05] [Server thread/ERROR]: Failed to load something\n",
    "stack trace": "java.lang.IllegalStateException: broken\n",
    "NoClassDefFoundError": "[14:02:05] [main/WARN]: caught java.lang.NoClassDefFoundError: moriz/orangesunshine/test/PSGameTests\n",
    "Mixin apply failed": "[03Dec2026 14:02:05.000] [main/WARN] [mixin/]: Mixin apply failed orangesunshine.mixin.json:MixinEntity -> net.minecraft.world.entity.Entity\n",
    # [STDERR] lines that carry an exception or a stack frame (vanilla LoggedPrintStream, NeoForge STDERR logger).
    "STDERR exception": "[14:02:05] [Server thread/INFO]: [STDERR]: java.lang.IllegalStateException: villager brain\n",
    "STDERR stack frame": "[14:02:05] [Server thread/INFO]: [STDERR]: \tat net.minecraft.class_1646.method_5958(class_1646.java:42)\n",
    "NeoForge STDERR exception": "[03Dec2026 14:02:05.000] [Server thread/INFO] [STDERR/]: [java.lang.Throwable:printStackTrace:662]: java.lang.IllegalStateException: villager brain\n",
    # Mixin failures that Mixin logs at WARN.
    "Mixin apply for mod failed": "[14:02:05] [main/WARN]: Mixin apply for mod orangesunshine failed orangesunshine.mixin.json:MixinVillagerTaskListProvider from mod orangesunshine -> net.minecraft.class_4129: org.spongepowered.asm.mixin.injection.throwables.InvalidInjectionException Critical injection failure\n",
    "Mixin target not found": "[14:02:05] [main/WARN]: @Mixin target net.minecraft.class_9999 was not found orangesunshine.mixin.json:MixinVillagerTaskListProvider from mod orangesunshine\n",
}

# Lines that must not fail the smoke.
HARMLESS = [
    "[14:02:05] [main/INFO]: [STDERR]: SLF4J: No SLF4J providers were found.\n",
    "[14:02:05] [Server thread/WARN]: Can't keep up! Is the server overloaded? Running 2001ms or 40 ticks behind\n",
    "[14:02:05] [main/WARN]: Reference map 'orangesunshine.refmap.json' for orangesunshine.mixin.json could not be read. If this is a development environment you can ignore this message\n",
    "[14:02:05] [main/INFO]: An INFO line may name java.lang.IllegalStateException without failing\n",
]


def write_log(directory, text):
    path = Path(directory) / "smoke.log"
    path.write_text(text, encoding="utf-8")
    return path


class CheckLogTest(unittest.TestCase):
    def check(self, text):
        with tempfile.TemporaryDirectory() as d:
            return smoke.check_log(write_log(d, text))

    def test_done_without_failure_passes(self):
        self.assertEqual(self.check(FABRIC_START + DONE), 0)
        self.assertEqual(self.check(NEOFORGE_DONE), 0)

    def test_missing_done_fails(self):
        self.assertEqual(self.check(FABRIC_START), 1)

    def test_each_failure_line_fails_before_done(self):
        for name, line in FIXTURES.items():
            with self.subTest(name):
                self.assertEqual(self.check(FABRIC_START + line + DONE), 1)

    def test_each_failure_line_fails_after_done(self):
        # The run goes on after "Done (" (villager window, shutdown), so the whole log counts.
        for name, line in FIXTURES.items():
            with self.subTest(name):
                self.assertEqual(self.check(FABRIC_START + DONE + line), 1)

    def test_harmless_lines_pass(self):
        for line in HARMLESS:
            with self.subTest(line):
                self.assertEqual(self.check(FABRIC_START + line + DONE), 0)
                self.assertIsNone(smoke.failure_marker(line))

    def test_new_rules_have_their_own_names(self):
        self.assertEqual(smoke.failure_marker(FIXTURES["STDERR exception"]), "STDERR exception")
        self.assertEqual(smoke.failure_marker(FIXTURES["STDERR stack frame"]), "STDERR exception")
        self.assertEqual(smoke.failure_marker(FIXTURES["NeoForge STDERR exception"]), "STDERR exception")
        self.assertEqual(smoke.failure_marker(FIXTURES["Mixin apply for mod failed"]), "Mixin apply failed")
        self.assertEqual(smoke.failure_marker(FIXTURES["Mixin target not found"]), "Mixin target not found")


if __name__ == "__main__":
    unittest.main()
