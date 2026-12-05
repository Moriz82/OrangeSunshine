package moriz.orangesunshine.substance.effect;

import java.util.Set;

import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.legacy.LegacyEffectMapping;
import moriz.orangesunshine.effect.legacy.LegacyInputs;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.entity.drug.DrugType;

/**
 * The FS 4.8 game-only states (sugar, warmth, sleep deprivation, power, zero and harmonium). They
 * have no substance file and keep their legacy drugs, so both Plan 3 sources write them through
 * Plan 4's {@link LegacyEffectMapping}. Only these drugs are read: the substances own the other
 * drugs. Plan 4 Task 20 replaces this together with the legacy mapping.
 */
public final class GameOnlyEffects {
    public static final Set<DrugType> TYPES = Set.of(DrugType.SUGAR, DrugType.WARMTH, DrugType.SLEEP_DEPRIVATION,
            DrugType.POWER, DrugType.ZERO, DrugType.HARMONIUM);
    /** {@link #TYPES} as an array, so {@link #isActive} does not allocate an iterator. */
    private static final DrugType[] ORDERED = TYPES.toArray(new DrugType[0]);

    private GameOnlyEffects() {
    }

    /** True when a game-only state is active. Does not allocate. */
    public static boolean isActive(DrugProperties properties) {
        for (DrugType type : ORDERED) {
            if (properties.isDrugActive(type)) {
                return true;
            }
        }
        return false;
    }

    /** Maps the game-only states into {@code out}. Allocates ({@link LegacyInputs} does), so never call it per frame. */
    public static void write(DrugProperties properties, LegacyInputs scratch, EffectSink out) {
        scratch.readFrom(properties, TYPES);
        LegacyEffectMapping.map(scratch, out);
    }
}
