package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.List;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.effect.ClientEffectSource;
import moriz.orangesunshine.client.effect.ClientEffectSources;
import moriz.orangesunshine.client.effect.SubstanceClientSource;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.DoseEngine;
import moriz.orangesunshine.substance.DoseLookup;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.Route;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The substance case of the client playtests of both loaders (Plan 3 Task 4): a substance dose
 * drives the client effect source and, through the legacy bridge, the old post shaders. It doses
 * through the dose engine directly, so it can put the dose at its peak in the same server task. The
 * drug cases ({@link PlaytestDrugs}) dose through {@code /drug @s dose} since Plan 3 Task 16.
 */
public final class PlaytestSubstances {
    /** The check name of the case. */
    public static final String CASE = "substance_lsd_heavy";

    private PlaytestSubstances() {
    }

    /**
     * The debug dose: lsd at heavy under the tongue through {@link DoseEngine#applyDose}, put at the
     * start of its peak, so the case does not wait for the onset. Run it on the server thread.
     */
    public static void doseLsdHeavyAtPeak(ServerPlayer player) {
        int lsd = SubstanceManager.current().indexOf(OrangeSunshine.id("lsd"));
        DoseEngine.applyDose(player, new DoseLookup(lsd, Route.SUBLINGUAL, PotencyTier.HEAVY, List.of()));
        DrugProperties.of(player).getSubstances().setPhaseForTest(lsd, Phase.PEAK, 0);
    }

    /** Clears every substance dose of {@code player}. Run it on the server thread. */
    public static void clearDoses(ServerPlayer player) {
        DrugProperties.of(player).getSubstances().clearDoses();
    }

    /**
     * The problems of the installed client effect source for {@code player} after
     * {@link #doseLsdHeavyAtPeak}: it must be the {@link SubstanceClientSource}, report the player
     * and write {@code visual/visual_drifting} (lsd lists it from light). Run it on the client thread.
     */
    public static List<String> clientSourceProblems(LocalPlayer player) {
        List<String> problems = new ArrayList<>();
        ClientEffectSource source = ClientEffectSources.get();
        if (!(source instanceof SubstanceClientSource)) {
            problems.add("the client effect source is " + source.getClass().getName() + ", not SubstanceClientSource");
        }
        if (!source.isActive(player)) {
            problems.add("the client effect source does not report the dosed player");
        }
        MutableEffectIntensities out = new MutableEffectIntensities();
        source.write(player, 0f, out);
        if (!(out.get(Effects.VISUAL_DRIFTING) > 0f)) {
            problems.add("the client effect source writes visual_drifting " + out.get(Effects.VISUAL_DRIFTING) + " for lsd at heavy");
        }
        return problems;
    }
}
