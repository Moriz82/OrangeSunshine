package moriz.orangesunshine.client.render;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.PSBlockEntities;
import moriz.orangesunshine.client.render.blocks.*;
import moriz.orangesunshine.client.render.entity.DrFleurLayer;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.platform.ClientHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.object.boat.BoatModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * The client render registrations, as plain data. {@link #register()} hands them to the
 * loader through {@link Services#client()}.
 *
 * <p>The juniper boats use the vanilla {@link BoatRenderer}. It bakes the model layer it is given
 * and reads its texture from the layer id: {@code orangesunshine:boat/juniper} draws
 * {@code textures/entity/boat/juniper.png}. Vanilla registers its boat layers in
 * {@code LayerDefinitions}, so {@link #modelLayers()} registers the mod's layers the same way.
 *
 * <p>World fluids are not listed here. Each loader draws every fluid of
 * {@link moriz.orangesunshine.fluid.SimpleFluid#all()} with water's textures and the fluid's
 * colour: Fabric registers a {@code SimpleFluidRenderHandler} ({@code OrangeSunshineClient}),
 * NeoForge registers client extensions for the fluid's own fluid type
 * ({@code OrangeSunshineNeoForgeClient}, types from {@code NeoForgeFluidTypes}).
 */
public interface PSRenderers {
    ModelLayerLocation JUNIPER_BOAT_LAYER = new ModelLayerLocation(OrangeSunshine.id("boat/juniper"), "main");
    ModelLayerLocation JUNIPER_CHEST_BOAT_LAYER = new ModelLayerLocation(OrangeSunshine.id("chest_boat/juniper"), "main");

    record EntityRendererEntry<T extends Entity>(EntityType<? extends T> type, EntityRendererProvider<T> provider) {}

    record BlockEntityRendererEntry<T extends BlockEntity, S extends BlockEntityRenderState>(
            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {}

    record ModelLayerEntry(ModelLayerLocation layer, Supplier<LayerDefinition> definition) {}

    /** The entity model layers that the renderers of {@link #entityRenderers()} bake, with the vanilla boat meshes. */
    static List<ModelLayerEntry> modelLayers() {
        return List.of(
                new ModelLayerEntry(JUNIPER_BOAT_LAYER, BoatModel::createBoatModel),
                new ModelLayerEntry(JUNIPER_CHEST_BOAT_LAYER, BoatModel::createChestBoatModel)
        );
    }

    static List<EntityRendererEntry<?>> entityRenderers() {
        return List.of(
                entity(PSEntities.REALITY_RIFT, RealityRiftEntityRenderer::new),
                entity(PSEntities.JUNIPER_BOAT, context -> new BoatRenderer(context, JUNIPER_BOAT_LAYER)),
                entity(PSEntities.JUNIPER_CHEST_BOAT, context -> new BoatRenderer(context, JUNIPER_CHEST_BOAT_LAYER))
        );
    }

    static List<BlockEntityRendererEntry<?, ?>> blockEntityRenderers() {
        return List.of(
                blockEntity(PSBlockEntities.BARREL, BarrelBlockEntityRenderer::new),
                blockEntity(PSBlockEntities.MASH_TUB, MashTubBlockEntityRenderer::new),
                blockEntity(PSBlockEntities.MIXING_TABLE_BLOCK_ENTITY, MixingTableEntityRenderer::new),
                blockEntity(PSBlockEntities.DRYING_TABLE, DryingTableBlockEntityRenderer::new),
                blockEntity(PSBlockEntities.FLASK, FlaskBlockEntityRenderer::new),
                // The distillery is a flask with a heater: the same renderer draws its fluid (original).
                blockEntity(PSBlockEntities.DISTILLERY, FlaskBlockEntityRenderer::new),
                blockEntity(PSBlockEntities.PEYOTE, PeyoteBlockEntityRenderer::new),
                blockEntity(PSBlockEntities.RIFT_JAR, RiftJarBlockEntityRenderer::new),
                blockEntity(PSBlockEntities.BOTTLE_RACK, BottleRackBlockEntityRenderer::new),
                blockEntity(PSBlockEntities.PLACED_DRINK, DrinksBlockEntityRenderer::new)
        );
    }

    static Map<Block, ChunkSectionLayer> blockRenderLayers() {
        Map<Block, ChunkSectionLayer> layers = new LinkedHashMap<>();
        layers.put(PSBlocks.DISTILLERY, ChunkSectionLayer.TRANSLUCENT);
        layers.put(PSBlocks.FLASK, ChunkSectionLayer.TRANSLUCENT);
        // Art batch 3 change 2 (RC-27): the beaker panes of the mixing table are translucent glass.
        layers.put(PSBlocks.MIXING_TABLE, ChunkSectionLayer.TRANSLUCENT);
        List.of(
                PSBlocks.JUNIPER_SAPLING,
                PSBlocks.JUNIPER_LEAVES,
                PSBlocks.FRUITING_JUNIPER_LEAVES,
                PSBlocks.LATTICE,
                PSBlocks.WINE_GRAPE_LATTICE,
                PSBlocks.MORNING_GLORY_LATTICE,
                PSBlocks.WEED,
                PSBlocks.HOP,
                PSBlocks.TOBACCO_PLANT,
                PSBlocks.COCA,
                PSBlocks.COFFEA,
                PSBlocks.MORNING_GLORY,
                PSBlocks.AGAVE_PLANT,
                PSBlocks.JIMSONWEEED,
                PSBlocks.BELLADONNA,
                PSBlocks.TOMATOES,
                PSBlocks.SALVIA,
                PSBlocks.KRATOM,
                PSBlocks.RED_SHROOMS,
                PSBlocks.BROWN_SHROOMS,
                PSBlocks.MUSHROOM_CUBENSIS,
                PSBlocks.RYE_CROP,
                PSBlocks.KAVA_PLANT,
                PSBlocks.AYAHUASCA,
                PSBlocks.CUT_POPPY_BLOCK,
                PSBlocks.SAN_PEDRO_BLOCK,
                PSBlocks.MASH_TUB,
                PSBlocks.JUNIPER_DOOR,
                PSBlocks.JUNIPER_TRAPDOOR,
                PSBlocks.POTTED_CANNABIS,
                PSBlocks.POTTED_JUNIPER_SAPLING,
                PSBlocks.POTTED_MORNING_GLORY,
                PSBlocks.POTTED_HOP,
                PSBlocks.POTTED_TOBACCO,
                PSBlocks.POTTED_COCA,
                PSBlocks.POTTED_COFFEA
        ).forEach(block -> layers.put(block, ChunkSectionLayer.CUTOUT));
        return layers;
    }

    /** Registers every model layer, renderer and block render layer through {@link Services#client()}. */
    static void register() {
        ClientHelper client = Services.client();
        modelLayers().forEach(entry -> client.registerModelLayer(entry.layer(), entry.definition()));
        entityRenderers().forEach(entry -> register(client, entry));
        blockEntityRenderers().forEach(entry -> register(client, entry));
        blockRenderLayers().forEach(client::registerBlockRenderLayer);
        client.addVillagerLayer(DrFleurLayer::new);
    }

    private static <T extends Entity> void register(ClientHelper client, EntityRendererEntry<T> entry) {
        client.registerEntityRenderer(entry.type(), entry.provider());
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void register(
            ClientHelper client, BlockEntityRendererEntry<T, S> entry) {
        client.registerBlockEntityRenderer(entry.type(), entry.provider());
    }

    private static <T extends Entity> EntityRendererEntry<T> entity(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
        return new EntityRendererEntry<>(type, provider);
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> BlockEntityRendererEntry<T, S> blockEntity(
            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
        return new BlockEntityRendererEntry<>(type, provider);
    }
}
