package moriz.orangesunshine.platform;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

import moriz.orangesunshine.fluid.physical.PhysicalFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.MenuProvider;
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
     * Opens a file of the mod's own jar (or of its resource folders in a dev run) by its path
     * from the jar root, for example {@code assets/orangesunshine/lang/en_us.json}. Returns an
     * empty optional if the mod has no such file. A dedicated server has no resource manager for
     * assets, so GameTests read the client assets through this. The caller closes the stream.
     */
    Optional<InputStream> openModResource(String path);

    /**
     * Adds a server data reload listener under {@code id}. It runs on every data pack load and
     * reload, after the vanilla listeners. Call it during mod initialization. Fabric registers it
     * with {@code ResourceLoader}, NeoForge adds it in each {@code AddServerReloadListenersEvent}.
     */
    void registerServerReloadListener(Identifier id, PreparableReloadListener listener);

    /**
     * Creates a menu type with no required features.
     * Vanilla keeps the {@link MenuType} constructor private. Both loaders make it public.
     */
    <T extends AbstractContainerMenu> MenuType<T> createMenuType(BiFunction<Integer, Inventory, T> factory);

    /**
     * Creates a menu type whose client menu needs data from the server, for example the
     * position of the block. Open it with {@link #openMenu}, which writes the data with the same
     * {@code codec}. The client reads the data and calls {@code factory}. Fabric uses an
     * {@code ExtendedScreenHandlerType}, NeoForge {@code IMenuTypeExtension.create}.
     */
    <T extends AbstractContainerMenu, D> MenuType<T> createMenuType(MenuFactory<T, D> factory, StreamCodec<? super RegistryFriendlyByteBuf, D> codec);

    /**
     * Opens a menu of a type from {@link #createMenuType(MenuFactory, StreamCodec)} and sends
     * {@code data} to the client with the open-screen packet. {@code codec} must be the codec of
     * the menu type.
     */
    <D> void openMenu(ServerPlayer player, MenuProvider provider, StreamCodec<? super RegistryFriendlyByteBuf, D> codec, D data);

    /**
     * Builds a menu the way the client does when the open-screen packet arrives: it reads the
     * data that {@link #openMenu} wrote from {@code buf} and calls the client factory of the type.
     * A menu type without data ignores {@code buf}. GameTests use it to check the client path.
     */
    <T extends AbstractContainerMenu> T createClientMenu(MenuType<T> type, int syncId, Inventory inventory, RegistryFriendlyByteBuf buf);

    /** Builds the client menu of a menu type from {@link #createMenuType(MenuFactory, StreamCodec)}. */
    @FunctionalInterface
    interface MenuFactory<T extends AbstractContainerMenu, D> {
        T create(int syncId, Inventory inventory, D data);
    }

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
