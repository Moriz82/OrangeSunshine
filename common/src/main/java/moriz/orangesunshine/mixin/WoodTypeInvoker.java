package moriz.orangesunshine.mixin;

import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Calls the private {@code WoodType.register}, which adds a wood type to the list that signs and boats read. */
@Mixin(WoodType.class)
public interface WoodTypeInvoker {
    @Invoker("register")
    static WoodType orangesunshine$register(WoodType type) {
        throw new AssertionError("mixin did not apply");
    }
}
