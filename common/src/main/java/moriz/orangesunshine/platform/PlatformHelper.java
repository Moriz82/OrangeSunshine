package moriz.orangesunshine.platform;

import java.nio.file.Path;
import java.util.Set;
import java.util.function.BiFunction;

import moriz.orangesunshine.fluid.physical.PhysicalFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public interface PlatformHelper {
    String loaderName();

    boolean isModLoaded(String modId);

    boolean isDevelopmentEnvironment();

    Path configDir();

    /**
     * Creates a menu type with no required features.
     * Vanilla keeps the {@link MenuType} constructor private. Both loaders make it public.
     */
    <T extends AbstractContainerMenu> MenuType<T> createMenuType(BiFunction<Integer, Inventory, T> factory);

    /**
     * Creates (does not register) a block entity type for the given blocks.
     * Vanilla keeps the {@link BlockEntityType} constructor private. NeoForge makes it public,
     * Fabric API offers a builder.
     */
    <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block... validBlocks);

    /**
     * Adds blocks to the valid blocks of a block entity type that another mod or vanilla owns, through
     * the loader API. Call it during registration. NeoForge applies it when
     * {@code BlockEntityTypeAddBlocksEvent} fires.
     */
    void addValidBlocks(BlockEntityType<?> type, Block... blocks);

    /**
     * Registers a point of interest type and maps each of its block states to it, so that
     * {@code PoiTypes.forState} finds it. Vanilla does the mapping in a private method.
     */
    PoiType registerPoiType(ResourceKey<PoiType> key, Set<BlockState> states, int maxTickets, int validRange);

    /**
     * Creates (does not register) the source fluid of a mod fluid. Fabric returns
     * {@code physical.new Source()}. NeoForge returns a subclass that reports the fluid's own
     * NeoForge fluid type, because NeoForge reads entity behaviour and world rendering from it.
     */
    PhysicalFluid.Source createSourceFluid(PhysicalFluid physical);

    /** Creates (does not register) the flowing fluid of a mod fluid, like {@link #createSourceFluid}. */
    PhysicalFluid.Flowing createFlowingFluid(PhysicalFluid physical);
}
