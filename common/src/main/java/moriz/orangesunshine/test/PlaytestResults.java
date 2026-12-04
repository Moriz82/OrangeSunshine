package moriz.orangesunshine.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Supplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import moriz.orangesunshine.OrangeSunshine;

/**
 * The results of one client playtest suite. Each check passes or fails on its own, so one failure
 * does not stop the suite. {@link #finish} writes {@code <dir>/<suite>/results.json} in the format
 * of {@code dev-tools/playtest/report.py}, where {@code <dir>} is the system property
 * {@value #DIR_PROPERTY} (set by the Fabric {@code clientGameTest} run and the NeoForge
 * {@code clientPlaytest} run). The screenshots go to the same folder.
 *
 * <p>The known-gap list works as in the server GameTests ({@link KnownGaps}): a check on the list
 * that fails counts as skipped and names its finding in {@code docs/playtest-findings.md}. A check
 * on the list that passes fails ("remove it"), so the list stays exact. Every other failure is
 * unexpected. On Fabric the last client GameTest ({@code PlaytestVerdict}) fails the run when a
 * suite had an unexpected failure. On NeoForge the Gradle task {@code runClientPlaytest} reads
 * {@code results.json} after the client exits.
 */
public final class PlaytestResults {
    /** The folder that holds one subfolder per suite. */
    public static final String DIR_PROPERTY = "orangesunshine.playtest.dir";
    /** {@code true} when the dev run loads the common mods ({@code -PcommonMods=true}). */
    public static final String COMMON_MODS_PROPERTY = "orangesunshine.playtest.commonMods";

    /** Suites with an unexpected failure, in this JVM. */
    private static final List<String> FAILED_SUITES = new ArrayList<>();

    private final String suite;
    private final Path dir;
    private final Map<String, String> knownGaps;
    private final List<String> passed = new ArrayList<>();
    private final Map<String, String> failures = new LinkedHashMap<>();
    private final Map<String, String> skips = new LinkedHashMap<>();

    /**
     * {@code knownGaps} maps a check name to its finding. With the common-mods profile the suite
     * name ends in {@code -common-mods}, so the two profiles keep separate results.
     */
    public PlaytestResults(String suite, Map<String, String> knownGaps) {
        this.suite = suite + (commonModsProfile() ? "-common-mods" : "");
        this.dir = playtestDir().resolve(this.suite);
        this.knownGaps = Map.copyOf(knownGaps);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot create " + dir, e);
        }
    }

    /** The run loads the common mods ({@value #COMMON_MODS_PROPERTY}). */
    public static boolean commonModsProfile() {
        return Boolean.getBoolean(COMMON_MODS_PROPERTY);
    }

    private static Path playtestDir() {
        String dir = System.getProperty(DIR_PROPERTY);
        if (dir == null || dir.isBlank()) {
            throw new IllegalStateException("system property " + DIR_PROPERTY
                    + " is not set (run :fabric:runClientGameTest or :neoforge:runClientPlaytest)");
        }
        return Path.of(dir);
    }

    public String suite() {
        return suite;
    }

    /** The folder for this suite's results and screenshots. */
    public Path dir() {
        return dir;
    }

    /**
     * Runs one check. It passes when {@code body} returns no problems. A failed wait or
     * assertion ({@link AssertionError}, for example a client GameTest timeout) fails only this
     * check. Any other exception stops the suite.
     */
    public void run(String test, Supplier<List<String>> body) {
        List<String> problems;
        try {
            problems = body.get();
        } catch (AssertionError e) {
            problems = List.of(String.valueOf(e.getMessage()));
        }
        record(test, problems);
    }

    /** Records one check that passes when {@code problems} is empty. */
    public void record(String test, List<String> problems) {
        if (passed.contains(test) || failures.containsKey(test) || skips.containsKey(test)) {
            throw new IllegalStateException("check recorded twice: " + test);
        }
        String finding = knownGaps.get(test);
        if (problems.isEmpty()) {
            if (finding == null) {
                passed.add(test);
            } else {
                failures.put(test, "listed in KNOWN_GAPS (" + finding + ") but passes now, remove it");
            }
        } else if (finding != null) {
            skips.put(test, String.join("; ", problems) + " [" + finding + "]");
        } else {
            failures.put(test, String.join("; ", problems));
        }
        OrangeSunshine.LOGGER.info("[playtest] {} / {}: {}", suite, test, problems.isEmpty() ? "ok" : String.join("; ", problems));
    }

    /**
     * Writes {@code results.json}. A known gap that never ran fails, since an unchecked gap could
     * be fixed or worse. Registers the suite in {@link #failedSuites} when it has failures.
     */
    public void finish() {
        for (String test : new TreeSet<>(knownGaps.keySet())) {
            if (!passed.contains(test) && !failures.containsKey(test) && !skips.containsKey(test)) {
                failures.put(test, "listed in KNOWN_GAPS (" + knownGaps.get(test) + ") but did not run");
            }
        }
        JsonObject results = new JsonObject();
        results.addProperty("suite", suite);
        results.addProperty("passed", passed.size());
        results.addProperty("failed", failures.size());
        results.addProperty("skipped", skips.size());
        results.add("failures", entries(failures));
        results.add("skips", entries(skips));
        Path file = dir.resolve("results.json");
        try {
            Files.writeString(file, results + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + file, e);
        }
        OrangeSunshine.LOGGER.info("[playtest] {}: {} passed, {} failed, {} known gaps, results in {}",
                suite, passed.size(), failures.size(), skips.size(), file);
        if (!failures.isEmpty()) {
            synchronized (FAILED_SUITES) {
                FAILED_SUITES.add(suite + " (" + failures.size() + " failed: " + String.join(", ", failures.keySet()) + ")");
            }
        }
    }

    private static JsonArray entries(Map<String, String> entries) {
        JsonArray array = new JsonArray();
        entries.forEach((test, message) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("test", test);
            entry.addProperty("message", message);
            array.add(entry);
        });
        return array;
    }

    /** The suites with unexpected failures so far. */
    public static List<String> failedSuites() {
        synchronized (FAILED_SUITES) {
            return List.copyOf(FAILED_SUITES);
        }
    }
}
