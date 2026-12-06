package moriz.orangesunshine.block;

import java.util.function.BiFunction;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import moriz.orangesunshine.block.entity.BunsenBurnerBlockEntity;
import moriz.orangesunshine.block.entity.CompoundCompressorBlockEntity;
import moriz.orangesunshine.block.entity.CompoundExtractorBlockEntity;
import moriz.orangesunshine.block.entity.FridgeBlockEntity;
import moriz.orangesunshine.block.entity.PSBlockEntities;
import moriz.orangesunshine.block.entity.ProcessingMachineBlockEntity;
import moriz.orangesunshine.block.entity.TrayBlockEntity;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.screen.PSScreenHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The block of a {@link ProcessingMachineBlockEntity}: the fridge, the compound extractor, the
 * compound compressor, and (as {@link BurnerBlock} and {@link TrayBlock}) the bunsen burner and
 * the tray. A use opens the machine's menu, and breaking it drops its contents.
 */
public class ProcessingMachineBlock extends BaseEntityBlock {
    public static final MapCodec<ProcessingMachineBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Machine.CODEC.fieldOf("machine").forGetter(block -> block.machine),
            propertiesCodec()
    ).apply(instance, ProcessingMachineBlock::new));

    private final Machine machine;

    public ProcessingMachineBlock(Machine machine, Properties properties) {
        super(properties);
        this.machine = machine;
    }

    /** Comparators read how full the machine is, as on a furnace (final review B m-5). */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }

    @Override
    public MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return machine.factory.apply(pos, state);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof ProcessingMachineBlockEntity machineEntity) {
            Services.platform().openMenu(serverPlayer, machineEntity, PSScreenHandlers.BlockPosData.STREAM_CODEC,
                    new PSScreenHandlers.BlockPosData(pos));
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, machine.type.get(), ProcessingMachineBlockEntity::serverTick);
    }

    /** The five machines, each with its block entity. */
    public enum Machine implements StringRepresentable {
        FRIDGE("fridge", FridgeBlockEntity::new, () -> PSBlockEntities.FRIDGE),
        COMPOUND_EXTRACTOR("compound_extractor", CompoundExtractorBlockEntity::new, () -> PSBlockEntities.COMPOUND_EXTRACTOR),
        COMPOUND_COMPRESSOR("compound_compressor", CompoundCompressorBlockEntity::new, () -> PSBlockEntities.COMPOUND_COMPRESSOR),
        BUNSEN_BURNER("bunsen_burner", BunsenBurnerBlockEntity::new, () -> PSBlockEntities.BUNSEN_BURNER),
        TRAY("tray", TrayBlockEntity::new, () -> PSBlockEntities.TRAY);

        public static final Codec<Machine> CODEC = StringRepresentable.fromEnum(Machine::values);

        private final String name;
        private final BiFunction<BlockPos, BlockState, ProcessingMachineBlockEntity> factory;
        private final Supplier<BlockEntityType<? extends ProcessingMachineBlockEntity>> type;

        Machine(String name, BiFunction<BlockPos, BlockState, ProcessingMachineBlockEntity> factory,
                Supplier<BlockEntityType<? extends ProcessingMachineBlockEntity>> type) {
            this.name = name;
            this.factory = factory;
            this.type = type;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
