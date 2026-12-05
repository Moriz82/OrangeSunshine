package moriz.orangesunshine.client;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.effect.ClientEffectSources;
import moriz.orangesunshine.client.effect.SubstanceClientSource;
import moriz.orangesunshine.client.item.PSItemTintSources;
import moriz.orangesunshine.client.item.PSModelPredicates;
import moriz.orangesunshine.client.particle.PSParticleFactories;
import moriz.orangesunshine.client.render.EntityRendererCheck;
import moriz.orangesunshine.client.render.PSRenderers;
import moriz.orangesunshine.client.render.shader.PSShaders;
import moriz.orangesunshine.client.render.shader.ShaderLoader;
import moriz.orangesunshine.client.screen.PSScreens;
import moriz.orangesunshine.entity.drug.DrugProperties;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/**
 * The loader-neutral client setup. Each loader's client entrypoint calls {@link #bootstrap()}
 * once, after the game registries are filled. The registration lists reach the loader through
 * {@link moriz.orangesunshine.platform.Services#client()}.
 */
public final class PSClient {
    private PSClient() {
    }

    public static void bootstrap() {
        OrangeSunshine.globalDrugProperties = () -> DrugProperties.of((Entity) Minecraft.getInstance().player);
        OrangeSunshine.crossHairTarget = () -> Optional.ofNullable(Minecraft.getInstance().hitResult);
        // Plan 3's source replaces Plan 4's legacy default. MixinMinecraft ticks it.
        ClientEffectSources.set(SubstanceClientSource.INSTANCE);

        PSRenderers.register();
        OrangeSunshine.LOGGER.info("[OrangeSunshine] RENDERERS_OK");
        PSParticleFactories.register();
        OrangeSunshine.LOGGER.info("[OrangeSunshine] PARTICLES_OK");
        PSItemTintSources.register();
        PSModelPredicates.bootstrap();
        PSScreens.register();
        PSShaders.bootstrap();
        ShaderLoader.register();
        OrangeSunshine.LOGGER.info("[OrangeSunshine] SHADERS_OK");
        EntityRendererCheck.register();
    }
}
