package moriz.orangesunshine.platform;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import moriz.orangesunshine.client.screen.PSScreens;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Client-only registrations through the loader's API. Get it with {@link Services#client()}.
 * Only client code may call it: the implementations load client-only classes, so a dedicated
 * server must never resolve this service.
 * <p>
 * The client entrypoint of each loader calls the registration lists
 * ({@code moriz.orangesunshine.client.PSClient#bootstrap()}) once, after the game registries
 * are filled. An implementation may queue a call until the loader's registration event fires.
 */
public interface ClientHelper {
    <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider);

    <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider);

    /** Adds an entity model layer, so a renderer can bake it through {@code EntityRendererProvider.Context.bakeLayer}. */
    void registerModelLayer(ModelLayerLocation layer, Supplier<LayerDefinition> definition);

    <T extends ParticleOptions> void registerParticleProvider(ParticleType<T> type, Function<SpriteSet, ParticleProvider<T>> factory);

    /**
     * Adds a client resource reload listener. Its order relative to the vanilla listeners is the loader's default and is
     * not checked. A listener that must run after {@code ShaderManager} uses {@link #registerShaderReloadListener}.
     */
    void registerReloadListener(Identifier id, PreparableReloadListener listener);

    /**
     * Adds a client resource reload listener with an explicit order after the vanilla {@code ShaderManager} listener
     * (NeoForge {@code addDependency}, Fabric {@code addReloaderOrdering}). Its apply step runs after
     * {@code ShaderManager.apply} has stored the new shader sources and cleared the pipeline cache, so a compile there
     * sees the sources of this reload. No mod pipeline is registered with the loader: a pipeline the loader
     * precompiles fails the whole reload when it does not compile, so the listener compiles them itself.
     */
    void registerShaderReloadListener(Identifier id, PreparableReloadListener listener);

    void registerBlockRenderLayer(Block block, ChunkSectionLayer layer);

    /** Adds an item tint source type that item model definitions can use in {@code "tints"} as {@code id}. */
    void registerItemTintSource(Identifier id, MapCodec<? extends ItemTintSource> codec);

    /** Adds a conditional item model property type that item model definitions can use as {@code "property"} {@code id}. */
    void registerConditionalItemModelProperty(Identifier id, MapCodec<? extends ConditionalItemModelProperty> codec);

    /**
     * Takes {@link PSScreens.Factory} because vanilla keeps {@code MenuScreens.ScreenConstructor}
     * package-private, and {@code common} compiles against vanilla.
     */
    <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, PSScreens.Factory<M, S> factory);

    /**
     * Adds a render layer to the vanilla villager renderer. The loader calls {@code factory} each
     * time it builds the renderer (at every resource reload), with that renderer.
     */
    void addVillagerLayer(Function<RenderLayerParent<VillagerRenderState, VillagerModel>, RenderLayer<VillagerRenderState, VillagerModel>> factory);

    /** Adds a listener that appends lines to every item tooltip, after the vanilla lines. */
    void addTooltipListener(TooltipListener listener);

    /** Appends tooltip lines for {@code stack}. */
    @FunctionalInterface
    interface TooltipListener {
        void append(ItemStack stack, List<Component> lines);
    }
}
