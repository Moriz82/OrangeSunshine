package moriz.orangesunshine.client.clienttest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.mojang.blaze3d.platform.NativeImage;

/**
 * An image as packed ARGB pixels, row by row from the top left (Plan 4 Task 6). The record does not copy
 * {@code argb}. {@link #read} and {@link #write} use {@link NativeImage}, so they need the client's native
 * libraries. Test code only: the release jar leaves this package out.
 */
public record Image(int width, int height, int[] argb) {
    public Image {
        if (width <= 0 || height <= 0 || argb.length != width * height) {
            throw new IllegalArgumentException("image " + width + " x " + height + " with " + argb.length + " pixels");
        }
    }

    public int pixel(int x, int y) {
        return argb[y * width + x];
    }

    /** A copy of {@code image}'s pixels. The caller still owns and closes {@code image}. */
    public static Image of(NativeImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                px[y * w + x] = image.getPixel(x, y) | 0xFF000000;
            }
        }
        return new Image(w, h, px);
    }

    /** Reads a PNG. STB converts any channel layout to RGBA. */
    public static Image read(Path file) {
        try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(NativeImage.Format.RGBA, in)) {
            return of(image);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + file, e);
        }
    }

    /** Writes this image as an opaque PNG and creates the parent folders. */
    public void write(Path file) {
        try (NativeImage image = new NativeImage(width, height, false)) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    image.setPixel(x, y, argb[y * width + x] | 0xFF000000);
                }
            }
            Files.createDirectories(file.toAbsolutePath().getParent());
            image.writeToFile(file);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + file, e);
        }
    }
}
