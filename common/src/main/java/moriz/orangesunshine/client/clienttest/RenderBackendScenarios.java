package moriz.orangesunshine.client.clienttest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.client.clienttest.EffectScene.Variant;
import moriz.orangesunshine.client.effect.ClientEffects;
import moriz.orangesunshine.client.render.backend.RenderStats;
import moriz.orangesunshine.client.render.backend.r2.R2Backend;
import moriz.orangesunshine.client.render.backend.r2.R2Pipelines;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.test.PlaytestResults;
import net.minecraft.client.CameraType;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;
import org.joml.Matrix4f;

/**
 * The R2 backend scenarios of both loaders (Plan 4 Task 7): pipeline compile, zero GPU work while sober, the pass
 * budget, no black frame, window resize and resource reload while active, a broken shader override, the view
 * capture and the hand mask. Shots
 * go to {@code <outputDir>/render/<loader>/} and the results to {@code <outputDir>/render-<loader>/results.json}. A
 * failed check fails alone. Any other exception stops the suite as the failed check {@code run_completes}.
 */
public final class RenderBackendScenarios {
    static final double MIN_LUMINANCE = 0.05;
    static final int MIN_DISTINCT_COLOURS = 8;
    /** More sober ticks than the 200 after which the backend releases its targets. */
    static final int SOBER_TICKS = 220;
    static final int RESIZE_WIDTH = 640;
    static final int RESIZE_HEIGHT = 360;
    static final int RELOAD_TICKS = 600;
    /** Below this share of quarter-resolution pixels, the hand mask is empty (no hand drawn). */
    static final float EMPTY_HAND_SHARE = 0.01f;
    /** Above this share the readback saw the first-person hand (or held item), so the mask is not always empty. */
    static final float HAND_DRAWN_SHARE = 0.001f;
    /**
     * The least change of the frame that counts as visible symmetry. The idle arm sway of the player model alone
     * changed a third-person frame by up to 5e-4, and symmetry on a floor in view changes it by about 5e-3 or more.
     */
    static final double SYMMETRY_VISIBLE = 2e-3;
    /** The temporary folder pack of {@link #brokenShaderOverrideSwitchesOff}. Nothing ships it. */
    static final String BROKEN_PACK = "orangesunshine_test_broken_shader";
    static final String BROKEN_PACK_ID = "file/" + BROKEN_PACK;
    /** The {@code os_*} fragment shader the pack replaces with invalid GLSL. Only {@code R2Pipelines.BLUR} uses it. */
    static final String BROKEN_SHADER = "os_blur";

    private RenderBackendScenarios() {
    }

    /** Runs the scenarios and writes their {@code results.json}. Returns the finished results. */
    public static PlaytestResults run(ScenarioHost host) {
        PlaytestResults results = new PlaytestResults("render-" + host.loader(), Map.of());
        try {
            ScenarioSupport support = new ScenarioSupport(host, "render/" + host.loader());
            support.setUp(Variant.DAY);
            results.run("pipelinesCompile", () -> pipelinesCompile(support));
            results.run("soberFrameDoesNoGpuWork", () -> soberFrameDoesNoGpuWork(support));
            results.run("allEffectsWithinPassBudget", () -> allEffectsWithinPassBudget(support));
            results.run("noBlackFrame", () -> noBlackFrame(support));
            results.run("viewCapturedWhenDepthUsed", () -> viewCapturedWhenDepthUsed(support));
            results.run("resizeWhileActive", () -> resizeWhileActive(support));
            results.run("reloadWhileActive", () -> reloadWhileActive(support));
            results.run("brokenShaderOverrideSwitchesOff", () -> brokenShaderOverrideSwitchesOff(support));
            results.run("handMaskOnlyInFirstPerson", () -> handMaskOnlyInFirstPerson(support));
        } catch (RuntimeException | AssertionError e) {
            results.record("run_completes", List.of("the render scenarios stopped: " + e));
        } finally {
            try {
                host.onClient(client -> {
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                    return null;
                });
                EffectScene.tearDown(host);
            } catch (RuntimeException | AssertionError e) {
                results.record("tear_down", List.of("the scene was not removed: " + e));
            }
            results.finish();
        }
        return results;
    }

    /** The counters of the last finished frame, read on the client thread. */
    private record Stats(int passes, int lowResPasses, int uploads, int uploadBytes, int copies, boolean targetsAlive) {
        static Stats read(ScenarioHost host) {
            return host.onClient(client -> {
                RenderStats s = ClientEffects.backend().stats().lastFrame();
                return new Stats(s.passes, s.lowResPasses, s.uploads, s.uploadBytes, s.copies, s.targetsAlive);
            });
        }
    }

