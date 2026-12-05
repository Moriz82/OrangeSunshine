package moriz.orangesunshine.block;

import com.mojang.serialization.MapCodec;

import moriz.orangesunshine.item.PSItems;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

/** Rye: a wheat-like crop (1.12.2 assets) that drops rye and rye seeds, and sometimes ergot. */
public class RyeCropBlock extends CropBlock {
    public static final MapCodec<RyeCropBlock> CODEC = simpleCodec(RyeCropBlock::new);

    public RyeCropBlock(Properties settings) {
        super(settings);
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return PSItems.RYE_SEED;
    }
}
