package moriz.orangesunshine.substance;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.ConsequenceState.Channel;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * The seizure trigger (FS judgment call 25, owner decision 2026-12-03). A substance whose FS 4.9
 * list includes {@code physical/seizure} can trigger a seizure at the heavy tier or when its
 * overdose line is crossed. Classic psychedelics never list it (R24), and no benzodiazepine
 * withdrawal is modelled. The roll comes once per second with {@code seizure.chancePerSecond},
 * then {@code seizure.cooldownTicks} pass before the next one can come.
 *
 * <p>A seizure is a no-flash collapse event: {@code physical/seizure} at 1.0 for
 * {@code seizure.collapseTicks}, then {@link #DAZED_TICKS} of slowness and {@code physical/nausea}
 * at {@link #DAZED_NAUSEA}. It deals no damage. Plan 4 owns the client presentation.
 */
public final class SeizureTrigger {
    /** The dazed after-effect: slowness and nausea for this many ticks. */
    public static final int DAZED_TICKS = 200;
    public static final float DAZED_NAUSEA = 0.6f;
    /** The roll comes once per second. */
    private static final int ROLL_INTERVAL = 20;
    private static final Identifier SEIZURE = OrangeSunshine.id("physical/seizure");

    private SeizureTrigger() {
    }

    /**
     * True when a seizure starts for {@code s} at {@code tier}.
     *
     * @param overdoseLineCrossed the effective units of {@code s} reach its overdose line
     * @param ticksSinceLast engine ticks since the player's last seizure
     * @param roll a uniform random value in [0, 1)
     */
    public static boolean shouldTrigger(Substance s, PotencyTier tier, boolean overdoseLineCrossed, long ticksSinceLast, float roll,
            SubstanceConfig cfg) {
        if (!canTrigger(s, tier, overdoseLineCrossed)) {
            return false;
        }
        return ticksSinceLast >= cfg.seizure.cooldownTicks && roll < cfg.seizure.chancePerSecond;
    }

    /** True when {@code s} lists {@code physical/seizure} and is at heavy or over its overdose line. */
    public static boolean canTrigger(Substance s, PotencyTier tier, boolean overdoseLineCrossed) {
        return listsSeizure(s) && (tier == PotencyTier.HEAVY || overdoseLineCrossed);
    }

    /** True when the substance lists {@code physical/seizure} (FS 4.9). Does not allocate. */
    public static boolean listsSeizure(Substance s) {
        for (EffectEntry entry : s.effects()) {
            if (entry.effect().equals(SEIZURE)) {
                return true;
            }
        }
        return false;
    }

    /**
     * One engine tick, after {@link ConsequenceState#tick}: a seizure that ended starts the dazed
     * after-effect, and once per second the player rolls once while no seizure runs.
     */
    public static void tick(ServerPlayer player, SubstanceState state, SubstanceIndex index, SubstanceConfig cfg) {
        DrugProperties properties = DrugProperties.of(player);
        ConsequenceState consequences = properties.getConsequences();
        if (consequences.endedThisTick(Channel.SEIZURE)) {
            consequences.start(Channel.DAZED_NAUSEA, DAZED_NAUSEA, DAZED_TICKS);
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DAZED_TICKS, 0));
            properties.markDirty();
        }
        if (++consequences.seizureRollTicks < ROLL_INTERVAL) {
            return;
        }
        consequences.seizureRollTicks = 0;
        if (consequences.isActive(Channel.SEIZURE) || !state.hasDose()) {
            return;
        }
        if (roll(state, index, consequences.ticksSinceSeizure, player.getRandom(), cfg)) {
            consequences.start(Channel.SEIZURE, 1f, cfg.seizure.collapseTicks);
            consequences.ticksSinceSeizure = 0;
            properties.markDirty();
        }
    }

    /**
     * The roll of one second. The first dosed substance that can trigger decides, and the player
     * rolls once, so a second seizure substance does not raise the chance. Draws from
     * {@code random} only when a substance can trigger.
     */
    static boolean roll(SubstanceState state, SubstanceIndex index, long ticksSinceLast, RandomSource random, SubstanceConfig cfg) {
        for (int s = 0; s < index.size(); s++) {
            Optional<PotencyTier> tier = state.tier(s);
            if (tier.isEmpty()) {
                continue;
            }
            Substance substance = index.get(s);
            boolean crossed = substance.overdose().isPresent() && state.effectiveUnits(s) >= substance.overdose().get().lineUnits();
            if (canTrigger(substance, tier.get(), crossed)) {
                return shouldTrigger(substance, tier.get(), crossed, ticksSinceLast, random.nextFloat(), cfg);
            }
        }
        return false;
    }
}
