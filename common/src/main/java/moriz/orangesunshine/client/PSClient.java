package moriz.orangesunshine.client;

import java.util.Optional;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.effect.ClientEffectSources;
import moriz.orangesunshine.client.effect.SubstanceClientSource;
import moriz.orangesunshine.client.item.PSItemModelProperties;
import moriz.orangesunshine.client.item.PSItemTintSources;
import moriz.orangesunshine.client.item.PSModelPredicates;
import moriz.orangesunshine.client.particle.PSParticleFactories;
import moriz.orangesunshine.client.render.EntityRendererCheck;
import moriz.orangesunshine.client.render.PlacedDrinksModelProvider;
import moriz.orangesunshine.client.render.PSRenderers;
import moriz.orangesunshine.client.render.shader.PSShaders;
import moriz.orangesunshine.client.render.shader.ShaderLoader;
import moriz.orangesunshine.client.screen.PSScreens;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.platform.Services;
import moriz.orangesunshine.substance.PotencyTooltip;
import moriz.orangesunshine.substance.SubstanceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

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
        PSItemModelProperties.register();
        PSModelPredicates.bootstrap();
        PSScreens.register();
        PSShaders.bootstrap();
        ShaderLoader.register();
        OrangeSunshine.LOGGER.info("[OrangeSunshine] SHADERS_OK");
        EntityRendererCheck.register();
        PlacedDrinksModelProvider.register();
        // FS 4.2: potency tier and device hint on every dose item.
        Services.client().addTooltipListener((stack, lines) -> {
            Player player = Minecraft.getInstance().player;
            ItemStack offHand = player == null ? ItemStack.EMPTY : player.getOffhandItem();
            lines.addAll(PotencyTooltip.lines(stack, offHand, SubstanceManager.client()));
        });
    }
}
