package moriz.orangesunshine.neoforge.platform;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;

import moriz.orangesunshine.client.screen.PSScreens;
import moriz.orangesunshine.platform.ClientHelper;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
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
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * NeoForge client registrations. NeoForge accepts most client registrations only inside its
 * registration events, so this helper queues each call and replays it in the matching event.
 * {@link #allApplied()} reports whether every queued registration and every villager layer reached
 * the game.
 * Only the client entrypoint ({@code OrangeSunshineNeoForgeClient}) loads this class.
 */
public final class NeoForgeClientHelper implements ClientHelper {
    private static final ReplayQueue<RegisterColorHandlersEvent.ItemTintSources> TINT_SOURCES =
            new ReplayQueue<>("RegisterColorHandlersEvent.ItemTintSources");
    private static final ReplayQueue<RegisterConditionalItemModelPropertyEvent> CONDITIONAL_PROPERTIES =
            new ReplayQueue<>("RegisterConditionalItemModelPropertyEvent");
    private static final ReplayQueue<RegisterParticleProvidersEvent> PARTICLE_PROVIDERS =
            new ReplayQueue<>("RegisterParticleProvidersEvent");
    private static final ReplayQueue<RegisterMenuScreensEvent> MENU_SCREENS =
            new ReplayQueue<>("RegisterMenuScreensEvent");
    private static final ReplayQueue<AddClientReloadListenersEvent> RELOAD_LISTENERS =
            new ReplayQueue<>("AddClientReloadListenersEvent");
    private static final ReplayQueue<RegisterRenderPipelinesEvent> RENDER_PIPELINES =
            new ReplayQueue<>("RegisterRenderPipelinesEvent");
    private static final ReplayQueue<EntityRenderersEvent.RegisterRenderers> RENDERERS =
            new ReplayQueue<>("EntityRenderersEvent.RegisterRenderers");
    private static final ReplayQueue<EntityRenderersEvent.RegisterLayerDefinitions> LAYER_DEFINITIONS =
            new ReplayQueue<>("EntityRenderersEvent.RegisterLayerDefinitions");
    private static final List<ReplayQueue<?>> QUEUES =
            List.of(TINT_SOURCES, CONDITIONAL_PROPERTIES, PARTICLE_PROVIDERS, MENU_SCREENS, RELOAD_LISTENERS, RENDER_PIPELINES, RENDERERS,
                    LAYER_DEFINITIONS);
    /**
     * The villager layers. {@link EntityRenderersEvent.AddLayers} fires at every resource reload,
     * with new renderers, so these are applied each time instead of once like the queues.
     */
    private static final RendererLayers<VillagerRenderer> VILLAGER_LAYERS =
            new RendererLayers<>("EntityRenderersEvent.AddLayers (villager)", VillagerRenderer.class);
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
        listen(modEventBus, RegisterConditionalItemModelPropertyEvent.class, CONDITIONAL_PROPERTIES);
        listen(modEventBus, RegisterParticleProvidersEvent.class, PARTICLE_PROVIDERS);
        listen(modEventBus, RegisterMenuScreensEvent.class, MENU_SCREENS);
        listen(modEventBus, AddClientReloadListenersEvent.class, RELOAD_LISTENERS);
        listen(modEventBus, RegisterRenderPipelinesEvent.class, RENDER_PIPELINES);
        listen(modEventBus, EntityRenderersEvent.RegisterRenderers.class, RENDERERS);
        listen(modEventBus, EntityRenderersEvent.RegisterLayerDefinitions.class, LAYER_DEFINITIONS);
        modEventBus.addListener(EntityRenderersEvent.AddLayers.class, NeoForgeClientHelper::addVillagerLayers);
    }

    /** Checks the class of the villager renderer: another mod may have replaced it ({@link RendererLayers}). */
    private static void addVillagerLayers(EntityRenderersEvent.AddLayers event) {
        runPendingBootstrap();
        Object renderer = event.getRenderer(EntityType.VILLAGER);
        VILLAGER_LAYERS.apply(renderer);
    }

    private static <E extends Event> void listen(IEventBus modEventBus, Class<E> type, ReplayQueue<E> queue) {
        modEventBus.addListener(type, event -> replay(queue, event));
    }

    private static synchronized <E> void replay(ReplayQueue<E> queue, E event) {
        runPendingBootstrap();
        queue.replay(event);
    }

    private static synchronized void runPendingBootstrap() {
        if (pendingBootstrap != null) {
            Runnable bootstrap = pendingBootstrap;
            pendingBootstrap = null;
            bootstrap.run();
        }
    }

    /**
     * True when the bootstrap ran, every registration event fired, every queued registration was
     * applied and the last {@link EntityRenderersEvent.AddLayers} added every villager layer.
     * NeoForge fires the registration events in the {@code Minecraft} constructor, and
     * {@code AddLayers} when the entity renderers are built in each resource reload, after
     * {@code FMLClientSetupEvent}.
     */
    public static synchronized boolean allApplied() {
        return pendingBootstrap == null && QUEUES.stream().allMatch(ReplayQueue::isDone) && VILLAGER_LAYERS.isDone();
    }

    /** One status per registration event, for example "RegisterParticleProvidersEvent: 12 applied". */
    public static synchronized List<String> status() {
        return Stream.concat(QUEUES.stream().map(ReplayQueue::status), Stream.of(VILLAGER_LAYERS.status())).toList();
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
    public void registerModelLayer(ModelLayerLocation layer, Supplier<LayerDefinition> definition) {
        LAYER_DEFINITIONS.add(event -> event.registerLayerDefinition(layer, definition));
    }

    @Override
    public <T extends ParticleOptions> void registerParticleProvider(ParticleType<T> type, Function<SpriteSet, ParticleProvider<T>> factory) {
        PARTICLE_PROVIDERS.add(event -> event.registerSpriteSet(type, factory::apply));
    }

    @Override
    public void registerReloadListener(Identifier id, PreparableReloadListener listener) {
        RELOAD_LISTENERS.add(event -> event.addListener(id, listener));
    }

    @Override
    public void registerRenderPipeline(RenderPipeline pipeline) {
        RENDER_PIPELINES.add(event -> event.registerPipeline(pipeline));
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
    public void registerConditionalItemModelProperty(Identifier id, MapCodec<? extends ConditionalItemModelProperty> codec) {
        CONDITIONAL_PROPERTIES.add(event -> event.register(id, codec));
    }

    @Override
    public <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, PSScreens.Factory<M, S> factory) {
        MENU_SCREENS.add(event -> event.<M, S>register(type, factory::create));
    }

    @Override
    public void addVillagerLayer(Function<RenderLayerParent<VillagerRenderState, VillagerModel>, RenderLayer<VillagerRenderState, VillagerModel>> factory) {
        VILLAGER_LAYERS.add(renderer -> renderer.addLayer(factory.apply(renderer)));
    }

    /** {@link ItemTooltipEvent} fires on the game bus, so this listens at once. */
    @Override
    public void addTooltipListener(TooltipListener listener) {
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> listener.append(event.getItemStack(), event.getToolTip()));
    }
}
