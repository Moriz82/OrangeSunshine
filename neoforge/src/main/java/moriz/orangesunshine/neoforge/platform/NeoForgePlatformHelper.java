package moriz.orangesunshine.neoforge.platform;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.fluid.physical.PhysicalFluid;
import moriz.orangesunshine.platform.PlatformHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.jarcontents.JarContents;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;

public final class NeoForgePlatformHelper implements PlatformHelper {
    /** Blocks that {@link #addValidBlocks} queued for {@link BlockEntityTypeAddBlocksEvent}. */
    private static final List<ValidBlocks> PENDING_VALID_BLOCKS = new ArrayList<>();
    private static boolean validBlocksApplied;

    private record ValidBlocks(BlockEntityType<?> type, Block[] blocks) {
    }

    /** Listens for the mod bus events that this helper needs. Call it from the mod constructor. */
    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(NeoForgePlatformHelper::onAddBlocks);
    }

    private static synchronized void onAddBlocks(BlockEntityTypeAddBlocksEvent event) {
        for (ValidBlocks pending : PENDING_VALID_BLOCKS) {
            event.modify(pending.type(), pending.blocks());
        }
        PENDING_VALID_BLOCKS.clear();
        validBlocksApplied = true;
    }

    @Override
    public String loaderName() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return !FMLEnvironment.isProduction();
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    /** Reads the contents of the mod file (the jar, or the resource folders in a dev run). */
    @Override
    public Optional<InputStream> openModResource(String path) {
        JarContents contents = ModList.get().getModFileById(OrangeSunshine.MOD_ID).getFile().getContents();
        if (!contents.containsFile(path)) {
            return Optional.empty();
        }
        try {
            return Optional.of(contents.openFile(path));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot open mod resource " + path, e);
        }
    }

    /** NeoForge rebuilds the listener list on every reload, so the listener is added in each event. */
    @Override
    public void registerServerReloadListener(Identifier id, PreparableReloadListener listener) {
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> event.addListener(id, listener));
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createMenuType(BiFunction<Integer, Inventory, T> factory) {
        return new MenuType<>(factory::apply, FeatureFlagSet.of());
    }

    @Override
    public <T extends AbstractContainerMenu, D> MenuType<T> createMenuType(MenuFactory<T, D> factory, StreamCodec<? super RegistryFriendlyByteBuf, D> codec) {
        return IMenuTypeExtension.create((syncId, inventory, buf) -> factory.create(syncId, inventory, codec.decode(buf)));
    }

    @Override
    public <D> void openMenu(ServerPlayer player, MenuProvider provider, StreamCodec<? super RegistryFriendlyByteBuf, D> codec, D data) {
        player.openMenu(provider, buf -> codec.encode(buf, data));
    }

    /** The same call as NeoForge's client handler of the advanced open-screen payload. */
    @Override
    public <T extends AbstractContainerMenu> T createClientMenu(MenuType<T> type, int syncId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return type.create(syncId, inventory, buf);
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block... validBlocks) {
        return new BlockEntityType<>(factory::apply, Set.of(validBlocks));
    }

    @Override
    public void addValidBlocks(BlockEntityType<?> type, Block... blocks) {
        synchronized (NeoForgePlatformHelper.class) {
            if (validBlocksApplied) {
                throw new IllegalStateException("BlockEntityTypeAddBlocksEvent already fired; add valid blocks during registration");
            }
            PENDING_VALID_BLOCKS.add(new ValidBlocks(type, blocks.clone()));
        }
    }

    /** NeoForge maps the block states of every registered POI type itself (NeoForgeRegistryCallbacks). */
    @Override
    public PoiType registerPoiType(ResourceKey<PoiType> key, Set<BlockState> states, int maxTickets, int validRange) {
        return Registry.register(BuiltInRegistries.POINT_OF_INTEREST_TYPE, key, new PoiType(states, maxTickets, validRange));
    }

    /** The fluid reports its own fluid type, see {@link NeoForgeFluidTypes}. */
    @Override
    public PhysicalFluid.Source createSourceFluid(PhysicalFluid physical) {
        return new NeoForgeFluidTypes.Source(physical);
    }

    @Override
    public PhysicalFluid.Flowing createFlowingFluid(PhysicalFluid physical) {
        return new NeoForgeFluidTypes.Flowing(physical);
    }
}
