package moriz.orangesunshine.neoforge.platform;

import java.util.LinkedHashMap;
import java.util.Map;

import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.physical.PhysicalFluid;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The NeoForge fluid type of each mod fluid. NeoForge reads entity behaviour in a fluid and the
 * fluid's world textures and tint from its {@link FluidType}, and it throws for a fluid that does
 * not override {@code getFluidType()}. Every {@link SimpleFluid} gets its own type, so each fluid
 * can have its own tint ({@code OrangeSunshineNeoForgeClient} registers the client extensions).
 *
 * <p>The type copies the physical properties of NeoForge's water type, so entities treat a mod
 * fluid as water: it is water-like (entities count as in water, swim and drown), extinguishes
 * fire, carries boats, hydrates farmland and has no fall damage. It leaves out dripstone dripping:
 * vanilla dripstone drips only real water, which is also what Fabric does. The fluid itself still
 * decides source conversion ({@code FlowingFluid} asks the fluid, not the type).
 */
public final class NeoForgeFluidTypes {
    /** Types by fluid id, in creation order. Created while the fluids register. */
    private static final Map<Identifier, FluidType> TYPES = new LinkedHashMap<>();

    private NeoForgeFluidTypes() {
    }

    /**
     * Registers every type in {@code neoforge:fluid_type} under the id of its fluid. NeoForge fires
     * the registry events of modded registries after the vanilla ones, so all fluids exist by then.
     */
    public static synchronized void register(RegisterEvent event) {
        if (TYPES.isEmpty()) {
            throw new IllegalStateException("No mod fluid exists when neoforge:fluid_type registers");
        }
        TYPES.forEach((id, type) -> event.register(NeoForgeRegistries.Keys.FLUID_TYPES, id, () -> type));
    }

    private static synchronized FluidType typeOf(PhysicalFluid physical) {
        return TYPES.computeIfAbsent(physical.getType().getId(), NeoForgeFluidTypes::createWaterLike);
    }

    private static FluidType createWaterLike(Identifier id) {
        return new FluidType(FluidType.Properties.create()
                .descriptionId(Util.makeDescriptionId("fluid", id))
                .fallDistanceModifier(0F)
                .canExtinguish(true)
                .canConvertToSource(true)
                .supportsBoating(true)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH)
                .canHydrate(true)
                .isWaterLike(true));
    }

    /** A mod source fluid that reports its fluid type. */
    static final class Source extends PhysicalFluid.Source {
        private final FluidType fluidType;

        Source(PhysicalFluid physical) {
            physical.super();
            fluidType = typeOf(physical);
        }

        @Override
        public FluidType getFluidType() {
            return fluidType;
        }
    }

    /** A mod flowing fluid that reports its fluid type. */
    static final class Flowing extends PhysicalFluid.Flowing {
        private final FluidType fluidType;

        Flowing(PhysicalFluid physical) {
            physical.super();
            fluidType = typeOf(physical);
        }

        @Override
        public FluidType getFluidType() {
            return fluidType;
        }
    }
}
