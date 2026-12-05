package moriz.orangesunshine.item;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;

/**
 * The mod's item data components. Item stacks inside a component encode with the registry
 * context, so enchantments and other registry entries survive save and network sync.
 */
public interface PSDataComponents {
    DataComponentType<PaperBagItem.Contents> PAPER_BAG_CONTENTS = register("paper_bag_contents",
            DataComponentType.<PaperBagItem.Contents>builder()
                    .persistent(PaperBagItem.Contents.CODEC)
                    .networkSynchronized(PaperBagItem.Contents.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    /**
     * FS 16.5: the water charges of a bong or rig. A stack without water has no component, so the
     * item definition selects the filled model with {@code minecraft:has_component}.
     */
    DataComponentType<Integer> WATER_CHARGES = register("water_charges",
            DataComponentType.<Integer>builder()
                    .persistent(ExtraCodecs.POSITIVE_INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    static <T> DataComponentType<T> register(String name, DataComponentType<T> type) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, OrangeSunshine.id(name), type);
    }

    static void bootstrap() { }
}
