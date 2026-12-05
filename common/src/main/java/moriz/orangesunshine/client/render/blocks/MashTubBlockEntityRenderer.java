package moriz.orangesunshine.client.render.blocks;

import java.util.Random;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import moriz.orangesunshine.block.entity.MashTubBlockEntity;
import moriz.orangesunshine.client.render.FluidBoxRenderer;
import moriz.orangesunshine.client.render.ItemSubmitHelper;
import moriz.orangesunshine.fluid.SimpleFluid;
import moriz.orangesunshine.fluid.container.Resovoir;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/**
 * Renders the fluid in the mash tub, or its solid contents, and the ingredients that float in it
 * (Lukas Tenbrink 2014, Sollace 2023).
 */
public class MashTubBlockEntityRenderer implements BlockEntityRenderer<MashTubBlockEntity, MashTubRenderState> {
    private final ItemModelResolver itemModelResolver;

    public MashTubBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public MashTubRenderState createRenderState() {
        return new MashTubRenderState();
    }

    @Override
    public void extractRenderState(MashTubBlockEntity entity, MashTubRenderState state, float tickDelta, Vec3 offset, CrumblingOverlay crumbling) {
        // Position, light and break progress: without them the block draws at the world origin, unlit.
        BlockEntityRenderer.super.extractRenderState(entity, state, tickDelta, offset, crumbling);
        Resovoir tank = entity.getTank(Direction.UP);
        SimpleFluid fluid = tank.getFluidType();

        state.fluidHeight = 0.1F;
        state.surfaceSprite = null;
        state.surfaceColor = -1;
        if (!fluid.isEmpty()) {
            float fillPercentage = Mth.clamp((float) tank.getLevel() / tank.getCapacity(), 0, 2);
            state.fluidHeight = 0.3F + fillPercentage * 0.6F;
            state.boxHeight = state.fluidHeight;
            FluidBoxRenderer.FluidAppearance appearance = FluidBoxRenderer.FluidAppearance.of(fluid, tank.getStack());
            state.surfaceSprite = appearance.sprite();
            state.surfaceColor = ARGB.opaque(appearance.color());
        } else if (!entity.solidContents.isEmpty() && entity.solidContents.getItem() instanceof BlockItem) {
            state.surfaceSprite = FluidBoxRenderer.solidSprite(entity.solidContents);
            state.boxHeight = 0.5F;
        }

        Minecraft client = Minecraft.getInstance();
        state.ticks = (client.player == null ? 0 : client.player.tickCount) + tickDelta;

        state.ingredientCount = 0;
        long seed = entity.getBlockPos().asLong() + 1;
        Random random = new Random(seed);
        Object2IntMap<Item> ingredients = entity.getSuppliedIngredients();
        for (Item item : ingredients.keySet()) {
            for (int c = 0; c < ingredients.getInt(item); c++) {
                MashTubRenderState.Ingredient ingredient = state.nextIngredient();
                ingredient.x = 0.5F + (random.nextFloat() - 0.5F) * 1.5F;
                ingredient.z = 0.5F + (random.nextFloat() - 0.5F) * 1.5F;
                ingredient.rotation = random.nextFloat() * 360.0f;
                ingredient.copy = c;
                ItemSubmitHelper.updateForBlock(itemModelResolver, ingredient.item, item.getDefaultInstance(),
                        ItemDisplayContext.FIXED, entity.getLevel(), (int) seed);
            }
        }
    }

    @Override
    public void submit(MashTubRenderState state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState cameraState) {
        TextureAtlasSprite sprite = state.surfaceSprite;
        if (sprite != null) {
            int color = state.surfaceColor;
            int light = state.lightCoords;
            float height = state.boxHeight;
            // The geometry renderer runs after submit returned: it draws with its own pose only.
            collector.order(0).submitCustomGeometry(matrices, FluidBoxRenderer.renderType(sprite), (pose, vertices) ->
                    FluidBoxRenderer.draw(pose, vertices, sprite, color, light, OverlayTexture.NO_OVERLAY,
                            -0.5F, 0, -0.5F, 2, height, 2, Direction.UP));
        }

        matrices.pushPose();
        matrices.translate(0, 0.75f, 0);
        for (int i = 0; i < state.ingredientCount; i++) {
            MashTubRenderState.Ingredient ingredient = state.ingredients.get(i);
            matrices.pushPose();
            matrices.translate(ingredient.x, state.fluidHeight / 16F - 0.02F, ingredient.z);
            matrices.mulPose(Axis.YP.rotationDegrees(ingredient.rotation));
            matrices.scale(0.3F, 0.3F, 0.3F);

            int singleDifference = ingredient.copy * 5;
            float bob = Mth.sin((state.ticks + singleDifference) / 8F) * 0.2F;
            float spin = Mth.cos((state.ticks + singleDifference) / 8F) * 0.12F;

            matrices.translate(0, bob, -0.2F);
            matrices.mulPose(Axis.ZN.rotationDegrees(-50 * spin));
            matrices.mulPose(Axis.YN.rotationDegrees((state.ticks + ingredient.copy) % 360));
            ItemSubmitHelper.submit(ingredient.item, matrices, collector, state.lightCoords);
            matrices.popPose();
        }
        matrices.popPose();
    }
}
