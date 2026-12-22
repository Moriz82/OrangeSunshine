import contextlib
import io
import re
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

# A NeoForge server on Linux: Netty reports at DEBUG that kqueue is not available, and the DebugFile
# appender of NeoForge fails to print that report. Copied from GitHub run 47945296754, frames shortened.
KQUEUE_REPORT = """\
2026-12-07T23:36:01.680878691Z Server thread ERROR An exception occurred processing Appender DebugFile
org.apache.logging.log4j.core.appender.AppenderLoggingException: java.lang.NoClassDefFoundError: Could not initialize class io.netty.channel.kqueue.Native
\tat org.apache.logging.log4j.core.config.AppenderControl.tryCallAppender(AppenderControl.java:164)
\tat io.netty.channel.kqueue.KQueue.<clinit>(KQueue.java:54)
Caused by: java.lang.NoClassDefFoundError: Could not initialize class io.netty.channel.kqueue.Native
\tat java.base/java.lang.Class.forName0(Native Method)
\t... 19 more
Caused by: java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: Only supported on OSX/BSD [in thread "Server thread"]
\tat io.netty.channel.kqueue.Native.loadNativeLibrary(Native.java:159)
\t... 6 more
"""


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

    def test_kqueue_report_on_linux_passes(self):
        self.assertEqual(self.check(FABRIC_START + KQUEUE_REPORT + DONE), 0)

    def test_lines_like_the_kqueue_report_still_fail(self):
        prefix = "org.apache.logging.log4j.core.appender.AppenderLoggingException: "
        for line in (
            prefix + "java.lang.NoClassDefFoundError: moriz/orangesunshine/item/PSItems",
            "Caused by: java.lang.NoClassDefFoundError: Could not initialize class moriz.orangesunshine.item.PSItems",
            "Caused by: java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: "
            'Registry is already frozen [in thread "Server thread"]',
            "[14:02:05] [main/WARN]: Could not initialize class io.netty.channel.kqueue.Native: "
            "java.lang.NoClassDefFoundError",
            # Only the whole line is allowed.
            'Exception in thread "main" ' + smoke.KQUEUE_UNAVAILABLE,
            prefix + smoke.KQUEUE_UNAVAILABLE + " in moriz.orangesunshine.OrangeSunshine",
            "Caused by: java.lang.ExceptionInInitializerError: Exception java.lang.IllegalStateException: "
            'Only supported on OSX/BSD [in thread "main"]',
        ):
            with self.subTest(line):
                self.assertEqual(self.check(FABRIC_START + KQUEUE_REPORT + line + "\n" + DONE), 1)

    def test_new_rules_have_their_own_names(self):
        self.assertEqual(smoke.failure_marker(FIXTURES["STDERR exception"]), "STDERR exception")
        self.assertEqual(smoke.failure_marker(FIXTURES["STDERR stack frame"]), "STDERR exception")
        self.assertEqual(smoke.failure_marker(FIXTURES["NeoForge STDERR exception"]), "STDERR exception")
        self.assertEqual(smoke.failure_marker(FIXTURES["Mixin apply for mod failed"]), "Mixin apply failed")
        self.assertEqual(smoke.failure_marker(FIXTURES["Mixin target not found"]), "Mixin target not found")


FAKE_SERVER = Path(__file__).resolve().parent / "fake_server.py"


class VillagerWindowTest(unittest.TestCase):
    """run_server against fake_server.py: "Done (", the villager window, then "stop"."""

    def run_fake(self, *options):
        with tempfile.TemporaryDirectory() as d:
            server_dir = Path(d)
            commands = server_dir / "commands.txt"
            command = [sys.executable, "-I", str(FAKE_SERVER), "--commands", str(commands), *options]
            code = smoke.run_server(command, server_dir, timeout=30, poll_seconds=0.01, window_timeout=3, stop_timeout=3)
            sent = commands.read_text(encoding="utf-8").splitlines() if commands.exists() else []
            return code, sent, (server_dir / "smoke.log").read_text(encoding="utf-8")

    def test_full_window_passes(self):
        code, sent, server_log = self.run_fake()
        self.assertEqual(code, 0)
        self.assertEqual(sent[0], "forceload add ~ ~")
        summons = [c for c in sent if c.startswith("summon minecraft:villager")]
        self.assertEqual(len(summons), 2)
        # One adult with a profession and 0 xp (the brain resets its job), one plain villager.
        self.assertIn('profession:"minecraft:farmer"', summons[0])
        self.assertIn("Xp:0", summons[0])
        self.assertNotIn("profession", summons[1])
        self.assertNotIn("Age:", " ".join(summons))
        self.assertTrue(any(c.startswith("data get entity") for c in sent))
        self.assertEqual(sent[-1], "stop")
        self.assertIn("Stopping the server", server_log)

    def test_waits_at_least_200_ticks(self):
        code, sent, server_log = self.run_fake("--ticks-per-query", "60")
        self.assertEqual(code, 0)
        times = [int(t) for t in re.findall(r"The time is (\d+)", server_log)]
        self.assertGreaterEqual(times[-1] - times[0], 200)

    def test_exception_in_window_fails(self):
        code, sent, _ = self.run_fake("--exception-after-summon")
        self.assertEqual(code, 1)

    def test_worker_that_keeps_its_job_fails(self):
        # The work-reset brain task never ran, so the window proved nothing.
        code, _, _ = self.run_fake("--worker-keeps-job")
        self.assertEqual(code, 1)

    def test_worker_spawned_without_profession_fails(self):
        # A worker without a profession has nothing to lose, so "minecraft:none" would prove
        # nothing. The window stops at the summon.
        with contextlib.redirect_stdout(io.StringIO()) as output:
            code, sent, _ = self.run_fake("--worker-plain")
        self.assertEqual(code, 1)
        self.assertFalse(any(c.startswith("data get entity") for c in sent))
        self.assertIn("not a Farmer", output.getvalue())

    def test_window_timeout_fails(self):
        code, _, _ = self.run_fake("--no-time")
        self.assertEqual(code, 1)

    def test_error_on_stop_fails(self):
        code, sent, _ = self.run_fake("--error-on-stop")
        self.assertEqual(code, 1)
        self.assertEqual(sent[-1], "stop")

    def test_exit_before_done_fails(self):
        code, sent, _ = self.run_fake("--no-done")
        self.assertEqual(code, 1)
        self.assertEqual(sent, [])


class ServerFilesTest(unittest.TestCase):
    def test_server_never_pauses(self):
        # An empty server pauses after pause-when-empty-seconds (default 60), and the game time
        # stops. The villager window runs with no player online.
        with tempfile.TemporaryDirectory() as d:
            smoke.write_server_files(Path(d), 25599)
            properties = (Path(d) / "server.properties").read_text(encoding="utf-8").splitlines()
            self.assertIn("pause-when-empty-seconds=0", properties)
            self.assertIn("online-mode=false", properties)


if __name__ == "__main__":
    unittest.main()
