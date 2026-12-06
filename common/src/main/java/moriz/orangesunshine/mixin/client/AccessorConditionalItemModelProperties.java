package moriz.orangesunshine.mixin.client;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The vanilla conditional item model property registry. Only the Fabric client helper uses it:
 * NeoForge registers properties through {@code RegisterConditionalItemModelPropertyEvent}.
 */
@Mixin(ConditionalItemModelProperties.class)
public interface AccessorConditionalItemModelProperties {
    @Accessor("ID_MAPPER")
    static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ConditionalItemModelProperty>> orangesunshine$getIdMapper() {
        throw new AssertionError();
    }
}
