package moriz.orangesunshine.substance;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
 * lookups are resolved once when the snapshot is built, so {@link #indexOf}, {@link #forItem},
 * {@link #forFluid} and {@link #effectKeys} do not allocate.
 */
public final class SubstanceIndex {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final SubstanceIndex EMPTY = of(List.of());

    private final List<Substance> substances;
    private final Object2IntMap<Identifier> byIdOrAlias = new Object2IntOpenHashMap<>();
    /** Main-hand device to off-hand item. */
    private final Map<Identifier, Map<Identifier, Optional<DoseLookup>>> viaDevice = new HashMap<>();
    private final Map<Identifier, Optional<DoseLookup>> byItem = new HashMap<>();
    private final Map<Identifier, Optional<DoseLookup>> byFluid = new HashMap<>();
    private final EffectKey[][] effectKeys;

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
            for (SubstanceRoute route : substance.routes()) {
                for (DoseSource source : route.sources()) {
                    Optional<DoseLookup> lookup = Optional.of(new DoseLookup(i, route.route(), source.tier()));
                    if (source.fluid().isPresent()) {
                        claim(byFluid, source.fluid().get(), lookup, substance);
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

    /** The dose of drinking the fluid {@code fluid}. */
    public Optional<DoseLookup> forFluid(Identifier fluid) {
        return byFluid.getOrDefault(fluid, Optional.empty());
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
