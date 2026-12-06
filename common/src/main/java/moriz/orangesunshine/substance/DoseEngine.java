package moriz.orangesunshine.substance;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.advancement.PSCriteria;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Server side of the dose model: applies doses to a player's {@link SubstanceState} and ticks it.
 * The state sync follows from {@link SubstanceState#tick} and the doses: {@link DrugProperties} is
 * marked dirty when a tier or phase changed or a dose changed the units, and sends the state at the
 * end of the server tick (FS 3.4).
 */
public final class DoseEngine {
    /** Judgment call 20: the smoked substances that count for the smoker's cough. */
    private static final Identifier NICOTINE = OrangeSunshine.id("nicotine");
    private static final Identifier CANNABIS = OrangeSunshine.id("cannabis");

    private DoseEngine() {
    }

    private static SubstanceConfig config() {
        return OrangeSunshine.getConfig().balancing.substances;
    }

    /**
     * Applies {@code dose} (an index into {@link SubstanceManager#current()}) and each of its
     * secondary doses ({@link DoseLookup#also()}, ruling P3-R9) as a normal dose of its substance on
     * its resolved route. The tolerance decays to the current game time first (FS 3.4).
     *
     * <p>A dose that changed the state marks the drug state dirty, so it is sent at the end of the
     * tick even when no tier changed: the client's intensity ramp reads units (FS 3.1). A dose that
     * the cap absorbs sends nothing, so redose spam sends no payload per tick (Review Focus 4).
     * A dose that changed the state fires {@code orangesunshine:drug_effects_changed}. A dose that
     * changed nothing cannot add a dosed substance, so it fires nothing.
     */
    public static void applyDose(ServerPlayer player, DoseLookup dose) {
        DrugProperties properties = DrugProperties.of(player);
        SubstanceState state = properties.getSubstances();
        long gameTime = player.level().getGameTime();
        state.decayTolerance(gameTime, config().clampedTimeScale());
        boolean changed = dose(properties, state, dose.substance(), dose.route(), dose.tier());
        recordSmoked(properties, dose.substance(), dose.route(), dose.tier(), gameTime);
        for (SecondaryLookup also : dose.also()) {
            changed |= dose(properties, state, also.substance(), also.route(), also.tier());
            recordSmoked(properties, also.substance(), also.route(), also.tier(), gameTime);
        }
        if (changed) {
            properties.markDirty();
            PSCriteria.DRUG_EFFECTS_CHANGED.trigger(player, state, SubstanceManager.current());
        }
    }

    /**
     * One dose of {@code substance}. A dose that changed the state tells the old drug of the same
     * id ({@link DrugProperties#onDosed}): a new alcohol dose allows the next hangover.
     */
    private static boolean dose(DrugProperties properties, SubstanceState state, int substance, Route route, PotencyTier tier) {
        boolean changed = state.dose(substance, route, tier, SubstanceState.MAX_UNITS);
        if (changed) {
            properties.onDosed(SubstanceManager.current().get(substance).id());
        }
        return changed;
    }

    /** Judgment call 20: smoked nicotine and cannabis count toward the smoker's cough. */
    private static void recordSmoked(DrugProperties properties, int substance, Route route, PotencyTier tier, long gameTime) {
        if (route != Route.SMOKED) {
            return;
        }
        Identifier id = SubstanceManager.current().get(substance).id();
        if (id.equals(NICOTINE) || id.equals(CANNABIS)) {
            properties.getConsequences().recordSmoked(tier.units(), gameTime);
        }
    }

    /**
     * Doses the use of {@code main} with {@code offHand} in the other hand ({@link SubstanceIndex#forItem}
     * on the server's substances). Only a server player is dosed. Call it before the use consumes
     * the stacks: an empty stack has no dose.
     *
     * @return true when the use has a dose (on the client too, where nothing is applied)
     */
    public static boolean applyItemDose(LivingEntity user, ItemStack main, ItemStack offHand) {
        Optional<DoseLookup> dose = SubstanceManager.forLevel(user.level()).forItem(main, offHand);
        if (dose.isPresent() && user instanceof ServerPlayer player) {
            applyDose(player, dose.get());
        }
        return dose.isPresent();
    }

    /**
     * One server tick of the player's substances and their consequences. Does nothing while no
     * substance is active and no consequence runs (FS 3.4). Otherwise the tolerance decays to the
     * current game time, the timelines advance, and the drug state is marked dirty when a tier or
     * phase changed. Then the consequence channels count down, {@link ConsequenceTicker} applies the
     * interactions, overdose, craving and smoker's cough, and {@link SeizureTrigger} rolls.
     */
    public static void tickPlayer(ServerPlayer player) {
        DrugProperties properties = DrugProperties.of(player);
        SubstanceState state = properties.getSubstances();
        ConsequenceState consequences = properties.getConsequences();
        SubstanceConfig config = config();
        long gameTime = player.level().getGameTime();
        boolean active = state.isActive();
        if (!active && !consequences.hasEffects() && !ConsequenceTicker.coughs(consequences, gameTime, config)) {
            return;
        }
        SubstanceIndex index = SubstanceManager.current();
        if (active) {
            state.decayTolerance(gameTime, config.clampedTimeScale());
            if (state.tick(index, config)) {
                properties.markDirty();
            }
        } else {
            state.clearWornOff();
        }
        if (consequences.tick()) {
            properties.markDirty();
        }
        ConsequenceTicker.tick(player, state, index, config);
        SeizureTrigger.tick(player, state, index, OrangeSunshine.getConfig().balancing.seizure);
    }
}
