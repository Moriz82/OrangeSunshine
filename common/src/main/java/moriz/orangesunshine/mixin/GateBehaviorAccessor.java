package moriz.orangesunshine.mixin;

import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.ShufflingList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The behaviours of a gate such as {@code RunOne}, for the villager work package GameTests. */
@Mixin(GateBehavior.class)
public interface GateBehaviorAccessor {
    @Accessor("behaviors")
    ShufflingList<?> orangesunshine$getBehaviors();
}
