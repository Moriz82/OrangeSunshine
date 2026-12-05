package moriz.orangesunshine.screen;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.entity.BarrelBlockEntity;
import moriz.orangesunshine.block.entity.DistilleryBlockEntity;
import moriz.orangesunshine.block.entity.FlaskBlockEntity;
import moriz.orangesunshine.block.entity.MashTubBlockEntity;
import moriz.orangesunshine.block.entity.PSBlockEntities;
import moriz.orangesunshine.block.entity.ProcessingMachineBlockEntity;
import moriz.orangesunshine.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

/**
 * The mod's menu types. Each client menu needs the block it belongs to, so every type gets the
 * block position (and for fluid machines the clicked side) from the server: open them with
 * {@code Services.platform().openMenu} and the codec of the data record ({@link BlockPosData} or
 * {@link BlockSideData}).
 */
public interface PSScreenHandlers {
    MenuType<DryingTableScreenHandler> DRYING_TABLE = register("drying_table", Services.platform().createMenuType(
            (syncId, inventory, data) -> new DryingTableScreenHandler(syncId, inventory,
                    blockEntity(inventory, data.pos(), PSBlockEntities.DRYING_TABLE)),
            BlockPosData.STREAM_CODEC));

    MenuType<FluidContraptionScreenHandler<BarrelBlockEntity>> BARREL = register("barrel", Services.platform().createMenuType(
            (syncId, inventory, data) -> new FluidContraptionScreenHandler<>(PSScreenHandlers.BARREL, syncId, inventory,
                    blockEntity(inventory, data.pos(), PSBlockEntities.BARREL), data.direction()),
            BlockSideData.STREAM_CODEC));
    MenuType<FluidContraptionScreenHandler<DistilleryBlockEntity>> DISTILLERY = register("distillery", Services.platform().createMenuType(
            (syncId, inventory, data) -> new FluidContraptionScreenHandler<>(PSScreenHandlers.DISTILLERY, syncId, inventory,
                    blockEntity(inventory, data.pos(), PSBlockEntities.DISTILLERY), data.direction()),
            BlockSideData.STREAM_CODEC));
    MenuType<FluidContraptionScreenHandler<FlaskBlockEntity>> FLASK = register("flask", Services.platform().createMenuType(
            (syncId, inventory, data) -> new FluidContraptionScreenHandler<>(PSScreenHandlers.FLASK, syncId, inventory,
                    blockEntity(inventory, data.pos(), PSBlockEntities.FLASK), data.direction()),
            BlockSideData.STREAM_CODEC));
    MenuType<FluidContraptionScreenHandler<MashTubBlockEntity>> MASH_TUB = register("mash_tub", Services.platform().createMenuType(
            (syncId, inventory, data) -> new FluidContraptionScreenHandler<>(PSScreenHandlers.MASH_TUB, syncId, inventory,
                    blockEntity(inventory, data.pos(), PSBlockEntities.MASH_TUB), data.direction()),
            BlockSideData.STREAM_CODEC));

    MenuType<MortarPestleScreenHandler> MORTAR_PESTLE = register("mortar_pestle", Services.platform().createMenuType(
            (syncId, inventory, data) -> new MortarPestleScreenHandler(syncId, inventory,
                    blockEntity(inventory, data.pos(), PSBlockEntities.MORTAR_PESTLE_BLOCK_ENTITY), new SimpleContainerData(2)),
            BlockPosData.STREAM_CODEC));

    MenuType<MixingTableScreenHandler> MIXING_TABLE = register("mixing_table", Services.platform().createMenuType(
            (syncId, inventory, data) -> new MixingTableScreenHandler(syncId, inventory,
                    blockEntity(inventory, data.pos(), PSBlockEntities.MIXING_TABLE_BLOCK_ENTITY), new SimpleContainerData(2)),
            BlockPosData.STREAM_CODEC));

