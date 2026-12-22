package moriz.orangesunshine.client.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.test.PlaytestResults;

/**
 * Ruling P4-R25: the depth and surface terms move the world alone, whatever the player holds, does or points at. The
 * checks compare frames of one scene at one shader time in which only the hand (B2) or only the block outline (B1)
 * differs. The frames are read back after the screen passes and before the GUI, at the window size. Test code only.
 */
public final class WarpIndependenceScenarios {
    /** The largest mean squared difference of the world between two states of the hand. */
    static final double MAX_WORLD_MSE = 1e-6;
    /** Positive control: the effect changes the world by at least this mse. */
    static final double MIN_EFFECT = 1e-3;
    /** The border around the hand that is not compared, in pixels. */
    static final int HAND_BORDER = 2;
    /** Both terms are fixed at 4 s, where the parallax of depth perception has its peak. */
    static final float TIME = 4f;
    /** The lens of {@code perspective_distortions} at 1 ({@code WarpModules}), which moves the hand on the screen. */
    static final float PERSPECTIVE_LENS = 0.15f;
    /** How far from the outline lines a picture may change, in pixels. */
    static final int LINE_BORDER = 4;
    /** A channel difference (of 255) that counts as a change, above the rounding of the 8-bit targets. */
    static final int CHANGED = 2;
    /**
     * The outline widens the block in the depth buffer by 1 to 2 pixels, so the picture beside the block may shift by a part
     * of a pixel. A pixel counts as moved when its colour is not among the 3 x 3 pixels around it in the other picture, in
     * both directions. This share of the outline pixels may do so away from the lines.
     */
    static final double MAX_MOVED_SHARE = 0.03;
    /** Positive control: the outline covers at least this many pixels. */
    static final int MIN_LINE_PIXELS = 300;

    /** A frame after the screen passes and its hand pixels. */
    private record Frame(Image image, boolean[] hand) {
    }

    /** A state of the hand: drawn or not, its swing progress and the item in it. */
    private enum Hand {
        NONE(false, 0f, "air"),
        REST(true, 0f, "air"),
        SWING(true, 0.5f, "air"),
        BLOCK(true, 0f, "crafting_table"),
        BLOCK_SWING(true, 0.5f, "crafting_table");

        final boolean shown;
        final float swing;
        final String item;

        Hand(boolean shown, float swing, String item) {
            this.shown = shown;
            this.swing = swing;
            this.item = item;
        }
    }

    private WarpIndependenceScenarios() {
    }

    public static void run(PlaytestResults results, ScenarioSupport support) {
        results.run("worldDoesNotDependOnTheHand", () -> hand(support, false));
        results.run("worldDoesNotDependOnTheHandFabulous", () -> hand(support, true));
        results.run("blockOutlineDoesNotChangeTheWarp", () -> outline(support));
    }

