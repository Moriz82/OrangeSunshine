package moriz.orangesunshine.client.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import moriz.orangesunshine.client.clienttest.EffectExpectations.Kind;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import org.junit.jupiter.api.Test;

/** The screenshot kind and the wiki level count of each key follow the library rows (Plan 4 Task 6). */
class EffectExpectationsTest {
    private static final Path DOC = Path.of("../docs/effect-library.md");
    private static final Pattern ROW = Pattern.compile("^\\| `orangesunshine:([a-z_]+/[a-z0-9_]+)` \\|");
    private static final Pattern LEVELS = Pattern.compile("L = ceil\\((\\d+)i\\)");

    @Test
    void breakthroughIsItsOwnKindAndNotImplemented() {
        assertEquals(Kind.BREAKTHROUGH, EffectExpectations.kind(Effects.BREAKTHROUGH));
        assertFalse(EffectExpectations.implemented(Effects.BREAKTHROUGH));
    }

    /** Plan 4 Task 8: the thirteen warp keys are implemented, each shot as a screen key for its shader part. */
    @Test
    void warpKeysAreImplementedScreenKeys() {
        for (EffectKey key : List.of(Effects.VISUAL_DRIFTING, Effects.DOUBLE_VISION, Effects.VIBRATING_VISION,
                Effects.SYMMETRICAL_TEXTURE_REPETITION, Effects.ENVIRONMENTAL_CUBISM, Effects.ENVIRONMENTAL_ORBISM,
                Effects.DEPTH_PERCEPTION_DISTORTIONS, Effects.PERSPECTIVE_DISTORTIONS, Effects.VISUAL_TWISTING,
                Effects.OBJECT_ALTERATION, Effects.OBJECT_ACTIVATION, Effects.FIELD_OF_VIEW_ALTERATION,
                Effects.INCREASED_BODILY_TEMPERATURE)) {
            assertTrue(EffectExpectations.implemented(key), key.id().toString());
            assertEquals(Kind.SCREEN, EffectExpectations.kind(key), key.id().toString());
        }
    }

    /** Rulings P4-R18 to P4-R20: the kinds of the split keys and of the temperature key, none implemented yet. */
    @Test
    void referenceApplyKeysHaveTheirKind() {
        assertEquals(Kind.SCREEN, EffectExpectations.kind(Effects.MACHINESCAPES));
        assertEquals(Kind.NON_SCREEN, EffectExpectations.kind(Effects.RINGING_IN_EARS));
        assertEquals(Kind.CAMERA, EffectExpectations.kind(Effects.CHANGES_IN_FELT_GRAVITY));
        assertEquals(Kind.SCREEN, EffectExpectations.kind(Effects.TEMPERATURE_REGULATION_SUPPRESSION));
        for (EffectKey key : List.of(Effects.MACHINESCAPES, Effects.RINGING_IN_EARS, Effects.CHANGES_IN_FELT_GRAVITY,
                Effects.TEMPERATURE_REGULATION_SUPPRESSION)) {
            assertFalse(EffectExpectations.implemented(key), key.id().toString());
        }
    }

    /** Ruling P4-R13: keys that act on near geometry or depth are shot in SURFACES, the rest in their reference scene. */
    @Test
    void screenKeysAreShotInTheirScene() {
        for (EffectKey key : List.of(Effects.DEPTH_PERCEPTION_DISTORTIONS, Effects.OBJECT_ACTIVATION, Effects.OBJECT_ALTERATION,
                Effects.FIELD_OF_VIEW_ALTERATION, Effects.SYMMETRICAL_TEXTURE_REPETITION, Effects.PERSPECTIVE_DISTORTIONS,
                Effects.VISUAL_DRIFTING)) {
            assertEquals(EffectScene.Variant.SURFACES, EffectExpectations.scene(key), key.id().toString());
        }
        assertEquals(EffectScene.Variant.NIGHT_LIGHTS, EffectExpectations.scene(Effects.DOUBLE_VISION));
        assertEquals(EffectScene.Variant.DAY, EffectExpectations.scene(Effects.ENVIRONMENTAL_CUBISM));
    }

    /** Ruling P4-R13: a key whose visible term oscillates in shader time names the period of that term. */
    @Test
    void oscillatingKeysNameTheirPeriod() {
        assertEquals(16f, EffectExpectations.oscillationPeriod(Effects.DEPTH_PERCEPTION_DISTORTIONS));
        assertEquals(4f, EffectExpectations.oscillationPeriod(Effects.OBJECT_ACTIVATION));
        assertEquals(16f, EffectExpectations.oscillationPeriod(Effects.VISUAL_TWISTING));
        assertEquals(4f, EffectExpectations.oscillationPeriod(Effects.OBJECT_ALTERATION));
        assertEquals(0f, EffectExpectations.oscillationPeriod(Effects.ENVIRONMENTAL_CUBISM));
    }

