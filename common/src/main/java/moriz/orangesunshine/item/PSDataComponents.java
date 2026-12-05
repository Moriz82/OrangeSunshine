package moriz.orangesunshine.item;

import java.util.Locale;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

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

    /**
     * FS 4.7 and judgment call 19: the hidden contents of a PERC-30. A pill without the component is
     * genuine. {@code unknown} (dealer pills) rolls {@code counterfeitLaceChance} at use, and
     * {@code fentanyl} (pressed with fentanyl powder) is always laced. The tooltip never shows it.
     */
    DataComponentType<PillContents> PILL_CONTENTS = register("pill_contents",
            DataComponentType.<PillContents>builder()
                    .persistent(PillContents.CODEC)
                    .networkSynchronized(PillContents.STREAM_CODEC)
                    .build());

    /** FS 4.7: set on the rest of a stack after a laced use, so its tooltip shows the contents. */
    DataComponentType<Boolean> PILL_CONTENTS_KNOWN = register("pill_contents_known",
            DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    /**
     * FS 6.1: the tabs left on a printed blotter sheet. Printed sheets have {@link BlotterTabs#FULL}
     * as a default component, and {@link BlotterSheetItem#setTabs} writes it together with the model
     * stage in {@code minecraft:custom_model_data}.
     */
    DataComponentType<Integer> BLOTTER_TABS = register("blotter_tabs",
            DataComponentType.<Integer>builder()
                    .persistent(ExtraCodecs.intRange(0, BlotterTabs.FULL))
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** The contents of a PERC-30 ({@link #PILL_CONTENTS}). */
    enum PillContents implements StringRepresentable {
        GENUINE,
        UNKNOWN,
        FENTANYL;

        public static final Codec<PillContents> CODEC = StringRepresentable.fromEnum(PillContents::values);
        public static final StreamCodec<ByteBuf, PillContents> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], PillContents::ordinal);

        private final String name = name().toLowerCase(Locale.ROOT);

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static <T> DataComponentType<T> register(String name, DataComponentType<T> type) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, OrangeSunshine.id(name), type);
    }

    static void bootstrap() { }
}
