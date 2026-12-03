package moriz.orangesunshine.neoforge.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import com.mojang.serialization.MapCodec;

import moriz.orangesunshine.client.screen.PSScreens;
import moriz.orangesunshine.platform.ClientHelper;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * NeoForge client registrations. NeoForge accepts most client registrations only inside its
 * registration events, so this helper queues each call and replays it in the matching event.
 * Only the client entrypoint ({@code OrangeSunshineNeoForgeClient}) loads this class.
 */
public final class NeoForgeClientHelper implements ClientHelper {
    private static final List<Consumer<RegisterColorHandlersEvent.ItemTintSources>> TINT_SOURCES = new ArrayList<>();
    private static final List<Consumer<RegisterParticleProvidersEvent>> PARTICLE_PROVIDERS = new ArrayList<>();
    private static final List<Consumer<RegisterMenuScreensEvent>> MENU_SCREENS = new ArrayList<>();
    private static final List<Consumer<AddClientReloadListenersEvent>> RELOAD_LISTENERS = new ArrayList<>();
    private static final List<Consumer<EntityRenderersEvent.RegisterRenderers>> RENDERERS = new ArrayList<>();
    private static Runnable pendingBootstrap;

    /**
     * Listens for the client registration events. Call it from the client mod constructor.
     *
     * @param bootstrap queues the registrations through {@link moriz.orangesunshine.platform.Services#client()}.
     *        It runs once, at the start of the first registration event: the game registries are
     *        filled only after mod construction.
     */
    public static void register(IEventBus modEventBus, Runnable bootstrap) {
        pendingBootstrap = bootstrap;
        listen(modEventBus, RegisterColorHandlersEvent.ItemTintSources.class, TINT_SOURCES);
        listen(modEventBus, RegisterParticleProvidersEvent.class, PARTICLE_PROVIDERS);
        listen(modEventBus, RegisterMenuScreensEvent.class, MENU_SCREENS);
        listen(modEventBus, AddClientReloadListenersEvent.class, RELOAD_LISTENERS);
        listen(modEventBus, EntityRenderersEvent.RegisterRenderers.class, RENDERERS);
    }

    private static <E extends Event> void listen(IEventBus modEventBus, Class<E> type, List<Consumer<E>> queue) {
        modEventBus.addListener(type, event -> replay(queue, event));
    }

    private static synchronized <E> void replay(List<Consumer<E>> queue, E event) {
        if (pendingBootstrap != null) {
            Runnable bootstrap = pendingBootstrap;
            pendingBootstrap = null;
            bootstrap.run();
        }
        queue.forEach(registration -> registration.accept(event));
        queue.clear();
    }

    @Override
    public <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
        RENDERERS.add(event -> event.registerBlockEntityRenderer(type, provider));
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
        RENDERERS.add(event -> event.registerEntityRenderer(type, provider));
    }

    @Override
    public <T extends ParticleOptions> void registerParticleProvider(ParticleType<T> type, Function<SpriteSet, ParticleProvider<T>> factory) {
        PARTICLE_PROVIDERS.add(event -> event.registerSpriteSet(type, factory::apply));
    }

    @Override
    public void registerReloadListener(Identifier id, PreparableReloadListener listener) {
        RELOAD_LISTENERS.add(event -> event.addListener(id, listener));
    }

    /**
     * Sets the layer at once. NeoForge allows it while the client is loading, which includes every
     * registration event. The block model JSON {@code render_type} that NeoForge prefers does not
     * exist on Fabric.
     */
    @Override
    @SuppressWarnings("deprecation")
    public void registerBlockRenderLayer(Block block, ChunkSectionLayer layer) {
        ItemBlockRenderTypes.setRenderLayer(block, layer);
    }

    @Override
    public void registerItemTintSource(Identifier id, MapCodec<? extends ItemTintSource> codec) {
        TINT_SOURCES.add(event -> event.register(id, codec));
    }

    @Override
    public <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, PSScreens.Factory<M, S> factory) {
        MENU_SCREENS.add(event -> event.<M, S>register(type, factory::create));
    }
}
