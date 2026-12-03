package moriz.orangesunshine.fabric.platform;

import java.nio.file.Path;
import java.util.Set;
import java.util.function.BiFunction;

import moriz.orangesunshine.fluid.physical.PhysicalFluid;
import moriz.orangesunshine.platform.PlatformHelper;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class FabricPlatformHelper implements PlatformHelper {
    @Override
    public String loaderName() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createMenuType(BiFunction<Integer, Inventory, T> factory) {
        return new MenuType<>(factory::apply, FeatureFlagSet.of());
    }

    // Fabric API widens the BlockEntityType constructor only for itself (not transitively), so its
    // deprecated builder is the only public way to construct one without an access widener of our own.
    @SuppressWarnings("deprecation")
    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block... validBlocks) {
        return FabricBlockEntityTypeBuilder.<T>create(factory::apply, validBlocks).build();
    }

    @Override
    public void addValidBlocks(BlockEntityType<?> type, Block... blocks) {
        for (Block block : blocks) {
            type.addSupportedBlock(block);
        }
    }

    @Override
    public PoiType registerPoiType(ResourceKey<PoiType> key, Set<BlockState> states, int maxTickets, int validRange) {
        return PointOfInterestHelper.register(key.identifier(), maxTickets, validRange, states);
    }

    @Override
    public PhysicalFluid.Source createSourceFluid(PhysicalFluid physical) {
        return physical.new Source();
    }

    @Override
    public PhysicalFluid.Flowing createFlowingFluid(PhysicalFluid physical) {
        return physical.new Flowing();
    }
}
