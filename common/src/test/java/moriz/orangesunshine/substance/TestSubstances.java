package moriz.orangesunshine.substance;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.resources.Identifier;

/** Small substance definitions and dosed states for the effect tests. */
public final class TestSubstances {
    /**
     * Oral phases of every test substance in ticks at time scale 1: onset 100, come-up 100, peak 1000,
     * offset 1000, after-effects 1000 (wiki minutes 6, 6, 60, 60, 60).
     */
    public static final int[] TICKS = {100, 100, 1000, 1000, 1000};

    /** The shipped substance files. The working directory of the test task is {@code common/}. */
    private static final Path FILES = Path.of("src/main/resources/data/orangesunshine/substance");

    private TestSubstances() {
    }

    /** The shipped substance file {@code <path>.json}, decoded and given its file id as the reload listener does. */
    public static Substance file(String path) {
        try (Reader reader = Files.newBufferedReader(FILES.resolve(path + ".json"))) {
            return Substance.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow().withId(id(path));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** An index of the shipped substance files {@code paths}. */
    public static SubstanceIndex files(String... paths) {
        List<Substance> substances = new ArrayList<>(paths.length);
        for (String path : paths) {
            substances.add(file(path));
        }
        return SubstanceIndex.of(substances);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("orangesunshine", path);
    }

    /**
     * A substance with one oral route ({@link #TICKS}) and the given effect entries (JSON objects,
     * comma separated). {@code extra} holds further top-level fields, each followed by a comma, or "".
     */
    public static Substance substance(String path, String extra, String effects) {
        String json = """
                {"routes": [{"route": "oral", "timeline": {"onset": 6, "comeup": 6, "peak": 60, "offset": 60, "after": 60}}],
                 "tolerance": {"half_life_days": 1, "baseline_days": 1, "gain": 0.1},
                 %s
                 "effects": [%s]}
                """.formatted(extra, effects);
        return Substance.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow().withId(id(path));
    }

    /** A breakthrough substance of style DMT with one visual effect at weight 1 (owner decision P4-R5). */
    public static Substance dmtLike() {
        return substance("dmt_like", "\"breakthrough\": \"dmt\",", effect("visual/tracers", "threshold", 1f));
    }

    /** A breakthrough substance of style KETAMINE with one visual effect at weight 1. */
    public static Substance ketamineLike() {
        return substance("ketamine_like", "\"breakthrough\": \"ketamine\",", effect("visual/tracers", "threshold", 1f));
    }

    /** A substance without the {@code breakthrough} field with one visual effect at weight 1. */
    public static Substance plainLike() {
        return substance("plain_like", "", effect("visual/tracers", "threshold", 1f));
    }

    /** One effect entry as JSON. */
    public static String effect(String effect, String start, float weight) {
        return "{\"effect\": \"orangesunshine:%s\", \"start\": \"%s\", \"weight\": %s}".formatted(effect, start, weight);
    }

    /** A state sized to {@code index} with no dose. */
    public static SubstanceState sober(SubstanceIndex index) {
        SubstanceState state = new SubstanceState();
        state.resize(index);
        return state;
    }

    /** Doses {@code path} once at {@code tier} by mouth and puts it at {@code ticksInPhase} of {@code phase}. */
    public static void dose(SubstanceState state, SubstanceIndex index, String path, PotencyTier tier, Phase phase, int ticksInPhase) {
        int s = index.indexOf(id(path));
        state.dose(s, Route.ORAL, tier, SubstanceState.MAX_UNITS);
        state.setPhaseForTest(s, phase, ticksInPhase);
    }
}
