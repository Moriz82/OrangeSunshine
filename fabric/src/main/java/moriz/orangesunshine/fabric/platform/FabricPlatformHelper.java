package moriz.orangesunshine.fabric.platform;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.fluid.physical.PhysicalFluid;
import moriz.orangesunshine.platform.PlatformHelper;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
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

    /** Searches every root path of the mod container (the jar, or the resource folders in a dev run). */
    @Override
    public Optional<InputStream> openModResource(String path) {
        Optional<Path> file = FabricLoader.getInstance().getModContainer(OrangeSunshine.MOD_ID)
                .flatMap(container -> container.findPath(path))
                .filter(Files::isRegularFile);
        if (file.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.newInputStream(file.get()));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot open mod resource " + path, e);
        }
    }

    @Override
    public void registerServerReloadListener(Identifier id, PreparableReloadListener listener) {
        ResourceLoader.get(PackType.SERVER_DATA).registerReloader(id, listener);
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createMenuType(BiFunction<Integer, Inventory, T> factory) {
        return new MenuType<>(factory::apply, FeatureFlagSet.of());
    }

    @Override
    public <T extends AbstractContainerMenu, D> MenuType<T> createMenuType(MenuFactory<T, D> factory, StreamCodec<? super RegistryFriendlyByteBuf, D> codec) {
        return new ExtendedScreenHandlerType<>(factory::create, codec);
    }

    /** Fabric API writes the data with the codec of the menu type, so {@code codec} is not needed here. */
    @Override
    public <D> void openMenu(ServerPlayer player, MenuProvider provider, StreamCodec<? super RegistryFriendlyByteBuf, D> codec, D data) {
        player.openMenu(new ExtendedScreenHandlerFactory<D>() {
            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player openingPlayer) {
                return provider.createMenu(syncId, inventory, openingPlayer);
            }

            @Override
            public D getScreenOpeningData(ServerPlayer openingPlayer) {
                return data;
            }
        });
    }

    /** The same steps as Fabric API's client networking when the open-screen payload arrives. */
    @Override
    public <T extends AbstractContainerMenu> T createClientMenu(MenuType<T> type, int syncId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        if (type instanceof ExtendedScreenHandlerType<T, ?> extended) {
            return createExtended(extended, syncId, inventory, buf);
        }
        return type.create(syncId, inventory);
    }

    private static <T extends AbstractContainerMenu, D> T createExtended(ExtendedScreenHandlerType<T, D> type, int syncId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return type.create(syncId, inventory, type.getPacketCodec().decode(buf));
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
