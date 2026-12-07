package moriz.orangesunshine.client.clienttest;

import java.nio.file.Path;

/**
 * A side-by-side sheet of the game at intensity 0.5, the game at 1.0 and the reference frame (Plan 4 Task 6), for
 * the controller and the owner to compare by eye.
 */
public final class ReferenceSheet {
    /** The 4 px separator colour between panels. */
    public static final int SEPARATOR = 0xFF202020;
    public static final int GAP = 4;

    private ReferenceSheet() {
    }

    /** The three panels scaled to {@code height} (aspect kept), left to right, with a {@value #GAP} px dark separator. */
    public static Image compose(Image game05, Image game10, Image reference, int height) {
        Image[] panels = {scale(game05, height), scale(game10, height), scale(reference, height)};
        int width = panels[0].width() + panels[1].width() + panels[2].width() + 2 * GAP;
        int[] px = new int[width * height];
        java.util.Arrays.fill(px, SEPARATOR);
        int x0 = 0;
        for (Image panel : panels) {
            for (int y = 0; y < height; y++) {
                System.arraycopy(panel.argb(), y * panel.width(), px, y * width + x0, panel.width());
            }
            x0 += panel.width() + GAP;
        }
        return new Image(width, height, px);
    }

    public static void write(Image sheet, Path file) {
        sheet.write(file);
    }

    /** Box-filter scale to {@code height}: each output pixel averages the source pixels it covers (at least one). */
    static Image scale(Image src, int height) {
        int width = Math.max(1, Math.round((float) src.width() * height / src.height()));
        if (width == src.width() && height == src.height()) {
            return src;
        }
        int[] px = new int[width * height];
        double sx = (double) src.width() / width;
        double sy = (double) src.height() / height;
        for (int y = 0; y < height; y++) {
            int y0 = (int) Math.floor(y * sy);
            int y1 = Math.max(y0 + 1, Math.min(src.height(), (int) Math.ceil((y + 1) * sy)));
            for (int x = 0; x < width; x++) {
                int x0 = (int) Math.floor(x * sx);
                int x1 = Math.max(x0 + 1, Math.min(src.width(), (int) Math.ceil((x + 1) * sx)));
                long r = 0;
                long g = 0;
                long b = 0;
                for (int yy = y0; yy < y1; yy++) {
                    for (int xx = x0; xx < x1; xx++) {
                        int p = src.argb()[yy * src.width() + xx];
                        r += p >> 16 & 0xFF;
                        g += p >> 8 & 0xFF;
                        b += p & 0xFF;
                    }
                }
                int n = (y1 - y0) * (x1 - x0);
                px[y * width + x] = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
            }
        }
        return new Image(width, height, px);
    }
}
