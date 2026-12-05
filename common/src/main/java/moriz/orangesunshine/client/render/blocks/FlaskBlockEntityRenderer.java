package moriz.orangesunshine.client.render.blocks;

import moriz.orangesunshine.block.entity.FlaskBlockEntity;
import moriz.orangesunshine.client.render.FluidBoxRenderer;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.Resovoir;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Migrated to 1.21.11 Mojmap with RenderState
 */
public class FlaskBlockEntityRenderer<T extends FlaskBlockEntity> implements BlockEntityRenderer<T, FlaskRenderState> {

    public FlaskBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public FlaskRenderState createRenderState() {
        return new FlaskRenderState();
    }

    @Override
    public void extractRenderState(T entity, FlaskRenderState state, float tickDelta, Vec3 offset, CrumblingOverlay crumbling) {
        // Position, light and break progress: without them the block draws at the world origin, unlit.
        BlockEntityRenderer.super.extractRenderState(entity, state, tickDelta, offset, crumbling);
        Resovoir tank = entity.getTank(Direction.UP);
        SimpleFluid fluid = tank.getFluidType();
        if (fluid.isEmpty()) {
            state.fluidSprite = null;
            return;
        }
        FluidBoxRenderer.FluidAppearance appearance = FluidBoxRenderer.FluidAppearance.of(fluid, tank.getStack());
        state.fluidSprite = appearance.sprite();
        state.fluidColor = ARGB.opaque(appearance.color());
        state.fluidLevel = Mth.clamp((float) tank.getLevel() / (float) tank.getCapacity(), 0, 1);
    }

    /** The fluid as a cross of boxes in the flask's bulb, as the original drew it (units of 1/8 block). */
    @Override
    public void submit(FlaskRenderState state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState cameraState) {
        TextureAtlasSprite sprite = state.fluidSprite;
        if (sprite == null) {
            return;
        }
        matrices.pushPose();
        matrices.translate(0.5F, 0, 0.5F);
        float scale = 1/8F - 0.001F;
        matrices.scale(scale, scale, scale);

        int color = state.fluidColor;
        int light = state.lightCoords;
        float height = state.fluidLevel;
        // The geometry renderer runs after submit returned: it draws with its own pose only.
        collector.order(0).submitCustomGeometry(matrices, FluidBoxRenderer.renderType(sprite), (pose, vertices) -> {
            int overlay = OverlayTexture.NO_OVERLAY;
            FluidBoxRenderer.draw(pose, vertices, sprite, color, light, overlay, -1, 0, -2, 2, height, 1, Direction.NORTH, Direction.UP);
            FluidBoxRenderer.draw(pose, vertices, sprite, color, light, overlay, -1, 0,  1, 2, height, 1, Direction.SOUTH, Direction.UP);
            FluidBoxRenderer.draw(pose, vertices, sprite, color, light, overlay, -2, 0, -1, 1, height, 2, Direction.WEST, Direction.UP);
            FluidBoxRenderer.draw(pose, vertices, sprite, color, light, overlay,  1, 0, -1, 1, height, 2, Direction.EAST, Direction.UP);
            FluidBoxRenderer.draw(pose, vertices, sprite, color, light, overlay, -1, 0, -1, 2, height, 2, Direction.UP);
        });

        matrices.popPose();
    }
}
