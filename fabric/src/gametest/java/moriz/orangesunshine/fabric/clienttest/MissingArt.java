package moriz.orangesunshine.fabric.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import moriz.orangesunshine.OrangeSunshine;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * Finds missing block art without pixels: a block state with the missing model, a model or
 * fluid that uses the missing texture, and the model loader's warnings in the client log.
 */
final class MissingArt {
    /** Client log lines about missing models and textures (art batches 2 and 3 pass condition). */
    private static final List<String> LOG_PATTERNS = List.of(
            "Missing textures", "Missing texture", "Unable to load model", "Unable to resolve texture",
            "Unresolved texture references", "Using missing texture", "Missing sprite");

    private MissingArt() {
    }

    /**
     * The block states that draw a model ({@link RenderShape#MODEL}) and have the missing model or
     * a missing texture. Call it on the client thread.
     */
    static List<String> modelProblems(Minecraft client, Collection<BlockState> states) {
        ModelManager models = client.getModelManager();
        BlockStateModel missingModel = models.getMissingBlockStateModel();
        List<String> problems = new ArrayList<>();
        for (BlockState state : states) {
            if (state.getRenderShape() != RenderShape.MODEL) {
                continue;
            }
            BlockStateModel model = models.getBlockModelShaper().getBlockModel(state);
            if (model == missingModel) {
                problems.add(state + " has the missing model");
                continue;
            }
            Set<TextureAtlasSprite> sprites = new LinkedHashSet<>();
            sprites.add(model.particleIcon());
            for (BlockModelPart part : model.collectParts(RandomSource.create(42L))) {
                sprites.add(part.particleIcon());
                for (Direction side : sides()) {
                    for (BakedQuad quad : part.getQuads(side)) {
                        sprites.add(quad.sprite());
                    }
                }
            }
            if (sprites.stream().anyMatch(MissingArt::isMissing)) {
                problems.add(state + " uses the missing texture");
            }
        }
        return problems;
    }

    /** The fluid has a render handler, and none of its sprites is the missing texture. Call it on the client thread. */
    static List<String> fluidProblems(Minecraft client, BlockPos pos, FluidState state) {
        FluidRenderHandler handler = FluidRenderHandlerRegistry.INSTANCE.get(state.getType());
        if (handler == null) {
            return List.of(state + " has no fluid render handler");
        }
        TextureAtlasSprite[] sprites = handler.getFluidSprites(client.level, pos, state);
        for (TextureAtlasSprite sprite : sprites) {
            if (sprite == null || isMissing(sprite)) {
                return List.of(state + " uses the missing texture");
            }
        }
        return List.of();
    }

    /** The client log lines about missing {@code orangesunshine} models and textures. */
    static List<String> logProblems() {
        Path log = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("latest.log");
        try {
            return Files.readAllLines(log, StandardCharsets.UTF_8).stream()
                    .filter(line -> line.contains(OrangeSunshine.MOD_ID + ":") || line.contains(OrangeSunshine.MOD_ID + "/"))
                    .filter(line -> LOG_PATTERNS.stream().anyMatch(line::contains))
                    .map(line -> "client log: " + line.strip())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read the client log " + log, e);
        }
    }

    private static boolean isMissing(TextureAtlasSprite sprite) {
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    /** The six faces and the unculled quads ({@code null}). */
    private static List<Direction> sides() {
        List<Direction> sides = new ArrayList<>(List.of(Direction.values()));
        sides.add(null);
        return sides;
    }
}
