package moriz.orangesunshine.substance;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.config.SubstanceConfig;
import moriz.orangesunshine.entity.drug.DrugProperties;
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
     */
    public static void applyDose(ServerPlayer player, DoseLookup dose) {
        DrugProperties properties = DrugProperties.of(player);
        SubstanceState state = properties.getSubstances();
        state.decayTolerance(player.level().getGameTime(), config().clampedTimeScale());
        boolean changed = state.dose(dose.substance(), dose.route(), dose.tier(), SubstanceState.MAX_UNITS);
        for (SecondaryLookup also : dose.also()) {
            changed |= state.dose(also.substance(), also.route(), also.tier(), SubstanceState.MAX_UNITS);
        }
        if (changed) {
            properties.markDirty();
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
     * One server tick of the player's substances. Does nothing while no substance is active (FS 3.4).
     * Otherwise the tolerance decays to the current game time, the timelines advance, and the drug
     * state is marked dirty when a tier or phase changed.
     */
    public static void tickPlayer(ServerPlayer player) {
        DrugProperties properties = DrugProperties.of(player);
        SubstanceState state = properties.getSubstances();
        if (!state.isActive()) {
            return;
        }
        SubstanceConfig config = config();
        state.decayTolerance(player.level().getGameTime(), config.clampedTimeScale());
        if (state.tick(SubstanceManager.current(), config)) {
            properties.markDirty();
        }
    }
}
