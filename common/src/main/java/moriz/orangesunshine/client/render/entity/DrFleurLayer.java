package moriz.orangesunshine.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;

import moriz.orangesunshine.entity.PSTradeOffers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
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
    /** The colour of a translucent mob in vanilla {@code LivingEntityRenderer}: white at alpha 0x26. */
    private static final int TRANSLUCENT_COLOR = 0x26FFFFFF;

    /**
     * How the layer draws Dr. Fleur, as vanilla {@code LivingEntityRenderer} draws a mob's body:
     * normal when visible, translucent for a viewer who sees invisible mobs (a spectator), only
     * the outline for a glowing invisible villager, otherwise not at all.
     */
    enum Look {
        NORMAL, TRANSLUCENT, OUTLINE, HIDDEN;

        static Look of(boolean invisible, boolean invisibleToViewer, boolean glowing) {
            if (!invisible) {
                return NORMAL;
            }
            if (!invisibleToViewer) {
                return TRANSLUCENT;
            }
            return glowing ? OUTLINE : HIDDEN;
        }
    }

    private final DrFleurModel model = new DrFleurModel();

    public DrFleurLayer(RenderLayerParent<VillagerRenderState, VillagerModel> parent) {
        super(parent);
    }

    /** True for a villager whose profession is {@code dr_fleur}. */
    public static boolean isDrFleur(@Nullable VillagerData data) {
        return data != null && data.profession().is(PSTradeOffers.DR_FLEUR_PROFESSION);
    }

    /**
     * True for a Dr. Fleur villager: its held trade item is not drawn, because vanilla draws it at
     * the crossed arms that Dr. Fleur does not have ({@code MixinCrossedArmsItemLayer}).
     */
    public static boolean hidesHeldItem(HoldingEntityRenderState state) {
        return state instanceof VillagerRenderState villager && isDrFleur(villager.villagerData);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, VillagerRenderState state, float yRot, float xRot) {
        if (!isDrFleur(state.villagerData)) {
            return;
        }
        Look look = Look.of(state.isInvisible, state.isInvisibleToPlayer, state.appearsGlowing());
        RenderType renderType = switch (look) {
            case NORMAL -> model.renderType(DrFleurModel.TEXTURE);
            case TRANSLUCENT -> RenderTypes.itemEntityTranslucentCull(DrFleurModel.TEXTURE);
            case OUTLINE -> RenderTypes.outline(DrFleurModel.TEXTURE);
            case HIDDEN -> null;
        };
        if (renderType == null) {
            return;
        }
        collector.order(ORDER).submitModel(model, state, poseStack, renderType, light,
                LivingEntityRenderer.getOverlayCoords(state, 0), look == Look.TRANSLUCENT ? TRANSLUCENT_COLOR : -1, null, state.outlineColor, null);
    }
}
