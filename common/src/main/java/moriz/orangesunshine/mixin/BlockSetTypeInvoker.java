package moriz.orangesunshine.mixin;

import net.minecraft.world.level.block.state.properties.BlockSetType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Calls the private {@code BlockSetType.register}, which adds a block set type to the list its codec reads. */
@Mixin(BlockSetType.class)
public interface BlockSetTypeInvoker {
    @Invoker("register")
    static BlockSetType orangesunshine$register(BlockSetType type) {
        throw new AssertionError("mixin did not apply");
    }
}
