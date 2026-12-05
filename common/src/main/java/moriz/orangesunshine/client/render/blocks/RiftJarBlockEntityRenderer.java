package moriz.orangesunshine.client.render.blocks;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.entity.RiftJarBlockEntity;
import moriz.orangesunshine.client.render.bezier.Bezier;
import moriz.orangesunshine.client.render.bezier.BezierLabelRenderer;
import moriz.orangesunshine.client.render.ZeroScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import com.mojang.math.Axis;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

import org.joml.Vector3d;

/**
 * Migrated to 1.21.11 Mojmap with RenderState
 */
public class RiftJarBlockEntityRenderer implements BlockEntityRenderer<RiftJarBlockEntity, RiftJarRenderState> {
    public static final Identifier TEXTURE = OrangeSunshine.id("textures/entity/rift_jar/rift_jar.png");
    public static final Identifier CRACKED_TEXTURE = OrangeSunshine.id("textures/entity/rift_jar/rift_jar_cracked.png");
    private static final Identifier FONT = Identifier.fromNamespaceAndPath("minecraft", "alt");

    private static final Bezier SPHERE_BEZIER_PATH = Bezier.sphere(3, 8, 0.2);
    private static final Bezier OUTGOING_PATH = Bezier.spiral(0.06, 6, 6, 1, 0.2, 0);

    private static final BezierLabelRenderer.Style LABEL_STYLE = new BezierLabelRenderer.Style().spread(true);
    private static final Style FONT_STYLE = Style.EMPTY.withFont(new FontDescription.Resource(FONT));
    private static final Component SMALL_SPIRAL_TEXT = Component.literal("This is a small spiral.").withStyle(FONT_STYLE);

    private final RiftJarModel model;
    private final ModelPart interior;

    public RiftJarBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        model = new RiftJarModel(RiftJarModel.getTexturedMeshDefinition().bakeRoot());
        interior = RiftJarModel.getInteriorMeshDefinition().bakeRoot().getChild("interior");
    }

    @Override
    public RiftJarRenderState createRenderState() {
        return new RiftJarRenderState();
    }

    @Override
    public void extractRenderState(RiftJarBlockEntity entity, RiftJarRenderState state, float tickDelta, Vec3 offset, CrumblingOverlay crumbling) {
        // Position, light and break progress: without them the block draws at the world origin, unlit.
        BlockEntityRenderer.super.extractRenderState(entity, state, tickDelta, offset, crumbling);
        state.facing = entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        state.fractionOpen = entity.fractionOpen;
        state.fractionHandleUp = entity.fractionHandleUp;
        state.currentRiftFraction = entity.currentRiftFraction;
        state.jarBroken = entity.jarBroken;
        state.ticks = entity.ticksAliveVisual + tickDelta;
        state.pos = entity.getBlockPos().getCenter();
        state.connections.clear();
        state.connections.addAll(entity.getConnections());
    }

    @Override
    public void submit(RiftJarRenderState state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState cameraState) {
        matrices.pushPose();
        matrices.translate(0.5F, 0.5f, 0.5F);

        matrices.pushPose();
        matrices.mulPose(Axis.YP.rotationDegrees(90 - state.facing.toYRot()));

        // The model poses itself from the state when it renders (RiftJarModel.setupAnim).
        matrices.translate(0, 1.001F, 0);
        matrices.mulPose(Axis.XP.rotationDegrees(180));

        // Tint, then sprite, then outline 0: a non-zero outline colour draws the jar a second
        // time as a flat white outline over the textured glass.
        collector.order(0).submitModel(model, state, matrices, RenderTypes.entityTranslucent(TEXTURE), state.lightCoords,
                OverlayTexture.NO_OVERLAY, -1, null, 0, state.breakProgress);

        float crackedVisibility = state.jarBroken ? 1 : Math.min((state.currentRiftFraction - 0.5F) * 2, 1);

        if (crackedVisibility > 0) {
            collector.order(0).submitModel(model, state, matrices, model.renderType(CRACKED_TEXTURE), state.lightCoords,
                    OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(crackedVisibility, 1, 1, 1), null, 0, null);
        }

        if (state.currentRiftFraction > 0) {
            matrices.pushPose();
            matrices.translate(0, 1.5F, 0);
            matrices.mulPose(Axis.XN.rotationDegrees(180));
            matrices.scale(0.9F, 1, 0.9F);
            int tint = ARGB.colorFromFloat(Math.min(state.currentRiftFraction * 2, 1), 1, 1, 1);
            // The rift fills the jar: the interior part, posed by this stack, so it stays in the
            // jar in world space. The original zero-matter shader had no lightmap: full bright.
            ZeroScreen.render(state.ticks, (layer, u, v) -> collector.order(0).submitModelPart(
                    interior, matrices, layer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    null, false, false, tint, null, 0));
            matrices.popPose();
        }

        matrices.popPose();
        matrices.popPose();

        submitLabels(state, matrices, collector);
    }

    /** The spiral and circle texts of the rift connections and of the outgoing rift (original look). */
    private static void submitLabels(RiftJarRenderState state, PoseStack matrices, SubmitNodeCollector collector) {
        float outgoingStrength = state.fractionHandleUp * state.fractionOpen;
        if (state.connections.isEmpty() && outgoingStrength <= 0) {
            return;
        }
        matrices.pushPose();
        matrices.translate(0.5F, 0.5f, 0.5F);
        BezierLabelRenderer.Style style = LABEL_STYLE.shift(state.ticks * -0.002F);

        for (RiftJarBlockEntity.JarRiftConnection connection : state.connections) {
            Vector3d connectionPoint = new Vector3d(
                    connection.position.x - state.pos.x,
                    connection.position.y - (state.pos.y + 0.1F),
                    connection.position.z - state.pos.z
            );
            if (connection.bezier == null) {
                connection.bezier = Bezier.spiral(0.1, 0.5, 8, connectionPoint, 0.2, 0);
            }

            BezierLabelRenderer.INSTANCE.submit(matrices, collector, state.lightCoords, connection.bezier, style.topCap(connection.fractionUp), SMALL_SPIRAL_TEXT);

            if (connection.fractionUp > 0) {
                matrices.pushPose();
                matrices.translate(connectionPoint.x, connectionPoint.y, connectionPoint.z);
                BezierLabelRenderer.INSTANCE.submit(matrices, collector, state.lightCoords,
                        SPHERE_BEZIER_PATH,
                        style.topCap(1),
                        Component.literal(cheeseString("This is a small circle.", 1 - connection.fractionUp, new Random(42))).withStyle(FONT_STYLE));
                matrices.popPose();
            }
        }

        if (outgoingStrength > 0) {
            BezierLabelRenderer.INSTANCE.submit(matrices, collector, state.lightCoords, OUTGOING_PATH, style.topCap(outgoingStrength), SMALL_SPIRAL_TEXT);
        }

        matrices.popPose();
    }

    public static String cheeseString(String string, float effect, Random rand) {
        if (effect <= 0) {
            return string;
        }

        StringBuilder builder = new StringBuilder(string.length());

        for (int i = 0; i < string.length(); i++) {
            if (rand.nextFloat() <= effect) {
                builder.append(' ');
            } else {
                builder.append(string.charAt(i));
            }
        }

        return builder.toString();
    }
}
