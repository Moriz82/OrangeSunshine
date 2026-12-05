package moriz.orangesunshine.client.render.bezier;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.resources.language.FormattedBidiReorder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;
import com.mojang.math.Axis;
import net.minecraft.util.ARGB;

public class BezierLabelRenderer {
    public static final BezierLabelRenderer INSTANCE = new BezierLabelRenderer();

    private float length;
    private int i;

    private final float scale = -1/12F;

    /**
     * Submits one text node per character of {@code text} along {@code bezier}. The collector
     * draws the nodes after this method returned, so each node gets its own one-character
     * sequence and its own copy of the pose.
     */
    public void submit(PoseStack matrices, SubmitNodeCollector collector, int light, Bezier bezier, Style style, Component text) {
        length = text.getString().length();
        i = 0;
        Path path = bezier.getPath();
        FormattedBidiReorder.reorder(text, !style.inwards).accept((charIndex, charStyle, character) -> {
            if (character != ' ') {
                double totalProgress = (style.spread ? (i / length) : (i * 0.5)) + style.shift;
                double finalProgress = ((totalProgress % 1) + 1) % 1;

                if (finalProgress >= style.bottomCap && finalProgress <= style.capTop) {
                    Path.Intermediate step = path.getStep(finalProgress);
                    Vector3d position = step.position();
                    Vector3d rotation = path.getNaturalRotation(step, 0.01);

                    float textSize = scale * step.fontSize();

                    matrices.pushPose();
                    matrices.translate(position.x, position.y, position.z);
                    matrices.scale(textSize, textSize, textSize);
                    matrices.mulPose(Axis.YP.rotationDegrees((float)rotation.x + (style.inwards ? 0 : 180)));
                    matrices.mulPose(Axis.XP.rotationDegrees((float)rotation.y));

                    @Nullable TextColor color = charStyle.getColor();
                    collector.submitText(matrices, 0, 0, FormattedCharSequence.codepoint(character, charStyle), false,
                            Font.DisplayMode.NORMAL, light, color == null ? 0xFFFFFFFF : ARGB.opaque(color.getValue()), 0, 0);
                    matrices.popPose();
                }
            }
            i++;
            return true;
        });
    }

    public static class Style {
        float capTop;
        float bottomCap;
        boolean inwards;
        boolean spread;
        float shift;

        public Style spread(boolean spread) {
            this.spread = spread;
            return this;
        }

        public Style shift(float shift) {
            this.shift = shift;
            return this;
        }

        public Style inwards(boolean inwards) {
            this.inwards = inwards;
            return this;
        }

        public Style bottomCap(float capBottom) {
            this.bottomCap = capBottom;
            return this;
        }

        public Style topCap(float capTop) {
            this.capTop = capTop;
            return this;
        }
    }
}
