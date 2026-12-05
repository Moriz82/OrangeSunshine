package moriz.orangesunshine.advancement;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * The mod's advancement triggers. Both loaders register them at registry time through
 * {@link #bootstrap()}: Fabric at mod init ({@code OrangeSunshine.init}), NeoForge in the
 * {@code TRIGGER_TYPE} register event ({@code EarlyRegistration}).
 */
public final class PSCriteria {
    public static final DrugEffectsChangedCriterion DRUG_EFFECTS_CHANGED = register("drug_effects_changed", new DrugEffectsChangedCriterion());
    public static final CustomEventCriterion CUSTOM = register("custom", new CustomEventCriterion());
    public static final MashingTubEventCriterion MASHED_ITEM = register("mashed_item", new MashingTubEventCriterion());

    public static final CustomEventCriterion.Trigger FEED_VILLAGER = CUSTOM.createTrigger("feed_villager");
    public static final CustomEventCriterion.Trigger HANGOVER = CUSTOM.createTrigger("get_hangover");

    private PSCriteria() {
    }

    private static <T extends CriterionTrigger<?>> T register(String name, T trigger) {
        return Registry.register(BuiltInRegistries.TRIGGER_TYPES, OrangeSunshine.id(name), trigger);
    }

    public static void bootstrap() {
    }
}
