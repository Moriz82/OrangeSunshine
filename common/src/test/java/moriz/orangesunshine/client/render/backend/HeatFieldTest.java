package moriz.orangesunshine.client.render.backend;

import static moriz.orangesunshine.client.render.backend.UberLayout.Warp.HEAT_AMOUNT;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import moriz.orangesunshine.client.effect.TestFrames;
import moriz.orangesunshine.effect.Effects;

/**
 * Ruling P4-R16: the heat shimmer never folds. The displacement of {@code fx_heat} changes by less than one pixel from
 * a pixel to the next one, for every scroll position, so a straight thin pillar wavers as one piece.
 */
class HeatFieldTest {
    private static final String ASSETS = "/assets/orangesunshine/";
    /** The factor in {@code fx_heat} between HeatAmount and the offset in uv. */
    private static final double OFFSET = 0.05;
    private static final double ASPECT = 16.0 / 9.0;

    @Test
    void heatNeverFolds() throws IOException {
        Matcher scale = Pattern.compile("const float FX_HEAT_SCALE = ([0-9.]+);").matcher(text("shaders/include/fx/heat.glsl"));
        assertTrue(scale.find(), "heat.glsl declares FX_HEAT_SCALE");
        double k = Double.parseDouble(scale.group(1));
        BufferedImage noise;
        try (InputStream in = HeatFieldTest.class.getResourceAsStream(ASSETS + "textures/effect/heat_distortion_noise.png")) {
            noise = ImageIO.read(in);
        }
        UniformTarget target = new UniformTarget();
        UniformPacker.pack(TestFrames.only(Effects.INCREASED_BODILY_TEMPERATURE), QualityMode.FULL, target);
        float heat = target.buffer(UniformTarget.WARP).getFloat(HEAT_AMOUNT);
        assertTrue(heat > 0f, "the heat term is packed");
        double amount = heat * OFFSET * k * noise.getWidth();
        for (int channel = 0; channel < 2; channel++) {
            // The second tap reads uv.yx, so one screen step moves the two taps along the two texture axes.
            double acrossBoth = steepest(noise, channel, 1, 0) + steepest(noise, channel, 0, 1);
            // Red moves x (in units of the width), green moves y. The steepest step is the one along the height.
            double perPixel = amount * acrossBoth * (channel == 0 ? ASPECT : 1.0);
            assertTrue(perPixel < 1.0, "channel " + channel + " changes by " + perPixel + " pixels per pixel");
        }
    }

    /** The largest step between neighbour texels of the tiled noise, 0 to 1. Linear filtering never exceeds it. */
    private static double steepest(BufferedImage img, int channel, int dx, int dy) {
        int w = img.getWidth();
        int h = img.getHeight();
        int shift = 16 - 8 * channel;
        int max = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = img.getRGB(x, y) >> shift & 0xFF;
                int b = img.getRGB((x + dx) % w, (y + dy) % h) >> shift & 0xFF;
                max = Math.max(max, Math.abs(a - b));
            }
        }
        return max / 255.0;
    }

    private static String text(String path) throws IOException {
        try (InputStream in = HeatFieldTest.class.getResourceAsStream(ASSETS + path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
