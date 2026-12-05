package moriz.orangesunshine.neoforge;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.PSClient;
import moriz.orangesunshine.client.render.DebugOverlay;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.neoforge.platform.NeoForgeClientHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * NeoForge client wiring. The registrations live in common ({@link PSClient#bootstrap()}) and reach
 * NeoForge through {@link NeoForgeClientHelper}, which replays them in the registration events.
 */
@Mod(value = OrangeSunshine.MOD_ID, dist = Dist.CLIENT)
public final class OrangeSunshineNeoForgeClient {
    private static KeyMapping debugMenuKey;
    private boolean smokeReported;

    public OrangeSunshineNeoForgeClient(IEventBus modEventBus) {
        NeoForgeClientHelper.register(modEventBus, PSClient::bootstrap);
        modEventBus.addListener(EventPriority.LOWEST, EntityRenderersEvent.AddLayers.class, this::onAddLayers);
        modEventBus.addListener(this::onRegisterKeyMappings);
        modEventBus.addListener(this::onRegisterClientExtensions);

        NeoForge.EVENT_BUS.addListener(this::onClientTick);
    }

    /**
     * The first {@link EntityRenderersEvent.AddLayers} fires when the first resource reload builds
     * the entity renderers: after every client registration event and {@code FMLClientSetupEvent}.
     * This listener runs after the one that adds the villager layers. The client smoke needs
     * CLIENT_SMOKE_OK, so it is logged once, and only when every queued registration and every
     * villager layer reached the game.
     */
    private void onAddLayers(EntityRenderersEvent.AddLayers event) {
        if (smokeReported) {
            return;
        }
        smokeReported = true;
        if (NeoForgeClientHelper.allApplied()) {
            OrangeSunshine.LOGGER.info("[OrangeSunshine] CLIENT_SMOKE_OK -- NeoForge client registrations applied: {}",
                    NeoForgeClientHelper.status());
        } else {
            OrangeSunshine.LOGGER.error("[OrangeSunshine] CLIENT_SMOKE_FAIL -- NeoForge client registrations not applied: {}",
                    NeoForgeClientHelper.status());
        }
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        debugMenuKey = new KeyMapping(
                "key.orangesunshine.debug",
                GLFW.GLFW_KEY_F7,
                KeyMapping.Category.register(OrangeSunshine.id("orangesunshine"))
        );
        event.register(debugMenuKey);
    }

    /**
     * Draws each mod fluid in the world like Fabric's {@code SimpleFluidRenderHandler} in
     * {@code OrangeSunshineClient}: water's textures, tinted with the fluid's colour from
     * {@link SimpleFluid#getColor}.
     */
    private void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        SimpleFluid.all().forEach(fluid -> event.registerFluidType(
                new ModFluidExtensions(fluid.getColor(fluid.getDefaultStack())),
                fluid.getPhysical().getStandingFluid().getFluidType()));
    }

    /**
     * Water's textures and underwater overlay with a fixed tint. NeoForge's fluid renderer uses the
     * alpha of the tint, vanilla's (on Fabric) draws the fluid opaque, so the tint is made opaque.
     */
    private record ModFluidExtensions(int tint) implements IClientFluidTypeExtensions {
        private static final Identifier WATER_STILL = Identifier.withDefaultNamespace("block/water_still");
        private static final Identifier WATER_FLOW = Identifier.withDefaultNamespace("block/water_flow");
        private static final Identifier WATER_OVERLAY = Identifier.withDefaultNamespace("block/water_overlay");
        private static final Identifier UNDERWATER = Identifier.withDefaultNamespace("textures/misc/underwater.png");

        ModFluidExtensions {
            tint = ARGB.opaque(tint);
        }

        @Override
        public Identifier getStillTexture() {
            return WATER_STILL;
        }

        @Override
        public Identifier getFlowingTexture() {
            return WATER_FLOW;
        }

        @Override
        public Identifier getOverlayTexture() {
            return WATER_OVERLAY;
        }

        @Override
        public Identifier getRenderOverlayTexture(Minecraft mc) {
            return UNDERWATER;
        }

        @Override
        public int getTintColor() {
            return tint;
        }
    }

    private void onClientTick(ClientTickEvent.Post event) {
        if (debugMenuKey != null) {
            while (debugMenuKey.consumeClick()) {
                DebugOverlay.isEnabled = !DebugOverlay.isEnabled;
            }
        }
    }
}
