package moriz.orangesunshine.client.render;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.block.entity.PSBlockEntities;
import moriz.orangesunshine.client.render.blocks.*;
import moriz.orangesunshine.entity.PSEntities;
import moriz.orangesunshine.platform.ClientHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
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
 * <p>World fluids are not listed here. Each loader draws every fluid of
 * {@link moriz.orangesunshine.fluid.SimpleFluid#all()} with water's textures and the fluid's
 * colour: Fabric registers a {@code SimpleFluidRenderHandler} ({@code OrangeSunshineClient}),
 * NeoForge registers client extensions for the fluid's own fluid type
 * ({@code OrangeSunshineNeoForgeClient}, types from {@code NeoForgeFluidTypes}).
 */
public interface PSRenderers {
    record EntityRendererEntry<T extends Entity>(EntityType<? extends T> type, EntityRendererProvider<T> provider) {}

    record BlockEntityRendererEntry<T extends BlockEntity, S extends BlockEntityRenderState>(
            BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {}

    static List<EntityRendererEntry<?>> entityRenderers() {
        return List.of(
                entity(PSEntities.REALITY_RIFT, RealityRiftEntityRenderer::new)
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

    /** Registers every renderer and block render layer through {@link Services#client()}. */
    static void register() {
        ClientHelper client = Services.client();
        entityRenderers().forEach(entry -> register(client, entry));
        blockEntityRenderers().forEach(entry -> register(client, entry));
        blockRenderLayers().forEach(client::registerBlockRenderLayer);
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
