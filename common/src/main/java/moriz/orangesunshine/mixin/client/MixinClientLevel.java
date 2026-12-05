package moriz.orangesunshine.mixin.client;

import moriz.orangesunshine.client.effect.ClientEffects;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ClientLevel.class)
abstract class MixinClientLevel {

    /**
     * Counts the level ticks for shader time. {@code tickTime} adds 1 to the level time once per level tick. It does
     * not run while the game is paused or the tick rate is frozen. Server time packets set the level time directly
     * and never come through here. The argument is returned unchanged. A {@code ModifyArg} is used because an
     * {@code Inject} would create a {@code CallbackInfo} every tick.
     */
    @ModifyArg(
            method = "tickTime",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel$ClientLevelData;setGameTime(J)V"),
            require = 1,
            allow = 1)
    private long orangesunshine$countShaderTick(long gameTime) {
        ClientEffects.onLevelTick();
        return gameTime;
    }
}
