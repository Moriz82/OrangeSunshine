package moriz.orangesunshine.substance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import moriz.orangesunshine.test.AllocationProbe;
import net.minecraft.resources.Identifier;

/** The dose lookups of {@link SubstanceIndex} on small inline substances (Plan 3 Task 2, ruling P3-R9). */
class SubstanceIndexTest {
    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("orangesunshine", path);
    }

    /** A substance with the given routes JSON and no effects, decoded as a file and given its id. */
    private static Substance substance(String path, String routes) {
        JsonElement json = JsonParser.parseString("""
                {"routes": %s, "tolerance": {"half_life_days": 0, "baseline_days": 0, "gain": 0}}
                """.formatted(routes));
        return Substance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().withId(id(path));
    }

    private static String route(String route, String sources) {
        return """
                {"route": "%s", "timeline": {"onset": 1, "comeup": 1, "peak": 1, "offset": 1, "after": 0}, "sources": %s}
                """.formatted(route, sources);
    }

    /** The secondary takes the primary route when its substance has it, else its first route. */
    @Test
    void secondaryRouteIsThePrimaryRouteOrTheFirstRoute() {
        SubstanceIndex index = SubstanceIndex.of(List.of(
                substance("a", "[" + route("smoked", """
                        [{"fluid": "orangesunshine:a_fluid", "tier": "common",
                          "also": [{"substance": "orangesunshine:b", "tier": "threshold"},
                                   {"substance": "orangesunshine:c", "tier": "light"}]}]""") + "]"),
                substance("b", "[" + route("oral", "[]") + "," + route("smoked", "[]") + "]"),
                substance("c", "[" + route("sublingual", "[]") + "," + route("oral", "[]") + "]")));
        assertEquals(Optional.of(new DoseLookup(0, Route.SMOKED, PotencyTier.COMMON, List.of(
                        new SecondaryLookup(1, Route.SMOKED, PotencyTier.THRESHOLD),
                        new SecondaryLookup(2, Route.SUBLINGUAL, PotencyTier.LIGHT)))),
                index.forFluid(id("a_fluid"), 0));
    }

    /** An unknown secondary id is logged and skipped. The primary dose and the other secondaries still work. */
    @Test
    void unknownSecondaryIsSkippedAndThePrimaryStillWorks() {
        SubstanceIndex index = SubstanceIndex.of(List.of(
                substance("a", "[" + route("oral", """
                        [{"fluid": "orangesunshine:a_fluid", "tier": "light",
                          "also": [{"substance": "orangesunshine:nutmeg", "tier": "threshold"},
                                   {"substance": "orangesunshine:b", "tier": "light"}]},
                         {"fluid": "orangesunshine:only_unknown", "tier": "strong",
                          "also": [{"substance": "orangesunshine:nutmeg", "tier": "threshold"}]}]""") + "]"),
                substance("b", "[" + route("oral", "[]") + "]")));
        assertEquals(Optional.of(new DoseLookup(0, Route.ORAL, PotencyTier.LIGHT, List.of(new SecondaryLookup(1, Route.ORAL, PotencyTier.LIGHT)))),
                index.forFluid(id("a_fluid"), 0));
        assertEquals(Optional.of(new DoseLookup(0, Route.ORAL, PotencyTier.STRONG, List.of())), index.forFluid(id("only_unknown"), 0));
    }

    /** The source with the highest distillation count at or below the fluid's count wins. */
    @Test
    void forFluidPicksTheHighestDistillationAtOrBelowTheCount() {
        SubstanceIndex index = SubstanceIndex.of(List.of(substance("a", "[" + route("oral", """
                [{"fluid": "orangesunshine:spirit", "distillation": 3, "tier": "heavy"},
                 {"fluid": "orangesunshine:spirit", "distillation": 1, "tier": "common"}]""") + "]")));
        Optional<DoseLookup> common = Optional.of(new DoseLookup(0, Route.ORAL, PotencyTier.COMMON, List.of()));
        Optional<DoseLookup> heavy = Optional.of(new DoseLookup(0, Route.ORAL, PotencyTier.HEAVY, List.of()));
        assertEquals(Optional.empty(), index.forFluid(id("spirit"), 0), "below the lowest count");
        assertEquals(Optional.empty(), index.forFluid(id("spirit"), -1));
        assertEquals(common, index.forFluid(id("spirit"), 1));
        assertEquals(common, index.forFluid(id("spirit"), 2));
        assertEquals(heavy, index.forFluid(id("spirit"), 3));
        assertEquals(heavy, index.forFluid(id("spirit"), 16));
    }

    @Test
    void distillationOnAnItemSourceFailsToDecode() {
        assertTrue(DoseSource.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"item": "orangesunshine:cigarette", "distillation": 1, "tier": "light"}""")).isError());
        assertTrue(DoseSource.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"fluid": "orangesunshine:wheat", "distillation": -1, "tier": "light"}""")).isError(), "negative count");
        assertTrue(DoseSource.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"fluid": "orangesunshine:wheat", "distillation": 2, "tier": "strong"}""")).isSuccess());
    }

    /** The new fields survive an encode and decode; their defaults are left out of the encoded form. */
    @Test
    void newFieldsRoundTripAndDefaultsAreOmitted() {
        DoseSource full = new DoseSource(Optional.of(id("sourin_air")), Optional.empty(), Optional.empty(), PotencyTier.LIGHT,
                List.of(new SecondaryDose(id("caffeine"), PotencyTier.THRESHOLD)), 0);
        DoseSource distilled = new DoseSource(Optional.empty(), Optional.empty(), Optional.of(id("wheat")), PotencyTier.STRONG, List.of(), 2);
        for (DoseSource source : List.of(full, distilled)) {
            JsonElement json = DoseSource.CODEC.encodeStart(JsonOps.INSTANCE, source).getOrThrow();
            assertEquals(source, DoseSource.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        }
        JsonElement plain = DoseSource.CODEC.encodeStart(JsonOps.INSTANCE, new DoseSource(Optional.of(id("cigarette")),
                Optional.empty(), Optional.empty(), PotencyTier.LIGHT, List.of(), 0)).getOrThrow();
        assertFalse(plain.getAsJsonObject().has("also"));
        assertFalse(plain.getAsJsonObject().has("distillation"));
    }

    @Tag("alloc")
    @Test
    void forFluidDoesNotAllocate() {
        SubstanceIndex index = SubstanceIndex.of(List.of(substance("a", "[" + route("oral", """
                [{"fluid": "orangesunshine:spirit", "tier": "light"},
                 {"fluid": "orangesunshine:spirit", "distillation": 2, "tier": "strong"}]""") + "]")));
        Identifier spirit = id("spirit");
        Identifier unknown = id("unknown");
        AllocationProbe.assertNoAllocation("forFluid", () -> {
            for (int distillation = 0; distillation < 4; distillation++) {
                index.forFluid(spirit, distillation);
            }
            index.forFluid(unknown, 0);
        }, 20_000, 100_000);
    }
}
