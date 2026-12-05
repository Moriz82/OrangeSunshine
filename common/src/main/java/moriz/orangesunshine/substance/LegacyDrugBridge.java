package moriz.orangesunshine.substance;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import net.minecraft.resources.Identifier;

/**
 * Temporary bridge from the substances to the old {@link DrugType} drugs, so the old post shaders
 * keep working until Plan 4 Task 7 removes them. Plan 4 Task 20 deletes this class together with its
 * {@code LegacyEffectMapping}, {@code LegacyInputs}, {@code LegacyServerSource} and
 * {@code LegacyClientSource}. It is not a second mapping from drugs to effect intensities: the
 * effect sources read the substances through {@code EffectEvaluator}.
 *
 * <p>Each client tick, every old drug that a dosed substance maps to gets the desired value
 * {@code curve x tier fraction} (the tier ordinal + 1 over 5, so heavy is 1), times the map's
 * factor. Several substances on one drug combine as {@code 1 - (1 - a)(1 - b)}. The value is set
 * directly: no criteria trigger, no {@code markDirty}. A drug that no dosed substance maps to keeps
 * its value, so {@code /drug set} and the game-only states still work.
 */
public final class LegacyDrugBridge {
    /** One old drug channel of a substance. */
    private record Channel(DrugType type, float factor) {
    }

    private static final Map<Identifier, Channel> CHANNELS = Map.ofEntries(
            channel("cannabis", DrugType.CANNABIS),
            channel("nicotine", DrugType.TOBACCO),
            channel("cocaine", DrugType.COCAINE),
            channel("lsd", DrugType.LSD),
            channel("ald52", DrugType.LSD),
            channel("lsa", DrugType.LSD),
            channel("25b_nbome", DrugType.LSD),
            channel("psilocybin", DrugType.RED_SHROOMS),
            channel("mescaline", DrugType.MESCALINE),
            channel("dmt", DrugType.DMT),
            channel("5_meo_dmt", DrugType.DMT),
            channel("ayahuasca", DrugType.DMT),
            channel("opium", DrugType.OPIUM),
            channel("morphine", DrugType.MORPHINE),
            channel("heroin", DrugType.MORPHINE),
            channel("oxycodone", DrugType.MORPHINE),
            channel("fentanyl", DrugType.MORPHINE),
            channel("codeine", DrugType.CODEINE),
            channel("kratom", DrugType.KRATOM),
            channel("alcohol", DrugType.ALCOHOL),
            channel("kava", DrugType.KAVA),
            channel("caffeine", DrugType.CAFFEINE),
            channel("atropine", DrugType.ATROPINE),
            channel("salvia", DrugType.SALVIA),
            channel("ketamine", DrugType.KETAMINE),
            channel("pcp", DrugType.KETAMINE),
            channel("two_cb", DrugType.TWO_CB),
            channel("mdma", DrugType.MDMA),
            channel("mda", DrugType.MDA),
            channel("pma", DrugType.PMA),
            channel("methamphetamine", DrugType.BATH_SALTS),
            channel("flakka", DrugType.BATH_SALTS),
            channel("bath_salts", DrugType.BATH_SALTS),
            Map.entry(OrangeSunshine.id("diazepam"), new Channel(DrugType.ALCOHOL, 0.5f)),
            Map.entry(OrangeSunshine.id("alprazolam"), new Channel(DrugType.ALCOHOL, 0.5f)));

    private static final float TIERS = PotencyTier.values().length;

    private LegacyDrugBridge() {
    }

    private static Map.Entry<Identifier, Channel> channel(String substance, DrugType type) {
        return Map.entry(OrangeSunshine.id(substance), new Channel(type, 1f));
    }

    /** Sets the old drug of each dosed substance in {@code index}. Called every client tick. */
    public static void apply(SubstanceState state, SubstanceIndex index, DrugProperties props) {
        state.resize(index);
        // Per drug registry id: the product of (1 - value) of its substances, NaN when none is dosed.
        float[] rest = null;
        for (int s = 0; s < index.size(); s++) {
            Phase phase = state.phase(s);
            if (phase == Phase.NONE) {
                continue;
            }
            Channel channel = CHANNELS.get(index.get(s).id());
            if (channel == null) {
                continue;
            }
            if (rest == null) {
                rest = new float[DrugType.REGISTRY.size()];
                Arrays.fill(rest, Float.NaN);
            }
            Optional<PotencyTier> tier = state.tier(s);
            float tierFraction = tier.isPresent() ? (tier.get().ordinal() + 1) / TIERS : 0f;
            float value = channel.factor() * Timeline.curve(phase, state.ticksInPhase(s), state.phaseTicks(s)) * tierFraction;
            int id = DrugType.REGISTRY.getId(channel.type());
            rest[id] = (Float.isNaN(rest[id]) ? 1f : rest[id]) * (1f - value);
        }
        if (rest == null) {
            return;
        }
        for (int id = 0; id < rest.length; id++) {
            if (!Float.isNaN(rest[id])) {
                props.getDrug(DrugType.REGISTRY.byId(id)).setDesiredValue(1f - rest[id]);
            }
        }
    }
}