    private static int validCount(ScenarioHost host) {
        return host.onClient(client -> R2Pipelines.validCount());
    }

    static List<String> pipelinesCompile(ScenarioSupport support) {
        support.override(Map.of(Effects.COLOUR_TINTING, 1f));
        support.host().waitFrames(2);
        int valid = validCount(support.host());
        return valid == R2Pipelines.COUNT ? List.of() : List.of(valid + " of " + R2Pipelines.COUNT + " pipelines valid");
    }

    static List<String> soberFrameDoesNoGpuWork(ScenarioSupport support) {
        support.clearOverrides();
        ScenarioHost host = support.host();
        host.waitTicks(SOBER_TICKS);
        host.waitFrames(2);
        List<String> problems = new ArrayList<>();
        if (!host.onClient(client -> ClientEffects.frame().isSober())) {
            problems.add("the frame is not sober without overrides");
        }
        Stats s = Stats.read(host);
        if (s.passes + s.lowResPasses + s.uploads + s.copies != 0) {
            problems.add("a sober frame did GPU work: " + s);
        }
        if (s.targetsAlive) {
            problems.add("the targets are alive after " + SOBER_TICKS + " sober ticks");
        }
        return problems;
    }

    /** Every screen key at 1, the temporal ones too, so the plan holds F1, the L chain with L4, F2 and F3. */
    private static void overrideEveryScreenPass(ScenarioSupport support) {
        Map<EffectKey, Float> values = new HashMap<>();
        for (EffectKey key : Effects.all()) {
            EffectExpectations.Kind kind = EffectExpectations.kind(key);
            if (kind == EffectExpectations.Kind.SCREEN || kind == EffectExpectations.Kind.SCREEN_TEMPORAL) {
                values.put(key, 1f);
            }
        }
        support.override(values);
    }

    static List<String> allEffectsWithinPassBudget(ScenarioSupport support) {
        overrideEveryScreenPass(support);
        support.host().waitFrames(3);
        Stats s = Stats.read(support.host());
        OrangeSunshine.LOGGER.info("[playtest] render pass budget, every screen effect at 1: {}", s);
        List<String> problems = new ArrayList<>();
        if (s.passes < 1 || s.passes > 3) {
            problems.add("full-resolution passes " + s.passes + " not in 1 to 3: " + s);
        }
        if (s.lowResPasses < 1 || s.lowResPasses > 4) {
            problems.add("quarter-resolution passes " + s.lowResPasses + " not in 1 to 4: " + s);
        }
        if (s.uploads < 1 || !s.targetsAlive) {
            problems.add("no upload or no targets while drugged: " + s);
        }
        int planned = support.host().onClient(client -> ClientEffects.plan().fullResPasses());
        if (s.passes != planned) {
            problems.add("full-resolution passes " + s.passes + " != planned " + planned + ": " + s);
        }
        return problems;
    }

    static List<String> noBlackFrame(ScenarioSupport support) {
        support.overrideAllScreen(1f);
        Image img = support.shot("all");
        return visible("all", img);
    }

    private static List<String> visible(String name, Image img) {
        List<String> problems = new ArrayList<>();
        double luminance = ImageMetrics.meanLuminance(img);
        int colours = ImageMetrics.distinctColours(img, 64);
        if (luminance <= MIN_LUMINANCE) {
            problems.add(String.format(Locale.ROOT, "%s is black: mean luminance %.4f", name, luminance));
        }
        if (colours <= MIN_DISTINCT_COLOURS) {
            problems.add(name + " is flat: " + colours + " distinct colours");
        }
        return problems;
    }

    /**
     * With a depth term active, the view capture writes the frame's matrices every frame. The matrix is reset to the
     * identity after the override has settled (Task 7 review minor 2), so a capture that stopped after its first frames
     * fails too.
     */
    static List<String> viewCapturedWhenDepthUsed(ScenarioSupport support) {
        support.override(Map.of(Effects.VISUAL_DRIFTING, 1f));
        support.host().onClient(client -> ClientEffects.frame().invViewProj().identity());
        support.host().waitFrames(2);
        List<String> problems = new ArrayList<>();
        boolean identity = support.host().onClient(client -> ClientEffects.frame().invViewProj().equals(new Matrix4f()));
        float far = support.host().onClient(client -> ClientEffects.frame().farPlane());
        if (identity) {
            problems.add("invViewProj stayed the identity after a reset with a depth term active");
        }
        if (!(far > 0f)) {
            problems.add("far plane " + far);
        }
        return problems;
    }

