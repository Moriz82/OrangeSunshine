package moriz.orangesunshine.test;

import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.effect.EffectSources;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.effect.ServerEffectSource;
import moriz.orangesunshine.effect.legacy.LegacyEffectMapping;
import moriz.orangesunshine.effect.legacy.LegacyInputs;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.LegacyDrugBridge;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.effect.SubstanceServerSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/**
 * GameTests for the Plan 3 effect sources (Plan 3 Task 4): the server source that Plan 4 reads,
 * the FS 4.8 game-only states and the temporary {@link LegacyDrugBridge}. The mock players are not
 * in the player list, so the tests tick them with {@link DoseEngine#tickPlayer}.
 */
final class EffectSourceTests {
    static final String BRIDGE = "bridge_drives_legacy_channel";
    static final String SERVER_SOURCE = "server_source_reports_dosed_player";
    static final String DEFAULTS = "sources_replace_legacy_defaults";
    static final String GAME_ONLY = "game_only_states_write_through_legacy_mapping";

    private EffectSourceTests() {
    }

    private static int index(String path) {
        return SubstanceManager.current().indexOf(OrangeSunshine.id(path));
    }

    private static DoseLookup lsdCommon() {
        return new DoseLookup(index("lsd"), Route.SUBLINGUAL, PotencyTier.COMMON, List.of());
    }

    private static double desired(DrugProperties properties, DrugType type) {
        return ((SimpleDrug) properties.getDrug(type)).getDesiredValue();
    }

    /**
     * The bridge sets the old LSD drug to curve x tier fraction (peak 1 x common 3/5) once the
     * engine has ticked the dose into its peak, so the old shaders keep working. A drug that no
     * active substance drives keeps its value.
     */
    static void bridgeDrivesLegacyChannel(GameTestHelper helper) {
        ServerPlayer player = DoseTests.mockPlayer(helper);
        DrugProperties properties = DrugProperties.of(player);
        int lsd = index("lsd");
        DoseEngine.applyDose(player, lsdCommon());
        SubstanceState state = properties.getSubstances();
        for (int tick = 0; tick < 10_000 && state.phase(lsd) != Phase.PEAK; tick++) {
            DoseEngine.tickPlayer(player);
        }
        helper.assertValueEqual(Phase.PEAK, state.phase(lsd), "lsd phase after the engine loop");
        helper.assertValueEqual(0f, properties.getDrugValue(DrugType.LSD), "old LSD drug before the bridge");
        properties.getDrug(DrugType.CANNABIS).setDesiredValue(0.4);

        LegacyDrugBridge.apply(state, SubstanceManager.current(), properties);
        helper.assertTrue(Math.abs(desired(properties, DrugType.LSD) - 0.6) < 1e-6,
                "old LSD drug after the bridge is 0.6, got " + desired(properties, DrugType.LSD));
        helper.assertValueEqual(0.4, desired(properties, DrugType.CANNABIS), "old cannabis drug, which no substance drives");
        properties.getDrug(DrugType.LSD).update(properties);
        helper.assertTrue(properties.getDrugValue(DrugType.LSD) > 0f, "old LSD drug active value after one drug update");
        helper.succeed();
    }

    /** The installed server source reports a dosed player and writes its intensities, and leaves a sober player out. */
    static void serverSourceReportsDosedPlayer(GameTestHelper helper) {
        ServerPlayer player = DoseTests.mockPlayer(helper);
        ServerPlayer sober = DoseTests.mockPlayer(helper);
        DoseEngine.applyDose(player, lsdCommon());
        DrugProperties.of(player).getSubstances().setPhaseForTest(index("lsd"), Phase.PEAK, 0);

        ServerEffectSource source = EffectSources.server();
        helper.assertTrue(source.isActive(player), "the server source reports the dosed player");
        MutableEffectIntensities out = new MutableEffectIntensities();
        source.write(player, out);
        helper.assertTrue(Math.abs(out.get(Effects.VISUAL_DRIFTING) - 0.3f) < 1e-6f,
                "lsd common at its peak gives visual_drifting 3 of 10 units, got " + out.get(Effects.VISUAL_DRIFTING));
        helper.assertFalse(source.isActive(sober), "the server source leaves the sober player out");
        MutableEffectIntensities soberOut = new MutableEffectIntensities();
        source.write(sober, soberOut);
        helper.assertTrue(soberOut.isEmpty(), "the sober player has no intensities");
        helper.succeed();
    }

    /**
     * Mod initialization replaces Plan 4's legacy server source. The GameTest servers have no
     * client, so the client half ({@code ClientEffectSources.get()} is a {@code SubstanceClientSource})
     * is checked in the client playtests.
     */
    static void sourcesReplaceLegacyDefaults(GameTestHelper helper) {
        helper.assertTrue(EffectSources.server() instanceof SubstanceServerSource,
                "the server effect source is " + EffectSources.server().getClass().getName());
        helper.succeed();
    }

    /**
     * FS 4.8: the game-only states (here warmth) write through Plan 4's legacy mapping, and a legacy
     * drug that has a substance file (LSD) writes nothing there, because its substance owns it.
     */
    static void gameOnlyStatesWriteThroughLegacyMapping(GameTestHelper helper) {
        ServerPlayer player = DoseTests.mockPlayer(helper);
        DrugProperties properties = DrugProperties.of(player);
        properties.getDrug(DrugType.WARMTH).setDesiredValue(1);
        properties.getDrug(DrugType.LSD).setDesiredValue(1);
        for (int i = 0; i < 20; i++) {
            properties.getDrug(DrugType.WARMTH).update(properties);
            properties.getDrug(DrugType.LSD).update(properties);
        }
        MutableEffectIntensities legacy = new MutableEffectIntensities();
        LegacyInputs inputs = new LegacyInputs();
        inputs.readFrom(properties);
        LegacyEffectMapping.map(inputs, legacy);
        helper.assertTrue(legacy.get(Effects.VISUAL_DRIFTING) > 0f, "the full legacy mapping maps the old LSD drug");

        ServerEffectSource source = EffectSources.server();
        helper.assertTrue(source.isActive(player), "warmth makes the player active");
        MutableEffectIntensities out = new MutableEffectIntensities();
        source.write(player, out);
        helper.assertTrue(out.get(Effects.INCREASED_BODILY_TEMPERATURE) > 0f, "warmth writes increased_bodily_temperature");
        helper.assertValueEqual(0xFF8000, out.tintRgb(), "warmth overlay colour");
        helper.assertValueEqual(0f, out.get(Effects.VISUAL_DRIFTING), "the old LSD drug writes nothing through the source");
        helper.assertValueEqual(0f, out.get(Effects.COLOUR_SHIFTING), "the old LSD drug writes no colour shifting");
        helper.succeed();
    }
}
