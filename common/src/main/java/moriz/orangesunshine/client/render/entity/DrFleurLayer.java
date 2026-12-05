package moriz.orangesunshine.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;

import moriz.orangesunshine.entity.PSTradeOffers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.world.entity.npc.villager.VillagerData;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a villager with the profession {@code dr_fleur} as {@link DrFleurModel} (FS 10.2). The
 * vanilla parts of that villager are hidden by {@code MixinVillagerModel}: the vanilla model and
 * the profession layer draw the same {@link VillagerModel} class, and its pose is set up only when
 * the frame is drawn, after every layer has submitted. Other villagers render unchanged.
 * Registered through {@code ClientHelper.addVillagerLayer}.
 */
public final class DrFleurLayer extends RenderLayer<VillagerRenderState, VillagerModel> {
    /** After the vanilla body (0) and the profession layer (1 to 3). */
    private static final int ORDER = 4;

    private final DrFleurModel model = new DrFleurModel();

    public DrFleurLayer(RenderLayerParent<VillagerRenderState, VillagerModel> parent) {
        super(parent);
    }

    /** True for a villager whose profession is {@code dr_fleur}. */
    public static boolean isDrFleur(@Nullable VillagerData data) {
        return data != null && data.profession().is(PSTradeOffers.DR_FLEUR_PROFESSION);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, VillagerRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !isDrFleur(state.villagerData)) {
            return;
        }
        collector.order(ORDER).submitModel(model, state, poseStack, model.renderType(DrFleurModel.TEXTURE), light,
                LivingEntityRenderer.getOverlayCoords(state, 0), -1, null, state.outlineColor, null);
    }
}
