package moriz.orangesunshine.item;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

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

    static <T> DataComponentType<T> register(String name, DataComponentType<T> type) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, OrangeSunshine.id(name), type);
    }

    static void bootstrap() { }
}
