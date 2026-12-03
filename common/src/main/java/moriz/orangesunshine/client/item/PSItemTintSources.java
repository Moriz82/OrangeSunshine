package moriz.orangesunshine.client.item;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.chemistry.MatterStateItem;
import moriz.orangesunshine.client.render.FluidBoxRenderer;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.platform.ClientHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The mod's item tint source types. The item model definitions in {@code assets/orangesunshine/items}
 * use them in {@code "tints"} (see {@code dev-tools/generate_item_model_definitions.py}).
 * They replace the 1.20 item color providers.
 */
public interface PSItemTintSources {
    /** No tint (white). */
    int NONE = -1;

    /** The color of the fluid in a fluid container item. No tint when the container is empty. */
    record Fluid() implements ItemTintSource {
        public static final MapCodec<Fluid> MAP_CODEC = MapCodec.unit(new Fluid());

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
            SimpleFluid fluid = FluidContainer.of(stack).getFluid(stack);
            return fluid.isEmpty() ? NONE : ARGB.opaque(FluidBoxRenderer.FluidAppearance.getItemColor(fluid, stack));
        }

        @Override
        public MapCodec<Fluid> type() {
            return MAP_CODEC;
        }
    }

    /** The color of a chemistry item (compound, mixture). */
    record Chemical() implements ItemTintSource {
        public static final MapCodec<Chemical> MAP_CODEC = MapCodec.unit(new Chemical());

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
            return stack.getItem() instanceof MatterStateItem item ? ARGB.opaque(item.getColor()) : NONE;
        }

        @Override
        public MapCodec<Chemical> type() {
            return MAP_CODEC;
        }
    }

    /** Registers the tint source types through {@link Services#client()}. */
    static void register() {
        ClientHelper client = Services.client();
        client.registerItemTintSource(OrangeSunshine.id("fluid"), Fluid.MAP_CODEC);
        client.registerItemTintSource(OrangeSunshine.id("chemical"), Chemical.MAP_CODEC);
    }
}