    MenuType<ProcessingMachineMenu> FRIDGE = register("fridge", processingMachineType(() -> PSBlockEntities.FRIDGE));
    MenuType<ProcessingMachineMenu> COMPOUND_EXTRACTOR = register("compound_extractor",
            processingMachineType(() -> PSBlockEntities.COMPOUND_EXTRACTOR));
    MenuType<ProcessingMachineMenu> COMPOUND_COMPRESSOR = register("compound_compressor",
            processingMachineType(() -> PSBlockEntities.COMPOUND_COMPRESSOR));
    MenuType<ProcessingMachineMenu> BUNSEN_BURNER = register("bunsen_burner", processingMachineType(() -> PSBlockEntities.BUNSEN_BURNER));
    MenuType<ProcessingMachineMenu> TRAY = register("tray", processingMachineType(() -> PSBlockEntities.TRAY));

    /** The menu type of a {@link ProcessingMachineBlockEntity} type. */
    static MenuType<ProcessingMachineMenu> processingMachine(BlockEntityType<?> type) {
        if (type == PSBlockEntities.FRIDGE) {
            return FRIDGE;
        }
        if (type == PSBlockEntities.COMPOUND_EXTRACTOR) {
            return COMPOUND_EXTRACTOR;
        }
        if (type == PSBlockEntities.COMPOUND_COMPRESSOR) {
            return COMPOUND_COMPRESSOR;
        }
        if (type == PSBlockEntities.BUNSEN_BURNER) {
            return BUNSEN_BURNER;
        }
        if (type == PSBlockEntities.TRAY) {
            return TRAY;
        }
        throw new IllegalArgumentException("no processing machine menu for " + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type));
    }

    private static MenuType<ProcessingMachineMenu> processingMachineType(
            Supplier<? extends BlockEntityType<? extends ProcessingMachineBlockEntity>> type) {
        return Services.platform().createMenuType(
                (syncId, inventory, data) -> new ProcessingMachineMenu(syncId, inventory,
                        blockEntity(inventory, data.pos(), type.get()), new SimpleContainerData(2)),
                BlockPosData.STREAM_CODEC);
    }

    static <T extends AbstractContainerMenu> MenuType<T> register(String name, MenuType<T> type) {
        return Registry.register(BuiltInRegistries.MENU, OrangeSunshine.id(name), type);
    }

    static void bootstrap() { }

    /**
     * The block entity of {@code type} at {@code pos} in the level of the player whose client
     * builds the menu. The server opens a menu only for a block entity it found there.
     */
    private static <B extends BlockEntity> B blockEntity(Inventory inventory, BlockPos pos, BlockEntityType<B> type) {
        return inventory.player.level().getBlockEntity(pos, type).orElseThrow(() -> new IllegalStateException(
                "No " + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type) + " at " + pos.toShortString() + " for its menu"));
    }

    record BlockPosData(BlockPos pos) {
        public static final StreamCodec<RegistryFriendlyByteBuf, BlockPosData> STREAM_CODEC = StreamCodec.of(BlockPosData::write, BlockPosData::read);

        private static BlockPosData read(RegistryFriendlyByteBuf buffer) {
            return new BlockPosData(buffer.readBlockPos());
        }

        private static void write(RegistryFriendlyByteBuf buffer, BlockPosData data) {
            buffer.writeBlockPos(data.pos);
        }
    }

    record BlockSideData(BlockPos pos, Direction direction) {
        public static final StreamCodec<RegistryFriendlyByteBuf, BlockSideData> STREAM_CODEC = StreamCodec.of(BlockSideData::write, BlockSideData::read);

        private static BlockSideData read(RegistryFriendlyByteBuf buffer) {
            return new BlockSideData(buffer.readBlockPos(), buffer.readEnum(Direction.class));
        }

        private static void write(RegistryFriendlyByteBuf buffer, BlockSideData data) {
            buffer.writeBlockPos(data.pos);
            buffer.writeEnum(data.direction);
        }
    }
}
