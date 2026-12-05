package moriz.orangesunshine.block.entity;

import moriz.orangesunshine.fluid.FluidVolumes;
import moriz.orangesunshine.fluid.Processable;
import moriz.orangesunshine.fluid.container.Resovoir;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class BarrelBlockEntity extends FluidProcessingBlockEntity {

    public int timeFermented;

    public float tapRotation = 0;
    public int timeLeftTapOpen = 0;

    public BarrelBlockEntity(BlockPos pos, BlockState state) {
        super(PSBlockEntities.BARREL, pos, state, FluidVolumes.BARREL, Processable.ProcessType.MATURE);
    }

    /** Slurry hardens into dirt like in the mash tub (RC-18). The barrel pops the dirt out of its top. */
    @Override
    protected void onProcessCompleted(ServerLevel level, Resovoir tank, ItemStack solids) {
        if (!solids.isEmpty()) {
            tank.clearContent();
            Block.popResourceFromFace(level, getBlockPos(), Direction.UP, solids);
        }
        super.onProcessCompleted(level, tank, solids);
    }

    @Override
    public void tick(ServerLevel level) {
        super.tick(level);
        tickAnimations();
    }

    public void tickAnimations() {
        if (timeLeftTapOpen > 0) {
            timeLeftTapOpen--;
        }

        if (timeLeftTapOpen > 0 && tapRotation < Mth.HALF_PI) {
            tapRotation += Mth.PI * 0.1F;
        }

        if (timeLeftTapOpen == 0 && tapRotation > 0) {
            tapRotation -= Mth.PI * 0.1F;
        }

        if (timeLeftTapOpen > 0 && timeLeftTapOpen % 5 == 0 && getLevel() != null) {
            getLevel().playSound(null, getBlockPos(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.025F, 0.5F);
        }
    }

    @Override
    protected void writeData(ValueOutput output) {
        super.writeData(output);
        output.putInt("timeLeftTapOpen", timeLeftTapOpen);
        output.putFloat("tapRotation", tapRotation);
    }

    @Override
    protected void readData(ValueInput input) {
        super.readData(input);
        timeLeftTapOpen = input.getIntOr("timeLeftTapOpen", 0);
        tapRotation = input.getFloatOr("tapRotation", 0);
    }
}
