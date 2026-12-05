package moriz.orangesunshine.substance;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Immutable snapshot of the loaded substances. Indexes follow the sorted substance id order. The
 * lookups, with their secondary doses, are resolved once when the snapshot is built, so
 * {@link #indexOf}, {@link #forItem}, {@link #forFluid} and {@link #effectKeys} do not allocate.
 */
public final class SubstanceIndex {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final SubstanceIndex EMPTY = of(List.of());

    private final List<Substance> substances;
    private final Object2IntMap<Identifier> byIdOrAlias = new Object2IntOpenHashMap<>();
    /** Main-hand device to off-hand item. */
    private final Map<Identifier, Map<Identifier, Optional<DoseLookup>>> viaDevice = new HashMap<>();
    private final Map<Identifier, Optional<DoseLookup>> byItem = new HashMap<>();
    private final Map<Identifier, FluidDoses> byFluid = new HashMap<>();
    private final EffectKey[][] effectKeys;

    /** The sources of one fluid by ascending minimum distillation count. */
    private record FluidDoses(int[] distillation, List<Optional<DoseLookup>> lookups) {
    }

    private SubstanceIndex(List<Substance> sorted) {
        this.substances = sorted;
        this.effectKeys = new EffectKey[sorted.size()][];
        byIdOrAlias.defaultReturnValue(-1);
        for (int i = 0; i < sorted.size(); i++) {
            byIdOrAlias.put(sorted.get(i).id(), i);
        }
        for (int i = 0; i < sorted.size(); i++) {
            Substance substance = sorted.get(i);
            for (String alias : substance.aliases()) {
                Identifier aliasId = substance.id().withPath(alias);
                int previous = byIdOrAlias.putIfAbsent(aliasId, i);
                if (previous != -1 && previous != i) {
                    LOGGER.warn("Substance alias {} of {} is already used by {}; ignored", aliasId, substance.id(), sorted.get(previous).id());
                }
            }
        }
        Map<Identifier, TreeMap<Integer, Optional<DoseLookup>>> fluids = new HashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            Substance substance = sorted.get(i);
            for (SubstanceRoute route : substance.routes()) {
                for (DoseSource source : route.sources()) {
                    Optional<DoseLookup> lookup = Optional.of(new DoseLookup(i, route.route(), source.tier(),
                            secondaries(source.also(), route.route(), substance)));
                    if (source.fluid().isPresent()) {
                        if (fluids.computeIfAbsent(source.fluid().get(), fluid -> new TreeMap<>()).putIfAbsent(source.distillation(), lookup) != null) {
                            LOGGER.warn("Dose source {} (distillation {}) of substance {} is already claimed by an earlier substance; ignored",
                                    source.fluid().get(), source.distillation(), substance.id());
                        }
                    } else if (source.via().isPresent()) {
                        claim(viaDevice.computeIfAbsent(source.via().get(), device -> new HashMap<>()), source.item().orElseThrow(), lookup, substance);
                    } else {
                        claim(byItem, source.item().orElseThrow(), lookup, substance);
                    }
                }
            }
            List<EffectEntry> entries = substance.effects();
            EffectKey[] keys = new EffectKey[entries.size()];
            for (int e = 0; e < keys.length; e++) {
                Identifier effect = entries.get(e).effect();
                if (!Effects.isKnown(effect)) {
                    LOGGER.warn("Substance {} lists effect {}, which the effect library does not know; it writes nothing", substance.id(), effect);
                }
                keys[e] = Effects.resolve(effect).orElse(null);
            }
            effectKeys[i] = keys;
        }
        fluids.forEach((fluid, doses) -> byFluid.put(fluid, new FluidDoses(
                doses.keySet().stream().mapToInt(Integer::intValue).toArray(), List.copyOf(doses.values()))));
    }

    /** Builds a snapshot. A repeated id keeps its first substance. */
    public static SubstanceIndex of(Collection<Substance> substances) {
        List<Substance> sorted = new ArrayList<>(substances);
        sorted.sort(Comparator.comparing(Substance::id));
        List<Substance> unique = new ArrayList<>(sorted.size());
        for (Substance substance : sorted) {
            if (!unique.isEmpty() && unique.get(unique.size() - 1).id().equals(substance.id())) {
                LOGGER.warn("Substance {} is defined twice; the second definition is ignored", substance.id());
                continue;
            }
            unique.add(substance);
        }
        return new SubstanceIndex(List.copyOf(unique));
    }

    /**
     * Resolves secondary doses. The route is the primary route when the secondary substance has it,
     * else its first route. An unknown substance is logged and skipped.
     */
    private List<SecondaryLookup> secondaries(List<SecondaryDose> also, Route primary, Substance substance) {
        List<SecondaryLookup> lookups = new ArrayList<>(also.size());
        for (SecondaryDose dose : also) {
            int target = byIdOrAlias.getInt(dose.substance());
            if (target == -1) {
                LOGGER.warn("Substance {} has a secondary dose of {}, which is not a substance; ignored", substance.id(), dose.substance());
                continue;
            }
            List<SubstanceRoute> routes = substances.get(target).routes();
            Route route = routes.stream().anyMatch(candidate -> candidate.route() == primary) ? primary : routes.get(0).route();
            lookups.add(new SecondaryLookup(target, route, dose.tier()));
        }
        return lookups;
    }

    private static void claim(Map<Identifier, Optional<DoseLookup>> map, Identifier key, Optional<DoseLookup> lookup, Substance substance) {
        if (map.putIfAbsent(key, lookup) != null) {
            LOGGER.warn("Dose source {} of substance {} is already claimed by an earlier substance; ignored", key, substance.id());
        }
    }

    public int size() {
        return substances.size();
    }

    /** The index of a substance id or alias, or -1 when unknown. */
    public int indexOf(Identifier idOrAlias) {
        return byIdOrAlias.getInt(idOrAlias);
    }

    public Substance get(int index) {
        return substances.get(index);
    }

    /** Every substance in index order. */
    public List<Substance> substances() {
        return substances;
    }

    /**
     * The dose of using {@code main}. A device in the main hand (bong, smoking_pipe or rig) doses the
     * item in {@code offHand} and nothing when the off hand holds no item it accepts.
     */
    public Optional<DoseLookup> forItem(ItemStack main, ItemStack offHand) {
        if (main.isEmpty()) {
            return Optional.empty();
        }
        Identifier mainId = BuiltInRegistries.ITEM.getKey(main.getItem());
        Map<Identifier, Optional<DoseLookup>> device = viaDevice.get(mainId);
        if (device != null) {
            return offHand.isEmpty()
                    ? Optional.empty()
                    : device.getOrDefault(BuiltInRegistries.ITEM.getKey(offHand.getItem()), Optional.empty());
        }
        return byItem.getOrDefault(mainId, Optional.empty());
    }

    /**
     * The dose of drinking the fluid {@code fluid} that has been distilled {@code distillation} times
     * (for alcohol, {@code AlcoholicFluid.DISTILLATION} of the drunk stack, 0 for other fluids). Of the
     * fluid's sources, the one with the highest {@link DoseSource#distillation()} at or below the count
     * applies. Nothing applies below the lowest count.
     */
    public Optional<DoseLookup> forFluid(Identifier fluid, int distillation) {
        FluidDoses doses = byFluid.get(fluid);
        if (doses == null) {
            return Optional.empty();
        }
        for (int i = doses.distillation.length - 1; i >= 0; i--) {
            if (doses.distillation[i] <= distillation) {
                return doses.lookups.get(i);
            }
        }
        return Optional.empty();
    }

    /**
     * The effect keys of the substance at {@code substance}, one per {@link Substance#effects()} entry
     * in the same order, resolved with {@code Effects.resolve}: an alias gives its target key, an
     * omitted or unknown id gives {@code null}. The array is shared; callers must not change it.
     */
    public EffectKey[] effectKeys(int substance) {
        return effectKeys[substance];
    }
}
