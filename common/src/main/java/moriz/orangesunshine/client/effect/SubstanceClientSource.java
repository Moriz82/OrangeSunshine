package moriz.orangesunshine.client.effect;

import org.jetbrains.annotations.Nullable;

import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.effect.legacy.LegacyInputs;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceManager;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.effect.EffectEvaluator;
import moriz.orangesunshine.substance.effect.GameOnlyEffects;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;

/**
 * The Plan 3 client source: the effect intensities of a player's synced {@link SubstanceState}
 * ({@link EffectEvaluator} at the frame's partial tick), the FS 4.8 game-only states
 * ({@link GameOnlyEffects}) and the synced consequence channels ({@code ConsequenceState}). It serves the local player and remote players (Plan 4 Task 14). The
 * client initialization installs it with {@code ClientEffectSources.set}.
 *
 * <p>For the local player the game-only states are mapped once per client tick ({@link #tick}) into
 * two snapshots (previous and current tick) that {@link #write} lerps by partial tick, so the
 * per-frame path does not allocate. Remote players map their game-only states on each call. Render
 * thread only.
 */
public final class SubstanceClientSource implements ClientEffectSource {
    public static final SubstanceClientSource INSTANCE = new SubstanceClientSource();

    private final LegacyInputs inputs = new LegacyInputs();
    private final MutableEffectIntensities previous = new MutableEffectIntensities();
    private final MutableEffectIntensities current = new MutableEffectIntensities();
    private final MutableEffectIntensities blended = new MutableEffectIntensities();
    @Nullable
    private AbstractClientPlayer local;

    private SubstanceClientSource() {
    }

    /** Once per client tick. A null player (no world) resets the game-only snapshots. */
    public static void tick(@Nullable LocalPlayer player) {
        INSTANCE.advance(player);
    }

    private void advance(@Nullable LocalPlayer player) {
        local = player;
        previous.copyFrom(current);
        current.clear();
        if (player != null) {
            GameOnlyEffects.write(DrugProperties.of(player), inputs, current);
        }
    }

    @Override
    public boolean isActive(AbstractClientPlayer player) {
        DrugProperties properties = DrugProperties.of(player);
        if (player == local) {
            return isActiveLocal(properties.getSubstances()) || properties.getConsequences().hasEffects();
        }
        return properties.getSubstances().hasDose() || GameOnlyEffects.isActive(properties) || properties.getConsequences().hasEffects();
    }

    @Override
    public void write(AbstractClientPlayer player, float partialTick, EffectSink sink) {
        DrugProperties properties = DrugProperties.of(player);
        if (player == local) {
            writeLocal(properties.getSubstances(), SubstanceManager.client(), partialTick, sink);
        } else {
            GameOnlyEffects.write(properties, new LegacyInputs(), sink);
            evaluateSubstances(properties.getSubstances(), SubstanceManager.client(), partialTick, sink);
        }
        properties.getConsequences().write(sink);
    }

    /** The local player's activity from its state and the game-only snapshots. Does not allocate. */
    boolean isActiveLocal(SubstanceState state) {
        return state.hasDose() || !current.isEmpty() || !previous.isEmpty();
    }

    /**
     * The local player's intensities: the lerped game-only snapshots first, then the substances, so
     * the tint of a tinting substance wins over a game-only overlay colour. Does not allocate.
     */
    void writeLocal(SubstanceState state, SubstanceIndex index, float partialTick, EffectSink sink) {
        blended.lerp(previous, current, partialTick);
        for (int i = 0; i < Effects.COUNT; i++) {
            sink.add(Effects.byIndex(i), blended.get(i));
        }
        if (blended.get(Effects.COLOUR_TINTING) > 0f) {
            sink.setTintRgb(blended.tintRgb());
        }
        evaluateSubstances(state, index, partialTick, sink);
    }

    /**
     * The substance intensities of the local and of remote players, with the server's breakthrough switch
     * ({@link SubstanceManager#clientTiming()}, FS 13). Does not allocate.
     */
    static void evaluateSubstances(SubstanceState state, SubstanceIndex index, float partialTick, EffectSink sink) {
        EffectEvaluator.evaluate(state, index, partialTick, SubstanceManager.clientTiming().breakthroughs, sink);
    }
}
