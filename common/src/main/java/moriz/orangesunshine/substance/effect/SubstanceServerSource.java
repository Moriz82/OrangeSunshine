package moriz.orangesunshine.substance.effect;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.ServerEffectSource;
import moriz.orangesunshine.effect.legacy.LegacyInputs;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Plan 3 server source for Plan 4: a player's substances ({@link EffectEvaluator} at partial
 * tick 0), the FS 4.8 game-only states ({@link GameOnlyEffects}) and the consequence channels
 * ({@code ConsequenceState}: interactions, overdose, withdrawal, seizure). Mod initialization installs it
 * with {@code EffectSources.setServer}. Server thread only.
 */
public final class SubstanceServerSource implements ServerEffectSource {
    /** A dose, in any phase, an active game-only state or an active consequence channel. */
    @Override
    public boolean isActive(ServerPlayer player) {
        DrugProperties properties = DrugProperties.of(player);
        return properties.getSubstances().hasDose() || GameOnlyEffects.isActive(properties) || properties.getConsequences().hasEffects();
    }

    /** The game-only states first, so the tint of a tinting substance wins over a game-only overlay colour. */
    @Override
    public void write(ServerPlayer player, EffectSink sink) {
        DrugProperties properties = DrugProperties.of(player);
        GameOnlyEffects.write(properties, new LegacyInputs(), sink);
        EffectEvaluator.evaluate(properties.getSubstances(), SubstanceManager.current(), 0f,
                OrangeSunshine.getConfig().balancing.substances.breakthroughs, sink);
        properties.getConsequences().write(sink);
    }
}
