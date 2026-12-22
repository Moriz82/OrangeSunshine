package moriz.orangesunshine.substance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.substance.effect.EffectEvaluator;
import net.minecraft.resources.Identifier;

/**
 * Checks the shipped substance files ({@code data/orangesunshine/substance}) without Minecraft.
 * The working directory of the test task is {@code common/}.
 */
class SubstanceFilesTest {
    private static final Path DIR = Path.of("src/main/resources/data/orangesunshine/substance");
    /** The Plan 4 vomit trigger fires from this nausea level (Task 16, ruling P4-R18). */
    private static final float VOMIT_LEVEL = 0.5f;
    private static final Pattern EFFECT_ID = Pattern.compile("^orangesunshine:(visual|auditory|physical|cognitive)/[a-z0-9_]+$");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("orangesunshine", path);
    }

    /** Every file decoded with {@link Substance#CODEC} and given its file id, as the reload listener does. */
    private static Map<String, Substance> decodeAll() {
        Map<String, Substance> substances = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        try (Stream<Path> files = Files.list(DIR)) {
            for (Path file : files.sorted().toList()) {
                String name = file.getFileName().toString();
                assertTrue(name.endsWith(".json"), name);
                String path = name.substring(0, name.length() - ".json".length());
                JsonElement json;
                try (Reader reader = Files.newBufferedReader(file)) {
                    json = JsonParser.parseReader(reader);
                }
                DataResult<Substance> result = Substance.CODEC.parse(JsonOps.INSTANCE, json);
                result.ifError(error -> errors.add(name + ": " + error.message()));
                result.ifSuccess(substance -> substances.put(path, substance.withId(id(path))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertEquals(List.of(), errors);
        return substances;
    }

    @Test
    void every36SubstanceFileParses() {
        assertEquals(36, decodeAll().size());
    }

    @Test
    void everyEffectIdIsWellFormed() {
        decodeAll().forEach((name, substance) -> {
            for (EffectEntry entry : substance.effects()) {
                assertTrue(EFFECT_ID.matcher(entry.effect().toString()).matches(), name + ": " + entry.effect());
            }
        });
    }

    @Test
    void everyEffectIdIsKnownToTheLibrary() {
        List<String> unknown = new ArrayList<>();
        decodeAll().forEach((name, substance) -> substance.effects().stream()
                .filter(entry -> !Effects.isKnown(entry.effect()))
                .forEach(entry -> unknown.add(name + ": " + entry.effect())));
        assertEquals(List.of(), unknown);
    }

    /** The index keeps the first claim of an item, device pair or fluid and distillation count, so the shipped data must not repeat one. */
    @Test
    void noTwoSourcesClaimTheSameUse() {
        Map<String, String> owners = new HashMap<>();
        List<String> duplicates = new ArrayList<>();
        decodeAll().forEach((name, substance) -> {
            for (SubstanceRoute route : substance.routes()) {
                for (DoseSource source : route.sources()) {
                    String key = source.item() + " via " + source.via() + " fluid " + source.fluid() + " distillation " + source.distillation();
                    String previous = owners.putIfAbsent(key, name);
                    if (previous != null) {
                        duplicates.add(key + ": " + previous + " and " + name);
                    }
                }
            }
        });
        assertEquals(List.of(), duplicates);
    }

    /** Every interaction names a substance file or a group that some substance belongs to. */
    @Test
    void everyInteractionTargetExists() {
        Map<String, Substance> substances = decodeAll();
        Set<String> groups = new HashSet<>();
        substances.values().forEach(substance -> groups.addAll(substance.groups()));
        substances.forEach((name, substance) -> {
            for (InteractionSpec interaction : substance.interactions()) {
                String with = interaction.with();
                boolean known = with.startsWith("#") ? groups.contains(with.substring(1)) : substances.containsKey(with);
                if (!known) {
                    fail(name + " interacts with unknown " + with);
                }
            }
        });
    }

    @Test
    void indexIsSortedAndResolvesAliasesFluidsAndEffectKeys() {
        SubstanceIndex index = SubstanceIndex.of(decodeAll().values());
        assertEquals(36, index.size());
        assertEquals(id("25b_nbome"), index.get(0).id());
        for (int i = 1; i < index.size(); i++) {
            assertTrue(index.get(i - 1).id().compareTo(index.get(i).id()) < 0, "sorted at " + i);
        }
        int cocaine = index.indexOf(id("cocaine"));
        assertTrue(cocaine >= 0);
        assertEquals(cocaine, index.indexOf(id("coccaine")));
        assertEquals(index.indexOf(id("5_meo_dmt")), index.indexOf(id("dmt_5_meo")));
        assertEquals(-1, index.indexOf(id("nutmeg")));
        Optional<DoseLookup> coffee = Optional.of(new DoseLookup(index.indexOf(id("caffeine")), Route.ORAL, PotencyTier.LIGHT, List.of()));
        assertEquals(coffee, index.forFluid(id("coffee"), 0));
        assertEquals(coffee, index.forFluid(id("coffee"), 2), "a fluid without distillation tiers ignores the count");
        assertEquals(Optional.empty(), index.forFluid(id("slurry"), 0));

        int lsd = index.indexOf(id("lsd"));
        List<EffectEntry> entries = index.get(lsd).effects();
        assertEquals(entries.size(), index.effectKeys(lsd).length);
        for (int i = 0; i < entries.size(); i++) {
            Identifier effect = entries.get(i).effect();
            assertSame(Effects.resolve(effect).orElse(null), index.effectKeys(lsd)[i], effect.toString());
        }
        int geometry = position(entries, "visual/geometry");
        assertSame(Effects.GEOMETRY, index.effectKeys(lsd)[geometry]);
        assertEquals(PotencyTier.THRESHOLD, entries.get(geometry).start(), "FS 4.9 override: LSD geometry starts at threshold");
        assertSame(Effects.MACHINESCAPES, index.effectKeys(lsd)[position(entries, "visual/machinescapes")], "its own key (P4-R19)");
    }

    /** FS 4.2: every alcohol mash fluid is light, distilled common and twice distilled strong. More distillation stays strong. */
    @Test
    void alcoholTiersFollowDistillation() {
        Substance alcohol = decodeAll().get("alcohol");
        SubstanceIndex index = SubstanceIndex.of(decodeAll().values());
        int substance = index.indexOf(id("alcohol"));
        Set<Identifier> fluids = new HashSet<>();
        alcohol.routes().forEach(route -> route.sources().forEach(source -> fluids.add(source.fluid().orElseThrow())));
        assertEquals(15, fluids.size());
        for (Identifier fluid : fluids) {
            assertEquals(Optional.of(new DoseLookup(substance, Route.ORAL, PotencyTier.LIGHT, List.of())), index.forFluid(fluid, 0), fluid + " 0");
            assertEquals(Optional.of(new DoseLookup(substance, Route.ORAL, PotencyTier.COMMON, List.of())), index.forFluid(fluid, 1), fluid + " 1");
            assertEquals(Optional.of(new DoseLookup(substance, Route.ORAL, PotencyTier.STRONG, List.of())), index.forFluid(fluid, 2), fluid + " 2");
            assertEquals(Optional.of(new DoseLookup(substance, Route.ORAL, PotencyTier.STRONG, List.of())), index.forFluid(fluid, 3), fluid + " 3");
        }
    }

    /** FS 4.2: only sourin_air (+ caffeine threshold) and peyote_joint (+ nicotine threshold) dose a second substance. */
    @Test
    void onlySourinAirAndPeyoteJointHaveSecondaryDoses() {
        Map<String, List<SecondaryDose>> secondaries = new HashMap<>();
        decodeAll().forEach((name, substance) -> substance.routes().forEach(route -> route.sources().stream()
                .filter(source -> !source.also().isEmpty())
                .forEach(source -> secondaries.put(name + " " + source.item().orElseThrow().getPath(), source.also()))));
        assertEquals(Map.of(
                "nicotine sourin_air", List.of(new SecondaryDose(id("caffeine"), PotencyTier.THRESHOLD)),
                "mescaline peyote_joint", List.of(new SecondaryDose(id("nicotine"), PotencyTier.THRESHOLD))), secondaries);
    }

    /** FS 4.9 and judgment call 25: only the seven trigger substances list physical/seizure, at heavy (R24). */
    @Test
    void onlyTheSevenTriggerSubstancesListSeizure() {
        Set<String> listing = new HashSet<>();
        decodeAll().forEach((name, substance) -> substance.effects().stream()
                .filter(entry -> entry.effect().equals(id("physical/seizure")))
                .forEach(entry -> {
                    assertEquals(PotencyTier.HEAVY, entry.start(), name);
                    listing.add(name);
                }));
        assertEquals(Set.of("25b_nbome", "methamphetamine", "flakka", "mdma", "mda", "pma", "atropine"), listing);
    }

    /** FS 4.9 and 4.10: the 19 substances whose wiki list has compulsive redosing carry it, so their doses leave a craving. */
    @Test
    void cravingSubstancesListCompulsiveRedosing() {
        Set<String> listing = new HashSet<>();
        decodeAll().forEach((name, substance) -> {
            if (ConsequenceTicker.listsCraving(substance)) {
                listing.add(name);
            }
        });
        assertEquals(Set.of("nicotine", "cocaine", "opium", "morphine", "codeine", "heroin", "oxycodone", "fentanyl", "alcohol",
                "diazepam", "alprazolam", "caffeine", "methamphetamine", "flakka", "bath_salts", "mdma", "mda", "ketamine", "pcp"), listing);
    }

    /**
     * FS 4.6 and 4.10, ruling P3-R20 as corrected by P4-R18 and P4-R20: vomiting is possible from
     * nausea 0.5. At the peak of a strong dose without tolerance, every substance that lists
     * {@code physical/nausea} reaches that level. One common dose stays below it.
     */
    @Test
    void nauseaReachesTheVomitLevelAtStrongOnly() {
        Map<String, Substance> all = decodeAll();
        SubstanceIndex index = SubstanceIndex.of(all.values());
        int listed = 0;
        for (Map.Entry<String, Substance> substance : all.entrySet()) {
            if (substance.getValue().effects().stream().noneMatch(entry -> entry.effect().equals(id("physical/nausea")))) {
                continue;
            }
            listed++;
            String name = substance.getKey();
            float strong = nauseaAtPeak(index, name, PotencyTier.STRONG);
            float common = nauseaAtPeak(index, name, PotencyTier.COMMON);
            assertTrue(strong >= VOMIT_LEVEL, name + " nausea at strong reaches 0.5, got " + strong);
            assertTrue(common < VOMIT_LEVEL, name + " nausea at common stays below 0.5, got " + common);
        }
        assertEquals(26, listed, "substances that list physical/nausea");
    }

    /** The {@code physical/nausea} intensity at the peak of one dose of {@code name} at {@code tier}, without tolerance. */
    private static float nauseaAtPeak(SubstanceIndex index, String name, PotencyTier tier) {
        SubstanceState state = new SubstanceState();
        state.resize(index);
        int s = index.indexOf(id(name));
        state.dose(s, index.get(s).routes().get(0).route(), tier, SubstanceState.MAX_UNITS);
        state.setPhaseForTest(s, Phase.PEAK, 0);
        MutableEffectIntensities out = new MutableEffectIntensities();
        EffectEvaluator.evaluate(state, index, 0f, true, out);
        return out.get(Effects.NAUSEA);
    }

    /** FS 4.9, owner decisions P4-R5 and P4-R6: exactly the six breakthrough substances carry the field, each with its own style. */
    @Test
    void exactlySixFilesCarryBreakthrough() {
        Map<String, String> found = new TreeMap<>();
        decodeAll().forEach((name, substance) -> substance.breakthrough().ifPresent(style -> found.put(name, style.getSerializedName())));
        assertEquals(Map.of("dmt", "dmt", "5_meo_dmt", "5_meo_dmt", "ayahuasca", "ayahuasca", "ketamine", "ketamine",
                "salvia", "salvia", "pcp", "pcp"), found);
    }

    @Test
    void substanceCodecRoundTripsBreakthrough() {
        Substance dmt = decodeAll().get("dmt");
        assertTrue(dmt.breakthrough().isPresent());
        JsonElement json = Substance.CODEC.encodeStart(JsonOps.INSTANCE, dmt).getOrThrow();
        assertEquals("dmt", json.getAsJsonObject().get("breakthrough").getAsString());
        assertEquals(dmt, Substance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    /** FS 4.6, ruling R24: classic psychedelics have no overdose entry. */
    @Test
    void classicPsychedelicsHaveNoOverdose() {
        Map<String, Substance> all = decodeAll();
        for (String name : List.of("lsd", "ald52", "psilocybin", "mescaline", "lsa", "dmt", "5_meo_dmt", "two_cb")) {
            assertTrue(all.get(name).overdose().isEmpty(), name);
        }
        assertTrue(all.get("25b_nbome").overdose().isPresent(), "25B-NBOMe keeps its damage overdose");
    }

    /**
     * Ruling P4-R19: the geometry style follows the documented look of each substance. The style is no longer
     * tied to machinescapes, which is a key of its own. No other substance has a style.
     */
    @Test
    void geometryStylesFollowTheReference() {
        Map<String, GeometryStyle> expected = new TreeMap<>();
        for (String name : List.of("lsd", "ald52", "two_cb", "25b_nbome", "salvia")) {
            expected.put(name, GeometryStyle.FRACTAL);
        }
        for (String name : List.of("psilocybin", "mescaline", "ayahuasca", "lsa", "5_meo_dmt")) {
            expected.put(name, GeometryStyle.ORGANIC);
        }
        expected.put("dmt", GeometryStyle.MECHANICAL);
        for (String name : List.of("mdma", "mda", "ketamine", "cannabis", "pcp")) {
            expected.put(name, GeometryStyle.LATTICE);
        }
        Map<String, GeometryStyle> found = new TreeMap<>();
        decodeAll().forEach((name, substance) -> substance.geometryStyle().ifPresent(style -> found.put(name, style)));
        assertEquals(expected, found);
    }

    /** Rulings P4-R19 and P4-R20: the weight holds a substance at its documented geometry level. Every other weight is 1. */
    @Test
    void geometryWeightsCapTheDocumentedLevel() {
        Map<String, Float> found = new TreeMap<>();
        Set<String> listing = new HashSet<>();
        decodeAll().forEach((name, substance) -> substance.effects().stream()
                .filter(entry -> entry.effect().equals(id("visual/geometry")))
                .forEach(entry -> {
                    listing.add(name);
                    if (entry.weight() != 1f) {
                        found.put(name, entry.weight());
                    }
                }));
        assertEquals(new TreeMap<>(Map.of("cannabis", 0.5f, "ketamine", 0.5f, "pcp", 0.5f, "salvia", 0.5f, "5_meo_dmt", 0.875f)), found);
        assertEquals(16, listing.size(), "substances that list visual/geometry");
    }

    /** Ruling P4-R20: cannabis and salvia show geometry only at heavy. */
    @Test
    void cannabisAndSalviaGeometryStartsAtHeavy() {
        Map<String, Substance> all = decodeAll();
        for (String name : List.of("cannabis", "salvia")) {
            List<EffectEntry> entries = all.get(name).effects();
            assertEquals(PotencyTier.HEAVY, entries.get(position(entries, "visual/geometry")).start(), name);
        }
    }

    /** An omitted id and an id the library does not know are legal in a data pack and resolve to no key. */
    @Test
    void omittedAndUnknownEffectIdsResolveToNoKey() {
        JsonElement json = JsonParser.parseString("""
                {"routes": [{"route": "oral", "timeline": {"onset": 1, "comeup": 1, "peak": 1, "offset": 1, "after": 0}}],
                 "tolerance": {"half_life_days": 0, "baseline_days": 0, "gain": 0},
                 "effects": [{"effect": "orangesunshine:cognitive/cognitive_euphoria", "start": "light"},
                             {"effect": "orangesunshine:visual/not_in_the_library", "start": "light"},
                             {"effect": "orangesunshine:visual/tracers", "start": "common", "weight": 0.5, "after_only": true}]}
                """);
        Substance substance = Substance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().withId(id("test"));
        SubstanceIndex index = SubstanceIndex.of(List.of(substance));
        EffectKey[] keys = index.effectKeys(0);
        assertNull(keys[0]);
        assertNull(keys[1]);
        assertSame(Effects.TRACERS, keys[2]);
        assertEquals(new EffectEntry(id("visual/tracers"), 0.5f, PotencyTier.COMMON, true), substance.effects().get(2));
    }

    private static int position(List<EffectEntry> entries, String effect) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).effect().equals(id(effect))) {
                return i;
            }
        }
        throw new AssertionError(effect + " not listed");
    }

    /**
     * FS 4.9 "Effects per substance" lists, per substance, the same visual effect ids in the same order as the substance file
     * (the owner rule P4-R10: what the documentation says exists is what the file carries). Omitted lists do not count.
     */
    @Test
    void featureSpecSection49MatchesTheSubstanceFiles() throws IOException {
        List<String> lines = Files.readAllLines(Path.of("../docs/feature-spec.md"));
        int from = lines.indexOf("### 4.9 Effects per substance");
        int to = lines.indexOf("### 4.10 Effect catalog");
        assertTrue(from >= 0 && to > from, "FS 4.9 not found");
        Pattern heading = Pattern.compile("^\\*\\*([a-z0-9_]+)\\*\\* \\(.*$");
        Pattern listed = Pattern.compile("^- (visual|auditory|physical|cognitive): (.*)$");
        Pattern token = Pattern.compile("`((?:visual|auditory|physical|cognitive)/[a-z0-9_]+)`");
        Map<String, List<String>> spec = new LinkedHashMap<>();
        String current = null;
        for (String line : lines.subList(from, to)) {
            Matcher h = heading.matcher(line);
            if (h.matches()) {
                current = h.group(1);
                spec.put(current, new ArrayList<>());
                continue;
            }
            Matcher l = listed.matcher(line);
            if (current != null && l.matches()) {
                Matcher t = token.matcher(l.group(2));
                while (t.find()) {
                    spec.get(current).add(t.group(1));
                }
            }
        }
        Map<String, List<String>> files = new LinkedHashMap<>();
        decodeAll().forEach((name, substance) -> {
            List<String> ids = new ArrayList<>();
            for (EffectEntry entry : substance.effects()) {
                ids.add(entry.effect().getPath());
            }
            files.put(name, ids);
        });
        assertEquals(new TreeMap<>(files).keySet(), new TreeMap<>(spec).keySet());
        List<String> differences = new ArrayList<>();
        files.forEach((name, ids) -> {
            // Only the visual modules are pinned here (R2 audit). The other categories carry older, separate differences.
            List<String> inFile = ids.stream().filter(id -> id.startsWith("visual/")).toList();
            List<String> inSpec = spec.get(name).stream().filter(id -> id.startsWith("visual/")).toList();
            if (!inFile.equals(inSpec)) {
                differences.add(name + ": file " + inFile + " but FS 4.9 " + inSpec);
            }
        });
        assertEquals(List.of(), differences);
    }
}
