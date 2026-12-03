package moriz.orangesunshine.mixin.client;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The vanilla item tint source registry. Only the Fabric client helper uses it: NeoForge
 * registers tint sources through {@code RegisterColorHandlersEvent.ItemTintSources}.
 */
@Mixin(ItemTintSources.class)
public interface AccessorItemTintSources {
    @Accessor("ID_MAPPER")
    static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ItemTintSource>> orangesunshine$getIdMapper() {
        throw new AssertionError();
    }
}