    /**
     * Review B2 and M7: perspective and depth perception at 1 without a hand, with the hand at rest and in a swing, and
     * with a block in it. Each picture must equal the one without a hand outside the hand. A wall of stained glass
     * stands behind the hand. Fabulous graphics draw it into its own target first, so that run also proves that the
     * scene is complete when the backend copies it. The pool is filled, because water moves while the ticks are frozen.
     */
    static List<String> hand(ScenarioSupport support, boolean fabulous) {
        List<String> problems = new ArrayList<>();
        ScenarioHost host = support.host();
        String prefix = fabulous ? "independent_fabulous_" : "independent_";
        support.setUp(Variant.DAY);
        support.fixShaderTime(TIME);
        try {
            host.command("fill -1 4 9 1 4 11 minecraft:bricks");
            host.command("fill -3 5 4 -3 6 4 minecraft:stone_bricks");
            host.command("fill -2 5 4 -1 6 4 minecraft:light_blue_stained_glass");
            setFabulous(host, fabulous);
            support.clearOverrides();
            Image sober = capture(support, Hand.NONE, prefix + "sober").image();
            for (EffectKey key : List.of(Effects.PERSPECTIVE_DISTORTIONS, Effects.DEPTH_PERCEPTION_DISTORTIONS)) {
                support.override(Map.of(key, 1f));
                String name = prefix + key.id().getPath().replace("visual/", "") + "_";
                Image alone = capture(support, Hand.NONE, name + "none").image();
                double effect = ImageMetrics.mse(alone, sober);
                if (!(effect >= MIN_EFFECT)) {
                    problems.add(String.format(Locale.ROOT, "%s: the effect does not show: mse %.3g", name, effect));
                }
                float lens = key == Effects.PERSPECTIVE_DISTORTIONS ? PERSPECTIVE_LENS : 0f;
                for (Hand hand : Hand.values()) {
                    Frame frame = capture(support, hand, name + hand.name().toLowerCase(Locale.ROOT)
                            + (hand == Hand.NONE ? "_again" : ""));
                    int w = frame.image().width();
                    int h = frame.image().height();
                    boolean[] shown = throughLens(frame.hand(), w, h, lens);
                    int covered = count(shown);
                    boolean[] world = WorldAnchorScenarios.dilate(shown, w, h, HAND_BORDER);
                    for (int i = 0; i < world.length; i++) {
                        world[i] = !world[i];
                    }
                    double mse = ImageMetrics.maskedMse(frame.image(), alone, world);
                    int changed = 0;
                    for (int i = 0; i < world.length; i++) {
                        changed += world[i] && differs(frame.image().argb()[i], alone.argb()[i], CHANGED) ? 1 : 0;
                    }
                    OrangeSunshine.LOGGER.info("[playtest] {}{}: hand pixels {}, world mse {} against no hand, {} pixels changed",
                            name, hand, covered, mse, changed);
                    if (hand.shown == (covered <= WorldAnchorScenarios.MIN_HAND_PIXELS)) {
                        problems.add(name + hand + ": the hand covers " + covered + " pixels");
                    }
                    if (!(mse <= MAX_WORLD_MSE)) {
                        problems.add(String.format(Locale.ROOT, "%s%s: the world depends on the hand: mse %.3g > %.0e, %d pixels",
                                name, hand, mse, MAX_WORLD_MSE, changed));
                    }
                }
            }
        } finally {
            ScenePins.swing = Float.NaN;
            hold(host, Hand.NONE);
            setFabulous(host, false);
            support.fixShaderTime(Float.NaN);
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    /**
     * Review B1: drifting and alteration with the vanilla outline of the block under the crosshair and without it, on a
     * floor and on a free-standing block. The lines move with the surface, so a third frame shows where they belong:
     * it has the outline in its colour and not in the depth that the warp reads.
     */
    static List<String> outline(ScenarioSupport support) {
        List<String> problems = new ArrayList<>();
        ScenarioHost host = support.host();
        try {
            support.setUp(Variant.SURFACES);
            support.fixShaderTime(EffectScreenshotScenarios.SHOT_TIME);
            outlinePose(support, "floor", problems);
            support.setUp(Variant.DAY);
            host.command("fill -1 4 9 1 4 11 minecraft:bricks");
            host.command("setblock 0 5 3 minecraft:stone_bricks");
            EffectScene.look(host, 0f, 25f);
            host.waitUntil(() -> host.onClient(client -> client.levelRenderer.hasRenderedAllSections()), 200);
            outlinePose(support, "block", problems);
        } finally {
            ScenePins.keepDepth = false;
            showOutline(host, true);
            hold(host, Hand.NONE);
            support.fixShaderTime(Float.NaN);
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    private static void outlinePose(ScenarioSupport support, String pose, List<String> problems) {
        ScenarioHost host = support.host();
        record Case(EffectKey key, float intensity) {
        }
        for (Case c : List.of(new Case(Effects.VISUAL_DRIFTING, 0.5f), new Case(Effects.VISUAL_DRIFTING, 1f),
                new Case(Effects.OBJECT_ALTERATION, 1f))) {
            support.override(Map.of(c.key(), c.intensity()));
            String name = "block_outline_" + pose + "_" + c.key().id().getPath().replace("visual/", "") + "_"
                    + ScenarioSupport.format(c.intensity()) + "_";
            showOutline(host, false);
            Image without = capture(support, Hand.REST, name + "without").image();
            ScenePins.keepDepth = true;
            showOutline(host, true);
            Image lines = capture(support, Hand.REST, name + "colour_only").image();
            ScenePins.keepDepth = false;
            Image with = capture(support, Hand.REST, name + "with").image();
            int w = without.width();
            boolean[] line = changed(lines, without);
            boolean[] near = WorldAnchorScenarios.dilate(line, w, without.height(), LINE_BORDER);
            boolean[] changed = changed(with, without);
            int outside = 0;
            int moved = 0;
            for (int i = 0; i < changed.length; i++) {
                if (changed[i] && !near[i]) {
                    outside++;
                    moved += movedAt(with, without, i) && movedAt(without, with, i) ? 1 : 0;
                }
            }
            int linePixels = count(line);
            OrangeSunshine.LOGGER.info("[playtest] {}: outline pixels {}, pixels changed by the outline {}, of them {} away from its lines, {} moved more than a pixel",
                    name, linePixels, count(changed), outside, moved);
            if (linePixels < MIN_LINE_PIXELS) {
                problems.add(name + ": the outline covers only " + linePixels + " pixels");
            }
            if (moved > MAX_MOVED_SHARE * linePixels) {
                problems.add(name + ": the outline moves " + moved + " pixels away from its " + linePixels + " line pixels");
            }
        }
    }

    /** Brings the hand into {@code hand}'s state and reads back one frame, saved as {@code name}. */
    private static Frame capture(ScenarioSupport support, Hand hand, String name) {
        ScenarioHost host = support.host();
        hold(host, hand);
        ScenePins.swing = hand.swing;
        host.waitFrames(3);
        Image[] image = new Image[1];
        host.onClient(client -> {
            R2Debug.requestReadback();
            R2Debug.startRecording(new R2Debug.FrameRecorder() {
                @Override
                public boolean beforeFrame(int step, float frameSeconds) {
                    return step == 0;
                }

                @Override
                public void onFrame(int step, Image frame) {
                    image[0] = frame;
                }
            });
            return null;
        });
        host.waitUntil(() -> host.onClient(client -> R2Debug.recordingDone() && R2Debug.readbackDone()), 200);
        return host.onClient(client -> {
            Image shot = image[0];
            shot.write(host.outputDir().resolve(support.shotPath(name)));
            return new Frame(shot, WorldAnchorScenarios.resample(R2Debug.handMask(), R2Debug.maskWidth(), R2Debug.maskHeight(),
                    shot.width(), shot.height()));
        });
    }

    /** Shows or hides the hand (with the GUI) and puts the item in it. A new item needs some ticks to come up. */
    private static void hold(ScenarioHost host, Hand hand) {
        String item = host.onClient(client -> {
            client.options.hideGui = !hand.shown;
            return client.player.getMainHandItem().getItem().toString();
        });
        if (!item.equals("minecraft:" + hand.item)) {
            host.command("item replace entity @s weapon.mainhand with minecraft:" + hand.item);
            host.waitTicks(40);
        }
    }

    private static void showOutline(ScenarioHost host, boolean shown) {
        host.onClient(client -> {
            client.gameRenderer.setRenderBlockOutline(shown);
            return null;
        });
    }

    /** Fabulous graphics: translucent blocks, particles and weather go through their own targets. */
    private static void setFabulous(ScenarioHost host, boolean fabulous) {
        host.onClient(client -> {
            client.options.improvedTransparency().set(fabulous);
            return null;
        });
        host.waitTicks(5);
        host.waitUntil(() -> host.onClient(client -> client.levelRenderer.hasRenderedAllSections()), 400);
        host.waitTicks(5);
    }

    /** The mask as {@code fx_lens} shows it: each pixel takes the mask at its source. */
    private static boolean[] throughLens(boolean[] mask, int w, int h, float lens) {
        double aspect = w / (double) h;
        boolean[] out = new boolean[mask.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double dx = ((x + 0.5) / w - 0.5) * aspect;
                double dy = (y + 0.5) / h - 0.5;
                double k = 1 - lens * (dx * dx + dy * dy) / (0.25 * (aspect * aspect + 1));
                int sx = Math.clamp((int) Math.floor((dx * k / aspect + 0.5) * w), 0, w - 1);
                int sy = Math.clamp((int) Math.floor((dy * k + 0.5) * h), 0, h - 1);
                out[y * w + x] = mask[sy * w + sx];
            }
        }
        return out;
    }

    private static boolean[] changed(Image a, Image b) {
        boolean[] out = new boolean[a.argb().length];
        for (int i = 0; i < out.length; i++) {
            out[i] = differs(a.argb()[i], b.argb()[i], CHANGED);
        }
        return out;
    }

    /** True when a channel of {@code a} at pixel {@code i} lies outside the range of the 3 x 3 pixels of {@code b} there. */
    private static boolean movedAt(Image a, Image b, int i) {
        int w = a.width();
        for (int shift = 0; shift <= 16; shift += 8) {
            int low = 255;
            int high = 0;
            for (int y = Math.max(0, i / w - 1); y <= Math.min(a.height() - 1, i / w + 1); y++) {
                for (int x = Math.max(0, i % w - 1); x <= Math.min(w - 1, i % w + 1); x++) {
                    int c = b.argb()[y * w + x] >> shift & 0xFF;
                    low = Math.min(low, c);
                    high = Math.max(high, c);
                }
            }
            int c = a.argb()[i] >> shift & 0xFF;
            if (c < low - CHANGED || c > high + CHANGED) {
                return true;
            }
        }
        return false;
    }

    private static boolean differs(int p, int q, int limit) {
        return Math.abs((p >> 16 & 0xFF) - (q >> 16 & 0xFF)) > limit || Math.abs((p >> 8 & 0xFF) - (q >> 8 & 0xFF)) > limit
                || Math.abs((p & 0xFF) - (q & 0xFF)) > limit;
    }

    private static int count(boolean[] mask) {
        int n = 0;
        for (boolean m : mask) {
            n += m ? 1 : 0;
        }
        return n;
    }
}
