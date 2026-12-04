package moriz.orangesunshine.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.platform.Services;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * The exact known-gap list that the data-driven GameTests share ({@link RegistryCoverageTests},
 * {@link MachineTests}, {@link CropTests}, {@link CommandTests}). A test collects one problem
 * per checked thing, keyed {@code <thing>/<check>}, and calls {@link #finish}. The test fails
 * for every problem that its known gaps do not list, and for every listed gap that no longer
 * fails (remove it when the owner plan fixes it), so each list stays exact. Every gap is a
 * finding in {@code docs/playtest-findings.md} with an owner plan, a severity and a reproduction.
 */
final class KnownGaps {
    private KnownGaps() {
    }

    /** Builds one test's known gaps: problem key to finding. A key may appear only once. */
    static final class Builder {
        private final Map<String, String> gaps = new TreeMap<>();

        Builder add(String finding, String... keys) {
            for (String key : keys) {
                if (gaps.put(key, finding) != null) {
                    throw new IllegalStateException("known gap listed twice: " + key);
                }
            }
            return this;
        }

        Map<String, String> build() {
            return Collections.unmodifiableMap(gaps);
        }
    }

    /** Deletes the report file of an earlier run, once per JVM ({@link Report#start}). Call it first in every test that uses {@link #finish}. */
    static void start() {
        Report.start();
    }

    /**
     * Fails for every problem that {@code gaps} does not list, and for every listed gap that no
     * longer fails. Logs and records the known gaps that still fail ({@link Report}), then
     * succeeds. {@code findings} names where the gaps are described.
     */
    static void finish(GameTestHelper helper, String test, Map<String, String> gaps, String findings, Map<String, String> problems) {
        List<String> unexpected = new ArrayList<>();
        Map<String, Gap> known = new TreeMap<>();
        problems.forEach((key, problem) -> {
            if (gaps.containsKey(key)) {
                known.put(key, new Gap(problem, gaps.get(key)));
            } else {
                unexpected.add(key + ": " + problem);
            }
        });
        new TreeSet<>(gaps.keySet()).stream()
                .filter(key -> !problems.containsKey(key))
                .forEach(key -> unexpected.add(key + ": listed in KNOWN_GAPS but passes now, remove it"));
        known.forEach((key, gap) -> OrangeSunshine.LOGGER.info("[{}] known gap {}: {} ({})", test, key, gap.problem(), gap.finding()));
        Report.record(test, known);
        helper.assertTrue(unexpected.isEmpty(), unexpected.size() + " problems not in KNOWN_GAPS (" + findings + "): "
                + String.join("; ", unexpected));
        helper.succeed();
    }

    /** A known gap that still fails: what the test found and the finding that describes it. */
    private record Gap(String problem, String finding) {
    }

    /**
     * Records each failing item of a known gap in {@code <dir>/server/results.json}, suite
     * {@code server-<loader>-known-gaps}, where {@code <dir>} is the system property
     * {@code orangesunshine.playtest.dir} ({@code <loader>/build/playtest}, set by the GameTest
     * runs). {@code dev-tools/playtest/report.py} counts them as skipped and lists them under
     * "Known gaps". The pass and fail counts of the server suite come from the GameTest JUnit
     * report (suite {@code server-<loader>}). Without the property it writes nothing.
     */
    private static final class Report {
        private static final Map<String, Map<String, Gap>> RECORDED = new TreeMap<>();
        private static boolean started;

        private Report() {
        }

        /**
         * Deletes the file of an earlier run, once per JVM. Each test that records gaps calls it
         * first, so a run that stops before any such test finishes leaves no stale known gaps.
         */
        static synchronized void start() {
            if (started) {
                return;
            }
            started = true;
            Optional<Path> file = file();
            if (file.isPresent()) {
                try {
                    Files.deleteIfExists(file.get());
                } catch (IOException e) {
                    throw new UncheckedIOException("cannot delete " + file.get(), e);
                }
            }
        }

        private static Optional<Path> file() {
            String dir = System.getProperty("orangesunshine.playtest.dir");
            return dir == null || dir.isBlank() ? Optional.empty() : Optional.of(Path.of(dir, "server", "results.json"));
        }

        static synchronized void record(String test, Map<String, Gap> known) {
            start();
            Optional<Path> target = file();
            if (target.isEmpty()) {
                return;
            }
            RECORDED.put(test, Map.copyOf(known));
            JsonArray skips = new JsonArray();
            RECORDED.forEach((name, gaps) -> new TreeMap<>(gaps).forEach((key, gap) -> {
                JsonObject skip = new JsonObject();
                skip.addProperty("test", name + " / " + key);
                skip.addProperty("message", gap.problem() + " [" + gap.finding() + "]");
                skips.add(skip);
            }));
            JsonObject results = new JsonObject();
            results.addProperty("suite", "server-" + Services.platform().loaderName().toLowerCase(Locale.ROOT) + "-known-gaps");
            results.addProperty("passed", 0);
            results.addProperty("failed", 0);
            results.addProperty("skipped", skips.size());
            results.add("failures", new JsonArray());
            results.add("skips", skips);
            Path file = target.get();
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, results + "\n", StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException("cannot write " + file, e);
            }
        }
    }
}
