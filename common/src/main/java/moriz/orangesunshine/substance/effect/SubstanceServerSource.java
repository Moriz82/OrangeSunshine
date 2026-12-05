package moriz.orangesunshine.substance.effect;

import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.ServerEffectSource;
import moriz.orangesunshine.effect.legacy.LegacyInputs;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Plan 3 server source for Plan 4: a player's substances ({@link EffectEvaluator} at partial
 * tick 0) and the FS 4.8 game-only states ({@link GameOnlyEffects}). Mod initialization installs it
 * with {@code EffectSources.setServer}. Server thread only.
 */
public final class SubstanceServerSource implements ServerEffectSource {
    /** A dose, in any phase, or an active game-only state. */
    @Override
    public boolean isActive(ServerPlayer player) {
        DrugProperties properties = DrugProperties.of(player);
        return properties.getSubstances().hasDose() || GameOnlyEffects.isActive(properties);
    }

    /** The game-only states first, so the tint of a tinting substance wins over a game-only overlay colour. */
    @Override
    public void write(ServerPlayer player, EffectSink sink) {
        DrugProperties properties = DrugProperties.of(player);
        GameOnlyEffects.write(properties, new LegacyInputs(), sink);
        EffectEvaluator.evaluate(properties.getSubstances(), SubstanceManager.current(), 0f, sink);
        writeConsequences(player, sink);
    }

    /**
     * Extension point for Plan 3 Task 6: the contributions of the player's {@code ConsequenceState}
     * (interactions and overdose, FS 4.5 and 4.6). Task 6 also makes {@link #isActive} true while the
     * player has a {@code ConsequenceState} entry.
     */
    private static void writeConsequences(ServerPlayer player, EffectSink sink) {
    }
}
