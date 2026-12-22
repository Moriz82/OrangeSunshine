package moriz.orangesunshine.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import moriz.orangesunshine.test.AllocationProbe;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class EffectContractTest {
    private static final EffectKey K = Effects.VISUAL_DRIFTING;
    private final MutableEffectIntensities s = new MutableEffectIntensities();

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("orangesunshine", path);
    }

    @Test
    void addCombinesAsProbabilisticOr() {
        s.add(K, 0.5f);
        s.add(K, 0.5f);
        assertEquals(0.75f, s.get(K), 1e-6f);
        assertEquals(0.75f, s.get(K.index()), 1e-6f);
    }

    @Test
    void addClampsAndIgnoresNonPositive() {
        s.add(K, 2f);
        assertEquals(1f, s.get(K));
        s.clear();
        s.add(K, -1f);
        s.add(K, 0f);
        s.add(K, Float.NaN);
        assertTrue(s.isEmpty());
    }

    @Test
    void isEmptyTracksSetAndClear() {
        assertTrue(s.isEmpty());
        s.set(K, 0.4f);
        assertFalse(s.isEmpty());
        s.set(K, 0.2f);
        s.set(Effects.TRACERS, 0.1f);
        s.set(K, 0f);
        assertFalse(s.isEmpty());
        s.set(Effects.TRACERS, 0f);
        assertTrue(s.isEmpty());
        s.add(K, 0.3f);
        s.clear();
        assertTrue(s.isEmpty());
        assertEquals(0f, s.get(K));
    }

    @Test
    void copyFromAndLerp() {
        MutableEffectIntensities a = new MutableEffectIntensities();
        MutableEffectIntensities b = new MutableEffectIntensities();
        a.set(K, 0.2f);
        a.setTintRgb(0x112233);
        b.set(K, 0.6f);
        b.set(Effects.TRACERS, 1f);
        b.setTintRgb(0x445566);
        b.setGeometryStyle(3);
        s.lerp(a, b, 0.5f);
        assertEquals(0.4f, s.get(K), 1e-6f);
        assertEquals(0.5f, s.get(Effects.TRACERS), 1e-6f);
        assertEquals(0x445566, s.tintRgb());
        assertEquals(3, s.geometryStyle());
        s.lerp(a, a, 0.3f);
        assertEquals(0f, s.get(Effects.TRACERS));
        s.copyFrom(b);
        assertEquals(1f, s.get(Effects.TRACERS));
        assertEquals(0.6f, s.get(K), 1e-6f);
        s.copyFrom(new MutableEffectIntensities());
        assertTrue(s.isEmpty());
    }

    /** Owner decision P4-R5: the game-only breakthrough module is a key of the library (amendment A1). */
    @Test
    void breakthroughKeyRegistered() {
        assertSame(Effects.BREAKTHROUGH, Effects.resolve(id("visual/breakthrough")).orElseThrow());
        assertEquals(73, Effects.COUNT);
    }

    /** Amendment A1: four modules with an Effect Index page, in library order. */
    @Test
    void newKeysRegistered() {
        assertTrue(Effects.resolve(id("visual/visual_twisting")).isPresent());
        assertEquals(73, Effects.COUNT);
        assertSame(Effects.CHROMATIC_ABERRATION, Effects.resolve(id("visual/chromatic_aberration")).orElseThrow());
        assertSame(Effects.FIELD_OF_VIEW_ALTERATION, Effects.resolve(id("visual/field_of_view_alteration")).orElseThrow());
        assertSame(Effects.TEXTURE_LIQUIDATION, Effects.resolve(id("visual/texture_liquidation")).orElseThrow());
        assertSame(Effects.VISUAL_TWISTING, Effects.resolve(id("visual/visual_twisting")).orElseThrow());
        assertEquals(Effects.BRIGHTNESS_ALTERATION.index() + 1, Effects.CHROMATIC_ABERRATION.index());
        assertEquals(Effects.VISUAL_HAZE.index() + 1, Effects.VISUAL_TWISTING.index());
        assertEquals(EffectCategory.VISUAL, Effects.VISUAL_TWISTING.category());
    }

    /** Rulings P4-R18 and P4-R19: three ids that were aliases have their own module, in library order. */
    @Test
    void splitKeysAreModules() {
        assertSame(Effects.MACHINESCAPES, Effects.resolve(id("visual/machinescapes")).orElseThrow());
        assertSame(Effects.RINGING_IN_EARS, Effects.resolve(id("auditory/ringing_in_ears")).orElseThrow());
        assertSame(Effects.CHANGES_IN_FELT_GRAVITY, Effects.resolve(id("physical/changes_in_felt_gravity")).orElseThrow());
        assertEquals(Effects.INTERNAL_HALLUCINATION.index() + 1, Effects.MACHINESCAPES.index());
        assertEquals(Effects.AUDITORY_SUPPRESSION.index() + 1, Effects.RINGING_IN_EARS.index());
        assertEquals(Effects.PERCEPTION_OF_BODILY_HEAVINESS.index() + 1, Effects.CHANGES_IN_FELT_GRAVITY.index());
    }

    /** Ruling P4-R19: visual snow is geometry level 1. Ruling P4-R20: the inner mechanics effect writes no geometry. */
    @Test
    void visualSnowIsGeometryAndInnerMechanicsIsOmitted() {
        assertSame(Effects.GEOMETRY, Effects.resolve(id("visual/visual_snow")).orElseThrow());
        Identifier inner = id("cognitive/perceived_exposure_to_inner_mechanics_of_consciousness");
        assertTrue(Effects.isKnown(inner));
        assertTrue(Effects.resolve(inner).isEmpty());
    }

    @Test
    void styleDefaultsToNone() {
        assertEquals(-1, s.breakthroughStyle());
        s.setBreakthroughStyle(3);
        assertEquals(3, s.breakthroughStyle());
        s.clear();
        assertEquals(-1, s.breakthroughStyle());
    }

    /** The breakthrough style does not interpolate: it comes from {@code b} at {@code t >= 0.5}, as the geometry style does. */
    @Test
    void styleLerpFollowsGeometryRule() {
        MutableEffectIntensities a = new MutableEffectIntensities();
        MutableEffectIntensities b = new MutableEffectIntensities();
        a.setBreakthroughStyle(0);
        b.setBreakthroughStyle(5);
        s.lerp(a, b, 0.49f);
        assertEquals(0, s.breakthroughStyle());
        s.lerp(a, b, 0.5f);
        assertEquals(5, s.breakthroughStyle());
        s.copyFrom(a);
        assertEquals(0, s.breakthroughStyle());
        s.copyFrom(new MutableEffectIntensities());
        assertEquals(-1, s.breakthroughStyle());
    }

    /** Library section 4.3 fixes the serialized names and the ordinals. */
    @Test
    void styleNamesAndOrdinalsFixed() {
        assertEquals("5_meo_dmt", BreakthroughStyle.FIVE_MEO_DMT.getSerializedName());
        assertEquals(5, BreakthroughStyle.PCP.ordinal());
        assertEquals(BreakthroughStyle.KETAMINE, BreakthroughStyle.byOrdinal(3));
        String[] names = {"dmt", "5_meo_dmt", "ayahuasca", "ketamine", "salvia", "pcp"};
        assertEquals(names.length, BreakthroughStyle.values().length);
        for (int i = 0; i < names.length; i++) {
            assertEquals(names[i], BreakthroughStyle.byOrdinal(i).getSerializedName());
            assertEquals(i, BreakthroughStyle.byOrdinal(i).ordinal());
        }
    }

    @Tag("alloc")
    @Test
    void styleSinkDoesNotAllocate() {
        AllocationProbe.assertNoAllocation("style", () -> {
            s.clear();
            s.setBreakthroughStyle(2);
            s.breakthroughStyle();
        }, 20_000, 100_000);
    }

    @Test
    void indicesAreDenseAndStable() {
        for (int i = 0; i < Effects.COUNT; i++) {
            assertEquals(i, Effects.byIndex(i).index());
        }
        assertEquals(Effects.COUNT, Effects.all().size());
    }

    @Test
    void aliasResolvesToTarget() {
        assertEquals(Effects.AUTONOMOUS_ENTITIES, Effects.resolve(id("visual/entity_contact")).orElseThrow());
        assertSame(Effects.TRACERS, Effects.resolve(id("visual/tracers")).orElseThrow());
    }

    @Test
    void omittedIsKnownButUnresolved() {
        assertTrue(Effects.isKnown(id("physical/teeth_grinding")));
        assertTrue(Effects.resolve(id("physical/teeth_grinding")).isEmpty());
        assertTrue(Effects.isKnown(id("visual/entity_contact")));
        assertFalse(Effects.isKnown(id("visual/not_an_effect")));
    }

    @Test
    void levelsUseEqualBands() {
        assertEquals(1, Levels.level(0.01f, 4));
        assertEquals(4, Levels.level(1f, 4));
        assertEquals(0, Levels.level(0f, 4));
        assertEquals(2, Levels.level(0.5f, 4));
        assertEquals(3, Levels.level(0.51f, 4));
    }

    @Test
    void piecewiseIsLinearBetweenBandEnds() {
        float[] v = {0.2f, 0.5f, 1f};
        assertEquals(0f, Levels.piecewise(0f, v), 1e-6f);
        assertEquals(0.1f, Levels.piecewise(1f / 6f, v), 1e-6f);
        assertEquals(0.2f, Levels.piecewise(1f / 3f, v), 1e-6f);
        assertEquals(0.35f, Levels.piecewise(0.5f, v), 1e-6f);
        assertEquals(0.5f, Levels.piecewise(2f / 3f, v), 1e-5f);
        assertEquals(1f, Levels.piecewise(1f, v), 1e-6f);
        assertEquals(1f, Levels.piecewise(5f, v), 1e-6f);
    }

    @Test
    void sourceDefaultIsLegacyAndOverrideRestores() {
        ServerEffectSource original = EffectSources.server();
        try {
            ServerEffectSource custom = new ServerEffectSource() {
                @Override
                public boolean isActive(net.minecraft.server.level.ServerPlayer player) {
                    return true;
                }

                @Override
                public void write(net.minecraft.server.level.ServerPlayer player, EffectSink sink) {
                }
            };
            EffectSources.overrideForTest(custom);
            assertSame(custom, EffectSources.server());
            EffectSources.overrideForTest(null);
            assertTrue(EffectSources.server() instanceof moriz.orangesunshine.effect.legacy.LegacyServerSource);
        } finally {
            EffectSources.setServer(original);
        }
    }

    @Tag("alloc")
    @Test
    void sinkOperationsDoNotAllocate() {
        MutableEffectIntensities other = new MutableEffectIntensities();
        other.set(K, 0.5f);
        AllocationProbe.assertNoAllocation("sink", () -> {
            s.clear();
            s.add(K, 0.3f);
            s.get(K);
            s.isEmpty();
            s.copyFrom(other);
            s.lerp(s, other, 0.5f);
        }, 20_000, 100_000);
    }
}
