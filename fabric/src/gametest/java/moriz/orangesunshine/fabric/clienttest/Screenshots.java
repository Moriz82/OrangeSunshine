package moriz.orangesunshine.fabric.clienttest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.NativeImage;

import moriz.orangesunshine.OrangeSunshine;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.util.ARGB;

/**
 * Screenshots as evidence (Plan 1b: no golden images until the art is final) and the two image
 * checks the playtests make on them.
 */
final class Screenshots {
    /** A screenshot with a mean luminance at or below this is black (Plan 1b Task 4). */
    static final double MIN_LUMINANCE = 0.05;
    /**
     * The missing texture is a magenta (#F800F8) and black checkerboard. Shading scales both
     * channels alike and keeps green at 0, so a pixel with no green, equal red and blue, and
     * some red belongs to it. A shot fails when more than this share of its pixels do. Drawn
     * magenta art has green in it.
     */
    static final double MAX_MISSING_TEXTURE_SHARE = 0.0005;

    private Screenshots() {
    }

    /** Takes a screenshot {@code <dir>/<name>.png} and returns its measurements. */
    static Shot take(ClientGameTestContext context, Path dir, String name) {
        Path file = context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
        Shot shot = measure(file);
        OrangeSunshine.LOGGER.info("[playtest] screenshot {}: luminance {}, missing-texture pixels {}", file,
                String.format(Locale.ROOT, "%.3f", shot.luminance()), String.format(Locale.ROOT, "%.5f", shot.missingTextureShare()));
        return shot;
    }

    static Shot measure(Path file) {
        try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
            double luminance = 0;
            long missing = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int argb = image.getPixel(x, y);
                    int red = ARGB.red(argb);
                    int green = ARGB.green(argb);
                    int blue = ARGB.blue(argb);
                    // Rec. 709 luma of the stored (gamma-encoded) values.
                    luminance += (0.2126 * red + 0.7152 * green + 0.0722 * blue) / 255.0;
                    if (green <= 3 && red >= 64 && Math.abs(red - blue) <= 6) {
                        missing++;
                    }
                }
            }
            double pixels = (double) image.getWidth() * image.getHeight();
            return new Shot(file, luminance / pixels, missing / pixels);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read screenshot " + file, e);
        }
    }

    /** One screenshot: mean luminance from 0 to 1 and the share of missing-texture pixels. */
    record Shot(Path file, double luminance, double missingTextureShare) {
        /** The shot is not black. */
        List<String> luminanceProblems() {
            List<String> problems = new ArrayList<>();
            if (luminance <= MIN_LUMINANCE) {
                problems.add(String.format(Locale.ROOT, "screenshot is black: mean luminance %.4f <= %.2f (%s)", luminance, MIN_LUMINANCE, file));
            }
            return problems;
        }

        /** The shot is not black and shows no magenta-black missing texture. */
        List<String> artProblems() {
            List<String> problems = new ArrayList<>(luminanceProblems());
            if (missingTextureShare > MAX_MISSING_TEXTURE_SHARE) {
                problems.add(String.format(Locale.ROOT, "missing texture (magenta-black) on %.2f%% of the screenshot (%s)", missingTextureShare * 100, file));
            }
            return problems;
        }
    }
}
