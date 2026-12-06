package moriz.orangesunshine.mixin;

import moriz.orangesunshine.entity.ModPoiRepair;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After vanilla checks the POI records of a loaded section against its blocks, the mod repairs the
 * records of its own job site blocks ({@link ModPoiRepair}). Vanilla rebuilds only invalid sections.
 */
@Mixin(PoiManager.class)
abstract class MixinPoiManager {
    @Inject(method = "checkConsistencyWithBlocks(Lnet/minecraft/core/SectionPos;Lnet/minecraft/world/level/chunk/LevelChunkSection;)V",
            at = @At("TAIL"), require = 1)
    private void orangesunshine$repairModPoi(SectionPos sectionPos, LevelChunkSection section, CallbackInfo info) {
        ModPoiRepair.repair((PoiManager) (Object) this, sectionPos, section);
    }
}