    static List<String> resizeWhileActive(ScenarioSupport support) {
        ScenarioHost host = support.host();
        support.overrideAllScreen(1f);
        int[] previous = host.onClient(client -> new int[] {client.getWindow().getWidth(), client.getWindow().getHeight()});
        List<String> problems = new ArrayList<>();
        try {
            host.resizeWindow(RESIZE_WIDTH, RESIZE_HEIGHT);
            host.waitFrames(2);
            Image img = host.windowScreenshot(support.shotPathWithoutExtension("resized"));
            int targets = host.onClient(client -> ((R2Backend) ClientEffects.backend()).targets().width());
            if (img.width() != RESIZE_WIDTH) {
                problems.add("screenshot width " + img.width() + " != " + RESIZE_WIDTH);
            }
            if (targets != RESIZE_WIDTH) {
                problems.add("target width " + targets + " != " + RESIZE_WIDTH);
            }
            double luminance = ImageMetrics.meanLuminance(img);
            if (luminance <= MIN_LUMINANCE) {
                problems.add(String.format(Locale.ROOT, "resized frame is black: mean luminance %.4f", luminance));
            }
        } finally {
            host.resizeWindow(previous[0], previous[1]);
            host.waitFrames(2);
        }
        return problems;
    }

    static List<String> reloadWhileActive(ScenarioSupport support) {
        ScenarioHost host = support.host();
        support.overrideAllScreen(1f);
        List<String> problems = new ArrayList<>();
        reloadAndWait(host, "while active", problems);
        int valid = validCount(host);
        if (valid != R2Pipelines.COUNT) {
            problems.add(valid + " of " + R2Pipelines.COUNT + " pipelines valid after the reload");
        }
        double luminance = ImageMetrics.meanLuminance(support.shot("reloaded"));
        if (luminance <= MIN_LUMINANCE) {
            problems.add(String.format(Locale.ROOT, "frame after the reload is black: mean luminance %.4f", luminance));
        }
        return problems;
    }

    /**
     * A resource pack that overrides one {@code os_*} fragment shader with invalid GLSL (ruling P4-R12). The reload
     * completes without a rollback, one pipeline is invalid, and the backend switches off with an empty plan while a
     * screen override is active, so the frame stays the vanilla frame. Without the pack the next reload brings all
     * pipelines and the plan back. The pack is deselected and deleted in every case.
     */
    static List<String> brokenShaderOverrideSwitchesOff(ScenarioSupport support) {
        ScenarioHost host = support.host();
        Path dir = host.onClient(Minecraft::getResourcePackDirectory).resolve(BROKEN_PACK);
        List<String> problems = new ArrayList<>();
        try {
            writeBrokenPack(dir);
            boolean added = host.onClient(client -> {
                PackRepository repository = client.getResourcePackRepository();
                repository.reload();
                return repository.addPack(BROKEN_PACK_ID);
            });
            if (!added) {
                problems.add("the pack " + BROKEN_PACK_ID + " was not found or already selected");
                return problems;
            }
            overrideEveryScreenPass(support);
            reloadAndWait(host, "with the broken shader", problems);
            if (!host.onClient(client -> client.getResourcePackRepository().getSelectedIds().contains(BROKEN_PACK_ID))) {
                problems.add("the reload removed the broken pack: it failed and rolled the packs back");
            }
            int valid = validCount(host);
            if (valid != R2Pipelines.COUNT - 1) {
                problems.add(valid + " of " + R2Pipelines.COUNT + " pipelines valid with the broken shader, expected "
                        + (R2Pipelines.COUNT - 1));
            }
            if (!host.onClient(client -> ClientEffects.plan().isEmpty())) {
                problems.add("the plan is not empty (mode not OFF) with an invalid pipeline");
            }
            problems.addAll(visible("broken_shader", support.shot("broken_shader")));
        } finally {
            host.onClient(client -> client.getResourcePackRepository().removePack(BROKEN_PACK_ID));
            deleteTree(dir);
            reloadAndWait(host, "after the broken pack was removed", problems);
        }
        int valid = validCount(host);
        if (valid != R2Pipelines.COUNT) {
            problems.add(valid + " of " + R2Pipelines.COUNT + " pipelines valid after the broken pack was removed");
        }
        overrideEveryScreenPass(support);
        host.waitFrames(3);
        if (host.onClient(client -> ClientEffects.plan().isEmpty())) {
            problems.add("the plan is still empty after the broken pack was removed");
        }
        return problems;
    }

    /**
     * Reloads the resource packs and waits for the future and then for the loading overlay to fade out: the future
     * completes while {@code LoadingOverlay} still covers the frame, so a shot before that sees only the overlay.
     */
    private static void reloadAndWait(ScenarioHost host, String when, List<String> problems) {
        CompletableFuture<Void> reload = host.onClient(Minecraft::reloadResourcePacks);
        host.waitUntil(reload::isDone, RELOAD_TICKS);
        host.waitUntil(() -> host.onClient(client -> client.getOverlay() == null), RELOAD_TICKS);
        host.waitFrames(5);
        if (reload.isCompletedExceptionally()) {
            problems.add("the reload " + when + " failed: " + reload);
        }
    }

