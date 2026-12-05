package moriz.orangesunshine.client.effect;

import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.effect.legacy.LegacyEffectMapping;
import moriz.orangesunshine.effect.legacy.LegacyInputs;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;

/**
 * Default client source until Plan 3 installs its own. The local player is mapped once per client tick into two
 * snapshots (previous and current tick) that {@link #write} lerps by partial tick, so the per-frame path does not
 * allocate. Other players are mapped on each call. Render thread only.
 */
public final class LegacyClientSource implements ClientEffectSource {
    public static final LegacyClientSource INSTANCE = new LegacyClientSource();

    private final LegacyInputs inputs = new LegacyInputs();
    private final MutableEffectIntensities previous = new MutableEffectIntensities();
    private final MutableEffectIntensities current = new MutableEffectIntensities();
    private final MutableEffectIntensities blended = new MutableEffectIntensities();
    private AbstractClientPlayer local;

    /** Once per client tick. A null player (no world) resets the snapshots. */
    public static void tick(LocalPlayer player) {
        INSTANCE.advance(player);
    }

    private void advance(LocalPlayer player) {
        local = player;
        previous.copyFrom(current);
        current.clear();
        if (player != null) {
            inputs.readFrom(DrugProperties.of(player));
            LegacyEffectMapping.map(inputs, current);
        }
    }

    @Override
    public boolean isActive(AbstractClientPlayer player) {
        if (player == local) {
            return !current.isEmpty() || !previous.isEmpty();
        }
        MutableEffectIntensities scratch = new MutableEffectIntensities();
        mapRemote(player, scratch);
        return !scratch.isEmpty();
    }

    @Override
    public void write(AbstractClientPlayer player, float partialTick, EffectSink sink) {
        if (player != local) {
            mapRemote(player, sink);
            return;
        }
        blended.lerp(previous, current, partialTick);
        for (int i = 0; i < Effects.COUNT; i++) {
            sink.add(Effects.byIndex(i), blended.get(i));
        }
        sink.setTintRgb(blended.tintRgb());
        sink.setGeometryStyle(blended.geometryStyle());
    }

    private static void mapRemote(AbstractClientPlayer player, EffectSink sink) {
        LegacyInputs in = new LegacyInputs();
        in.readFrom(DrugProperties.of(player));
        LegacyEffectMapping.map(in, sink);
    }
}
