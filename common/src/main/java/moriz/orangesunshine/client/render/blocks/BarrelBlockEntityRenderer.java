package moriz.orangesunshine.client.render.blocks;

import moriz.orangesunshine.block.BarrelBlock;
import moriz.orangesunshine.block.entity.BarrelBlockEntity;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.Resovoir;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import java.util.HashMap;
import java.util.Map;

public class BarrelBlockEntityRenderer implements BlockEntityRenderer<BarrelBlockEntity, BarrelRenderState> {
    private static final float SYMBOL_Z = -0.4376F + 0.06F;
    private static final float SYMBOL_SIZE = 0.5F;

    private final BarrelModel model;
    /**
     * Whether each fluid symbol texture exists. A resource reload builds a new renderer
     * (BlockEntityRenderDispatcher.onResourceManagerReload), so this cache never outlives the
     * resource packs it was filled from. Render thread only.
     */
    private final Map<Identifier, Boolean> symbolExists = new HashMap<>();

    public BarrelBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        model = new BarrelModel(BarrelModel.getTexturedMeshDefinition().bakeRoot());
    }

    @Override
    public BarrelRenderState createRenderState() {
        return new BarrelRenderState();
    }

    @Override
    public void extractRenderState(BarrelBlockEntity entity, BarrelRenderState state, float tickDelta, Vec3 offset, CrumblingOverlay crumbling) {
        // Position, light and break progress: without them the barrel draws at the world origin, unlit.
        BlockEntityRenderer.super.extractRenderState(entity, state, tickDelta, offset, crumbling);
        state.facing = entity.getBlockState().getValue(BarrelBlock.FACING);
        state.tapRotation = entity.tapRotation;
        BlockState blockState = entity.getBlockState();
        state.xRot = state.facing.getAxis() == Direction.Axis.Y ? Mth.HALF_PI : 0;
        state.y = 9 - 2 * state.xRot;
        state.tapVisible = state.xRot == 0 && blockState.getValue(BarrelBlock.TAPPED);
        state.rackVisible = state.xRot == 0;
        state.treeY = state.rackVisible ? 0 : 2;
        state.texture = getBarrelTexture(entity);

        Resovoir tank = entity.getTank(Direction.UP);
        SimpleFluid fluid = tank.getFluidType();
        Identifier symbol = fluid.isEmpty() ? null : fluid.getSymbol(tank.getStack());
        // A fluid without its own symbol texture shows no symbol (the original checked the same).
        state.symbol = symbol != null && symbolExists.computeIfAbsent(symbol, BarrelBlockEntityRenderer::textureExists) ? symbol : null;
    }

    private static boolean textureExists(Identifier texture) {
        return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
    }

    @Override
    public void submit(BarrelRenderState state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState cameraState) {
        matrices.pushPose();
        matrices.translate(0.5F, 0, 0.5F);
        matrices.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));

        // The model poses itself from the state when it renders (BarrelModel.setupAnim).
        // Tint -1 (white), no sprite, outline 0: a non-zero outline colour draws the barrel a
        // second time as a flat white silhouette over the textured one.
        collector.order(0).submitModel(model, state, matrices, model.renderType(state.texture), state.lightCoords,
                OverlayTexture.NO_OVERLAY, -1, null, 0, state.breakProgress);

        if (state.symbol != null) {
            submitSymbol(state, matrices, collector);
        }

        matrices.popPose();
    }

    /** The fluid's symbol on both round faces of the barrel, as the original renderer drew it. */
    private void submitSymbol(BarrelRenderState state, PoseStack matrices, SubmitNodeCollector collector) {
        matrices.pushPose();
        matrices.translate(0, 0.5, 0);
        if (state.facing.getAxis() == Direction.Axis.Y) {
            matrices.mulPose(Axis.XP.rotationDegrees(90));
            matrices.translate(0, -0.1, 0);
        }
        matrices.mulPose(Axis.YP.rotationDegrees(90));
        int light = state.lightCoords;
        // The geometry renderer runs after submit returned: it uses only its own pose.
        collector.order(0).submitCustomGeometry(matrices, model.renderType(state.symbol), (pose, vertices) -> {
            PoseStack.Pose face = pose.copy();
            for (int i = 0; i < 2; i++) {
                symbolVertex(vertices, face, -SYMBOL_SIZE, -SYMBOL_SIZE, 1, 1, light);
                symbolVertex(vertices, face, -SYMBOL_SIZE,  SYMBOL_SIZE, 1, 0, light);
                symbolVertex(vertices, face,  SYMBOL_SIZE,  SYMBOL_SIZE, 0, 0, light);
                symbolVertex(vertices, face,  SYMBOL_SIZE, -SYMBOL_SIZE, 0, 1, light);
                face.rotate(Axis.YP.rotationDegrees(180));
            }
        });
        matrices.popPose();
    }

    private static void symbolVertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        vertices.addVertex(pose, x, y, SYMBOL_Z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }

    /** The texture of the barrel's wood: {@code textures/entity/barrel/<block id>.png}. */
    public static Identifier getBarrelTexture(BarrelBlockEntity barrel) {
        return BuiltInRegistries.BLOCK.getKey(barrel.getBlockState().getBlock())
                .withPath(path -> "textures/entity/barrel/" + path + ".png");
    }
}