    /** A folder pack for this game version with one {@code os_*} fragment shader that does not compile. */
    private static void writeBrokenPack(Path dir) {
        int format = SharedConstants.RESOURCE_PACK_FORMAT_MAJOR;
        String meta = "{\"pack\": {\"description\": \"Orange Sunshine test: broken " + BROKEN_SHADER
                + "\", \"min_format\": " + format + ", \"max_format\": " + format + "}}\n";
        String glsl = "#version 330\n\nthis is not GLSL;\n";
        try {
            deleteTree(dir);
            Path shader = dir.resolve("assets/" + OrangeSunshine.MOD_ID + "/shaders/post/" + BROKEN_SHADER + ".fsh");
            Files.createDirectories(shader.getParent());
            Files.writeString(dir.resolve("pack.mcmeta"), meta, StandardCharsets.UTF_8);
            Files.writeString(shader, glsl, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void deleteTree(Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The main depth at post time holds only the hand, also in third person and with a detached camera, or every
     * surface term would switch off there (library section 4.2). Symmetry must show in each camera type.
     */
    static List<String> handMaskOnlyInFirstPerson(ScenarioSupport support) {
        ScenarioHost host = support.host();
        support.setUp(Variant.SURFACES);
        List<String> problems = new ArrayList<>();
        try {
            for (CameraType c : CameraType.values()) {
                host.onClient(client -> {
                    client.options.setCameraType(c);
                    return null;
                });
                // The front camera looks back along the view, so the player looks up to keep the floor in its frame.
                EffectScene.look(host, 0f, c == CameraType.THIRD_PERSON_FRONT ? -45f : 45f);
                Image sober = soberShot(support, c);
                support.override(Map.of(Effects.SYMMETRICAL_TEXTURE_REPETITION, 1f));
                host.waitFrames(3);
                float share = handMaskShare(host);
                OrangeSunshine.LOGGER.info("[playtest] hand mask share {}: {}", c.name(), share);
                if (c == CameraType.FIRST_PERSON) {
                    // Positive control: the scene hides the GUI and with it the hand, so show the hand once.
                    float shown = handShareWithGuiShown(host);
                    OrangeSunshine.LOGGER.info("[playtest] hand mask share FIRST_PERSON with the hand drawn: {}", shown);
                    if (!(shown > HAND_DRAWN_SHARE)) {
                        problems.add(String.format(Locale.ROOT, "first person with the hand drawn: share %.4f <= %.3f",
                                shown, HAND_DRAWN_SHARE));
                    }
                }
                if (c != CameraType.FIRST_PERSON && !(share < EMPTY_HAND_SHARE)) {
                    problems.add(String.format(Locale.ROOT, "%s: hand mask share %.4f >= %.2f", c.name(), share, EMPTY_HAND_SHARE));
                }
                double mse = ImageMetrics.mse(support.shot("sym_" + c.name().toLowerCase(Locale.ROOT)), sober);
                if (!(mse > SYMMETRY_VISIBLE)) {
                    problems.add(String.format(Locale.ROOT, "%s: symmetry not visible, mse %.3g", c.name(), mse));
                }
            }
        } finally {
            host.onClient(client -> {
                client.options.setCameraType(CameraType.FIRST_PERSON);
                return null;
            });
            support.setUp(Variant.DAY);
        }
        return problems;
    }

    private static float handShareWithGuiShown(ScenarioHost host) {
        boolean hidden = host.onClient(client -> client.options.hideGui);
        try {
            host.onClient(client -> {
                client.options.hideGui = false;
                return null;
            });
            host.waitFrames(3);
            return handMaskShare(host);
        } finally {
            host.onClient(client -> {
                client.options.hideGui = hidden;
                return null;
            });
        }
    }

    private static Image soberShot(ScenarioSupport support, CameraType c) {
        support.clearOverrides();
        return support.shot("sober_" + c.name().toLowerCase(Locale.ROOT));
    }

    /** Reads the hand mask of the next post hook back ({@link R2Debug}) and returns its quarter-resolution share. */
    static float handMaskShare(ScenarioHost host) {
        if (!R2Debug.enabled()) {
            throw new IllegalStateException("the hand mask readback needs -D" + R2Debug.PROPERTY + "=true");
        }
        host.onClient(client -> {
            R2Debug.requestReadback();
            return null;
        });
        host.waitUntil(() -> host.onClient(client -> R2Debug.readbackDone()), 200);
        return host.onClient(client -> R2Debug.handMaskShare());
    }
}
