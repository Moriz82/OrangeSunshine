package moriz.orangesunshine.client.render.blocks;

import moriz.orangesunshine.block.PlacedDrinksBlock;
import moriz.orangesunshine.client.render.PlacedDrinksModelProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.mojang.math.Axis;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;

/**
 * Migrated to 1.21.11 Mojmap with RenderState
 */
public class DrinksBlockEntityRenderer implements BlockEntityRenderer<PlacedDrinksBlock.Data, DrinksRenderState> {
    private static final VoxelShape FILLED_SLOT_RAY_TRACE_SHAPE = Block.box(-2 + 8, 0, -2 + 8, 2 + 8, 4, 2 + 8);
    private static final VoxelShape EMPTY_SLOT_RAY_TRACE_SHAPE = Block.box(-2 + 8, 0, -2 + 8, 2 + 8, 0.16, 2 + 8);

    private final ItemModelResolver itemModelResolver;

    public DrinksBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public DrinksRenderState createRenderState() {
        return new DrinksRenderState();
    }

    @Override
    public void extractRenderState(PlacedDrinksBlock.Data entity, DrinksRenderState state, float tickDelta, Vec3 offset, CrumblingOverlay crumbling) {
        // Position, light and break progress: without them the block draws at the world origin, unlit.
        BlockEntityRenderer.super.extractRenderState(entity, state, tickDelta, offset, crumbling);
        state.count = 0;
        int seed = entity.getBlockPos().hashCode();
        entity.forEachDrink((y, drink) -> {
            ItemStack stack = drink.stack();
            DrinksRenderState.Drink entry = state.next();
            entry.x = drink.x();
            entry.y = y;
            entry.z = drink.z();
            entry.rotation = drink.rotation();
            entry.item = stack.getItem();
            entry.fill = PlacedDrinksModelProvider.INSTANCE.extract(itemModelResolver, stack, entity.getLevel(), seed, entry.vessel, entry.fluid);
            return PlacedDrinksModelProvider.INSTANCE.get(stack.getItem()).orElse(PlacedDrinksModelProvider.Entry.DEFAULT).height();
        });

        Minecraft client = Minecraft.getInstance();
        state.hitPos = null;
        if (client.player != null && client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK) {
            BlockHitResult hit = (BlockHitResult)client.hitResult;
            if (hit.getBlockPos().equals(entity.getBlockPos())) {
                PlacedDrinksBlock.Data.getHitPos(hit).ifPresent(pos -> {
                    state.hitPos = pos;
                    state.hasDrinkAtHitPos = entity.hasDrink(pos);
                });
            }
        }
    }

    @Override
    public void submit(DrinksRenderState state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState cameraState) {
        for (int i = 0; i < state.count; i++) {
            DrinksRenderState.Drink drink = state.drinks.get(i);
            matrices.pushPose();
            matrices.translate(drink.x, drink.y, drink.z);
            matrices.translate(0.5F, 0, 0.5F);
            matrices.mulPose(Axis.YP.rotationDegrees(drink.rotation));
            matrices.translate(-0.5F, 0, -0.5F);
            PlacedDrinksModelProvider.INSTANCE.submit(drink.item, drink.vessel, drink.fluid, drink.fill, matrices, collector,
                    state.lightCoords, OverlayTexture.NO_OVERLAY);
            matrices.popPose();
        }

        if (state.hitPos != null) {
            VoxelShape shape = state.hasDrinkAtHitPos ? FILLED_SLOT_RAY_TRACE_SHAPE : EMPTY_SLOT_RAY_TRACE_SHAPE;
            double x = state.hitPos.getX() / 16.0;
            double z = state.hitPos.getZ() / 16.0;
            float lineWidth = Minecraft.getInstance().getWindow().getAppropriateLineWidth();
            // The geometry renderer runs after submit returned: it draws with its own pose only.
            collector.order(0).submitCustomGeometry(matrices, RenderTypes.lines(), (pose, vertices) -> {
                PoseStack outline = new PoseStack();
                outline.last().set(pose);
                ShapeRenderer.renderShape(outline, vertices, shape, x, 0.0, z, ARGB.black(102), lineWidth);
            });
        }
    }
}
