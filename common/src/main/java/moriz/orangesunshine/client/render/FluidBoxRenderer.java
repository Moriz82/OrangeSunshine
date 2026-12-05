package moriz.orangesunshine.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.util.MathUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

/**
 * Draws boxes of fluid (Lukas Tenbrink 2014, Sollace 2023). Each face spans the whole sprite, as
 * in the original. The box is in the units of the pose: a renderer that scales the pose scales
 * the box.
 */
public final class FluidBoxRenderer {
    private FluidBoxRenderer() {
    }

    /** The render type of a sprite of the block atlas, as the original used for fluids and solids. */
    public static RenderType renderType(TextureAtlasSprite sprite) {
        return RenderTypes.entityTranslucent(sprite.atlasLocation());
    }

    /** The sprite that shows a solid block item in a container: its block's particle sprite. */
    public static TextureAtlasSprite solidSprite(ItemStack stack) {
        Block block = stack.getItem() instanceof BlockItem item ? item.getBlock() : Blocks.AIR;
        return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(block.defaultBlockState());
    }

    /**
     * Draws the given faces of the box from ({@code x}, {@code y}, {@code z}) with the given size.
     * Only {@code pose} positions the box: a submitted geometry renderer runs after the caller's
     * pose stack has changed.
     */
    public static void draw(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int color, int light, int overlay,
            float x, float y, float z, float width, float height, float length, Direction... directions) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float x1 = x + width;
        float y1 = y + height;
        float z1 = z + length;
        for (Direction direction : directions) {
            switch (direction) {
                case DOWN -> {
                    vertex(pose, buffer, x, y, z, u0, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y, z, u1, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y, z1, u1, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x, y, z1, u0, v1, color, light, overlay, direction);
                }
                case UP -> {
                    vertex(pose, buffer, x, y1, z, u0, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x, y1, z1, u0, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y1, z1, u1, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y1, z, u1, v0, color, light, overlay, direction);
                }
                case EAST -> {
                    vertex(pose, buffer, x1, y, z, u0, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y1, z, u1, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y1, z1, u1, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y, z1, u0, v1, color, light, overlay, direction);
                }
                case WEST -> {
                    vertex(pose, buffer, x, y, z, u0, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x, y, z1, u1, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x, y1, z1, u1, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x, y1, z, u0, v1, color, light, overlay, direction);
                }
                case NORTH -> {
                    vertex(pose, buffer, x, y, z, u0, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x, y1, z, u0, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y1, z, u1, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y, z, u1, v0, color, light, overlay, direction);
                }
                case SOUTH -> {
                    vertex(pose, buffer, x, y, z1, u0, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y, z1, u1, v0, color, light, overlay, direction);
                    vertex(pose, buffer, x1, y1, z1, u1, v1, color, light, overlay, direction);
                    vertex(pose, buffer, x, y1, z1, u0, v1, color, light, overlay, direction);
                }
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v,
            int color, int light, int overlay, Direction direction) {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    public record FluidAppearance(Identifier texture, TextureAtlasSprite sprite, int color) {
        /** Vanilla's default water colour, used when no level is loaded. */
        private static final int DEFAULT_WATER_COLOR = 0x3F76E4;

        /**
         * The sprite and colour of a fluid. A mod fluid uses its flow texture untinted, or water's
         * sprite with its own colour. A vanilla fluid uses its block's sprite and the colour the game gives it
         * (the biome's water colour at the player for water), as the original read them from
         * the Fabric fluid render handler.
         */
        public static FluidAppearance of(SimpleFluid fluid, ItemStack stack) {
            Minecraft client = Minecraft.getInstance();
            TextureAtlas atlas = (TextureAtlas) client.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS);
            Optional<Identifier> flowTexture = fluid.getFlowTexture(stack);
            if (flowTexture.isPresent()) {
                // A flow texture carries its own colours: no tint (original).
                TextureAtlasSprite sprite = atlas.getSprite(flowTexture.get());
                return new FluidAppearance(sprite.atlasLocation(), sprite, 0xFFFFFF);
            }
            TextureAtlasSprite sprite = client.getBlockRenderer().getBlockModelShaper().getParticleIcon(
                    fluid.isCustomFluid() ? Blocks.WATER.defaultBlockState() : fluid.getPhysical().getBlock().defaultBlockState());
            return new FluidAppearance(sprite.atlasLocation(), sprite, getItemColor(fluid, stack));
        }

        public static int getItemColor(SimpleFluid fluid, ItemStack stack) {
            if (!fluid.isCustomFluid()) {
                if (!fluid.getPhysical().isIn(FluidTags.WATER)) {
                    return 0xFFFFFF;
                }
                Minecraft client = Minecraft.getInstance();
                return client.level == null || client.player == null
                        ? DEFAULT_WATER_COLOR
                        : BiomeColors.getAverageWaterColor(client.level, client.player.blockPosition());
            }
            return fluid.getColor(stack);
        }

        public float[] rgba() {
            return new float[] {
                    MathUtils.r(color),
                    MathUtils.g(color),
                    MathUtils.b(color),
                    1
            };
        }
    }
}
