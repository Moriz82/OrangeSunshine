package moriz.orangesunshine.effect.legacy;

import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.ServerEffectSource;
import moriz.orangesunshine.effect.MutableEffectIntensities;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.server.level.ServerPlayer;

/** Default server source until Plan 3 installs its own. It maps the current drug state on each call. */
public final class LegacyServerSource implements ServerEffectSource {
    @Override
    public boolean isActive(ServerPlayer player) {
        MutableEffectIntensities scratch = new MutableEffectIntensities();
        write(player, scratch);
        return !scratch.isEmpty();
    }

    @Override
    public void write(ServerPlayer player, EffectSink sink) {
        LegacyInputs in = new LegacyInputs();
        in.readFrom(DrugProperties.of(player));
        LegacyEffectMapping.map(in, sink);
    }
}