    /** Ruling P4-R21: the depth perception stills and two of its four phase shots are at a peak of the parallax. */
    @Test
    void depthPerceptionIsShotAtItsPeak() {
        EffectKey key = Effects.DEPTH_PERCEPTION_DISTORTIONS;
        assertEquals(4f, EffectExpectations.shotTime(key));
        float later = EffectExpectations.shotTime(key) + EffectExpectations.oscillationPeriod(key) / 2;
        assertEquals(12f, later);
        assertEquals(1.0, Math.sin(2 * Math.PI * 4 / 16), 1e-9);
        assertEquals(-1.0, Math.sin(2 * Math.PI * later / 16), 1e-9);
        assertEquals(EffectScreenshotScenarios.SHOT_TIME, EffectExpectations.shotTime(Effects.VISUAL_DRIFTING));
    }

    /**
     * Review M13: vibrating_vision shakes at 12 Hz and 7.5 Hz. Its shots at SHOT_TIME and the 3 quarter steps after it
     * include one where both terms of fx_vibrate_offset are far from 0, so losing either axis changes the check.
     */
    @Test
    void vibrationShotsHitNonZeroPhasesOfBothRates() {
        float period = EffectExpectations.oscillationPeriod(Effects.VIBRATING_VISION);
        assertTrue(period > 0f);
        boolean both = false;
        for (int k = 0; k < EffectScreenshotScenarios.OSCILLATION_SHOTS; k++) {
            double t = EffectScreenshotScenarios.SHOT_TIME + k * period / EffectScreenshotScenarios.OSCILLATION_SHOTS;
            double x = Math.sin(t * 2 * Math.PI * 12.0);
            double y = Math.sin(t * 2 * Math.PI * 7.5 + 1.3);
            both |= Math.abs(x) > 0.5 && Math.abs(y) > 0.5;
        }
        assertTrue(both, "no shot where both vibration terms exceed half their amplitude");
    }

    @Test
    void kindFollowsTheLibraryPassColumn() throws IOException {
        Map<String, String> passes = new HashMap<>();
        for (String line : Files.readAllLines(DOC)) {
            Matcher m = ROW.matcher(line);
            if (m.find()) {
                String[] cells = line.split("\\|");
                passes.put(m.group(1), cells[4].trim());
            }
        }
        for (EffectKey key : Effects.all()) {
            String pass = passes.get(key.id().getPath());
            assertEquals(expectedKind(key, List.of(pass.split(",\\s*"))), EffectExpectations.kind(key), key.id() + " (" + pass + ")");
        }
    }

    @Test
    void levelsFollowTheLibraryMapping() throws IOException {
        Map<String, Integer> levels = new HashMap<>();
        for (String line : Files.readAllLines(DOC)) {
            Matcher row = ROW.matcher(line);
            Matcher l = LEVELS.matcher(line);
            if (row.find() && l.find()) {
                levels.put(row.group(1), Integer.parseInt(l.group(1)));
            }
        }
        for (EffectKey key : Effects.all()) {
            assertEquals(levels.getOrDefault(key.id().getPath(), 0), EffectExpectations.levels(key), key.id().toString());
        }
    }

    /**
     * The rule the harness uses: the breakthrough module is BREAKTHROUGH, a temporal pass (F3) is SCREEN_TEMPORAL, an
     * implemented module with an F1 part is SCREEN (its shader part lands first, Plan 4 Task 8), a module whose first
     * pass is CAM or ENT is CAMERA or ENTITY, any other module with a screen pass (F1, F2, L) is SCREEN, and the rest
     * are NON_SCREEN.
     */
    private static Kind expectedKind(EffectKey key, List<String> passes) {
        if (key.equals(Effects.BREAKTHROUGH)) {
            return Kind.BREAKTHROUGH;
        }
        if (passes.contains("F3")) {
            return Kind.SCREEN_TEMPORAL;
        }
        if (EffectExpectations.implemented(key) && passes.contains("F1")) {
            return Kind.SCREEN;
        }
        if (passes.getFirst().equals("CAM")) {
            return Kind.CAMERA;
        }
        if (passes.getFirst().equals("ENT")) {
            return Kind.ENTITY;
        }
        if (passes.contains("F1") || passes.contains("F2") || passes.contains("L")) {
            return Kind.SCREEN;
        }
        return Kind.NON_SCREEN;
    }
}
