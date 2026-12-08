package moriz.orangesunshine.fabric.platform;

import java.util.function.Function;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import moriz.orangesunshine.client.screen.PSScreens;
import moriz.orangesunshine.mixin.client.AccessorConditionalItemModelProperties;
import moriz.orangesunshine.mixin.client.AccessorItemTintSources;
import moriz.orangesunshine.platform.ClientHelper;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.ResourceReloaderKeys;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Fabric client registrations. Each call registers at once. Fabric API's transitive access
 * wideners open the vanilla renderer and menu screen registries. Only the client entrypoint
 * loads this class.
 */
public final class FabricClientHelper implements ClientHelper {
    @Override
    public <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
        BlockEntityRenderers.register(type, provider);
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
        EntityRenderers.register(type, provider);
    }

    @Override
    public void registerModelLayer(ModelLayerLocation layer, Supplier<LayerDefinition> definition) {
        EntityModelLayerRegistry.registerModelLayer(layer, definition::get);
    }

    @Override
    public <T extends ParticleOptions> void registerParticleProvider(ParticleType<T> type, Function<SpriteSet, ParticleProvider<T>> factory) {
        ParticleFactoryRegistry.getInstance().register(type, factory::apply);
    }

    @Override
    public void registerReloadListener(Identifier id, PreparableReloadListener listener) {
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(id, listener);
    }

    @Override
    public void registerShaderReloadListener(Identifier id, PreparableReloadListener listener) {
        ResourceLoader loader = ResourceLoader.get(PackType.CLIENT_RESOURCES);
        loader.registerReloader(id, listener);
        loader.addReloaderOrdering(ResourceReloaderKeys.Client.SHADERS, id);
    }

    @Override
    public void registerBlockRenderLayer(Block block, ChunkSectionLayer layer) {
        BlockRenderLayerMap.putBlock(block, layer);
    }

    /** Fabric API has no item tint source registry, so this writes to the vanilla one. */
    @Override
    public void registerItemTintSource(Identifier id, MapCodec<? extends ItemTintSource> codec) {
        AccessorItemTintSources.orangesunshine$getIdMapper().put(id, codec);
    }

    /** Fabric API has no conditional item model property registry, so this writes to the vanilla one. */
    @Override
    public void registerConditionalItemModelProperty(Identifier id, MapCodec<? extends ConditionalItemModelProperty> codec) {
        AccessorConditionalItemModelProperties.orangesunshine$getIdMapper().put(id, codec);
    }

    @Override
    public <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void registerMenuScreen(
            MenuType<? extends M> type, PSScreens.Factory<M, S> factory) {
        MenuScreens.<M, S>register(type, factory::create);
    }

    @Override
    public void addVillagerLayer(Function<RenderLayerParent<VillagerRenderState, VillagerModel>, RenderLayer<VillagerRenderState, VillagerModel>> factory) {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (type == EntityType.VILLAGER && renderer instanceof VillagerRenderer villager) {
                helper.register(factory.apply(villager));
            }
        });
    }

    @Override
    public void addTooltipListener(TooltipListener listener) {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> listener.append(stack, lines));
    }
}
