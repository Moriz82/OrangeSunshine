package moriz.orangesunshine.client.item;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.fluid.container.FluidContainer;
import moriz.orangesunshine.platform.Services;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The mod's conditional item model properties. The item model definitions in
 * {@code assets/orangesunshine/items} use them as {@code "property"} of a
 * {@code minecraft:condition} model.
 */
public interface PSItemModelProperties {
    /**
     * {@code orangesunshine:has_fluid}: the stack holds a fluid ({@link FluidContainer#holdsFluid}).
     * The drink containers pick their filled sprite by it, so other custom data on an empty
     * container does not show the filled sprite (Task 15 minor M-2).
     */
    record HasFluid() implements ConditionalItemModelProperty {
        public static final MapCodec<HasFluid> MAP_CODEC = MapCodec.unit(new HasFluid());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed, ItemDisplayContext context) {
            return FluidContainer.holdsFluid(stack);
        }

        @Override
        public MapCodec<HasFluid> type() {
            return MAP_CODEC;
        }
    }

    /** Registers the property types through {@link Services#client()}. */
    static void register() {
        Services.client().registerConditionalItemModelProperty(OrangeSunshine.id("has_fluid"), HasFluid.MAP_CODEC);
    }
}
