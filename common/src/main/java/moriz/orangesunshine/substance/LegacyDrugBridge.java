package moriz.orangesunshine.substance;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.Drug;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.entity.drug.type.SimpleDrug;
import net.minecraft.resources.Identifier;

/**
 * Temporary bridge from the substances to the old {@link DrugType} drugs, so the old post shaders
 * keep working until Plan 4 Task 7 removes them. Plan 4 Task 20 deletes this class together with its
 * {@code LegacyEffectMapping}, {@code LegacyInputs}, {@code LegacyServerSource} and
 * {@code LegacyClientSource}. It is not a second mapping from drugs to effect intensities: the
 * effect sources read the substances through {@code EffectEvaluator}.
 *
 * <p>Each client tick and right after each {@code MsgDrugProperties}, every old drug that a dosed
 * substance maps to gets {@code curve x tier fraction} (the tier ordinal + 1 over 5, so heavy is 1),
 * times the map's factor. Several substances on one drug combine as {@code 1 - (1 - a)(1 - b)}. The
 * value is set as the desired and the active value: the curve already ramps, and a payload, which
 * carries the server's 0 for every bridged drug, does not drop the old shaders (ruling P3-R14). It
 * is set directly: no criteria trigger, no {@code markDirty}. A drug that the bridge drove on the
 * last call and no longer drives goes to 0 once. A drug that no dosed substance maps to keeps its
 * value, so {@code /drug set} and the game-only states still work. Each {@link DrugProperties}
 * owns one bridge, which remembers the drugs it drove.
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

    /** Per drug registry id: the product of (1 - value) of its dosed substances, NaN when none. Null until a mapped substance is dosed. */
    @Nullable
    private float[] rest;
    /** Per drug registry id: true when the last {@link #apply} drove the drug. */
    @Nullable
    private boolean[] driven;

    private static Map.Entry<Identifier, Channel> channel(String substance, DrugType type) {
        return Map.entry(OrangeSunshine.id(substance), new Channel(type, 1f));
    }

    /** Sets the old drug of each dosed substance in {@code index}, and 0 on a drug released since the last call. */
    public void apply(SubstanceState state, SubstanceIndex index, DrugProperties props) {
        state.resize(index);
        if (rest != null) {
            Arrays.fill(rest, Float.NaN);
        }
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
                driven = new boolean[rest.length];
            }
            float value = value(state, s, phase, channel);
            int id = DrugType.REGISTRY.getId(channel.type());
            rest[id] = (Float.isNaN(rest[id]) ? 1f : rest[id]) * (1f - value);
        }
        if (rest == null) {
            return;
        }
        for (int id = 0; id < rest.length; id++) {
            boolean drives = !Float.isNaN(rest[id]);
            if (drives || driven[id]) {
                set(props.getDrug(DrugType.REGISTRY.byId(id)), drives ? 1f - rest[id] : 0f);
            }
            driven[id] = drives;
        }
    }

    /**
     * The value that {@link #apply} gives the old drug {@code type} for {@code state}, without
     * changing any drug. The server does not run the bridge (ruling P3-R14), so old drug code that
     * must act on the server (sleep deprivation reset by caffeine and cocaine, FS 4.8) reads this.
     */
    public static float drive(SubstanceState state, SubstanceIndex index, DrugType type) {
        state.resize(index);
        float rest = 1f;
        for (int s = 0; s < index.size(); s++) {
            Phase phase = state.phase(s);
            Channel channel = phase == Phase.NONE ? null : CHANNELS.get(index.get(s).id());
            if (channel != null && channel.type() == type) {
                rest *= 1f - value(state, s, phase, channel);
            }
        }
        return 1f - rest;
    }

    private static float value(SubstanceState state, int s, Phase phase, Channel channel) {
        Optional<PotencyTier> tier = state.tier(s);
        float tierFraction = tier.isPresent() ? (tier.get().ordinal() + 1) / TIERS : 0f;
        return channel.factor() * Timeline.curve(phase, state.ticksInPhase(s), state.phaseTicks(s)) * tierFraction;
    }

    private static void set(Drug drug, float value) {
        drug.setDesiredValue(value);
        if (drug instanceof SimpleDrug simple) {
            simple.setActiveValue(value);
        }
    }
}
