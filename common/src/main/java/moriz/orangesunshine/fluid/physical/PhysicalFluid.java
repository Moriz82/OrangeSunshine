package moriz.orangesunshine.fluid.physical;

import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.platform.Services;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class PhysicalFluid {
    private final Fluid standing;
    private final Fluid flowing;
    private final Block block;

    @Nullable
    private final SimpleFluid type;

    public PhysicalFluid(Fluid standing, Fluid flowing, LiquidBlock block) {
        this.standing = standing;
        this.flowing = flowing;
        this.block = block;
        this.type = null;
    }

    public PhysicalFluid(Identifier id, SimpleFluid type) {
        @SuppressWarnings("unused") Object o = Fluids.EMPTY;
        this.type = type;
        standing = Registry.register(BuiltInRegistries.FLUID, id, Services.platform().createSourceFluid(this));
        flowing = Registry.register(BuiltInRegistries.FLUID, id.withPath(p -> "flowing_" + p), Services.platform().createFlowingFluid(this));
        block = type.isEmpty() ? Blocks.AIR : Registry.register(BuiltInRegistries.BLOCK, id,
                PlacedFluidBlock.create(this, ResourceKey.create(Registries.BLOCK, id)));
    }

    public Fluid getStandingFluid() {
        return standing;
    }

    public Fluid getFlowingFluid() {
        return flowing;
    }

    public Block getBlock() {
        return block;
    }

    @Nullable
    public SimpleFluid getType() {
        return type;
    }

    public FluidState getDefaultState() {
        return getStandingFluid().defaultFluidState();
    }

    public boolean isIn(TagKey<Fluid> tag) {
        return standing.is(tag);
    }

    public boolean isOf(Fluid fluid) {
        return getStandingFluid().isSame(fluid);
    }

    /*
     * Source and Flowing are inner classes on purpose. The Fluid constructor builds the state
     * definition, and PlacedFluid reads the SimpleFluid's state properties for it. Java stores the
     * enclosing PhysicalFluid before it calls the superclass constructor, so PhysicalFluid.this
     * is set at that time (a field set in the constructor body would still be null). A loader
     * subclasses them with {@code physical.super()}, see PlatformHelper#createSourceFluid.
     */

    /** The source fluid of a mod fluid. Create it through {@code PlatformHelper#createSourceFluid}. */
    public class Source extends PlacedFluid {
        @Override
        public boolean isSource(FluidState state) {
            return true;
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        protected boolean canConvertToSource(ServerLevel world) {
            return true;
        }

        @Override
        protected PhysicalFluid getPysicalFluid() {
            return PhysicalFluid.this;
        }
    }

    /** The flowing fluid of a mod fluid. Create it through {@code PlatformHelper#createFlowingFluid}. */
    public class Flowing extends PlacedFluid {
        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }

        @Override
        protected boolean canConvertToSource(ServerLevel world) {
            return true;
        }

        @Override
        protected PhysicalFluid getPysicalFluid() {
            return PhysicalFluid.this;
        }
    }
}
