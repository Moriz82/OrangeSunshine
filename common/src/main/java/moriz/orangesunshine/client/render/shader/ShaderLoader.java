package moriz.orangesunshine.client.render.shader;

import java.io.IOException;
import java.util.*;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.entity.drug.Drug;
import moriz.orangesunshine.entity.drug.DrugType;
import moriz.orangesunshine.platform.Services;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import moriz.orangesunshine.client.PSClientConfig;
import moriz.orangesunshine.client.render.DrugRenderer;
import moriz.orangesunshine.client.render.GLStateProxy;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import static moriz.orangesunshine.client.render.shader.UniformBinding.UboField;
import static moriz.orangesunshine.client.render.shader.UniformBinding.UboFieldType.FLOAT;
import static moriz.orangesunshine.client.render.shader.UniformBinding.UboFieldType.VEC2;
import static moriz.orangesunshine.client.render.shader.UniformBinding.UboFieldType.VEC4;

/**
 * Loads the post-effect shaders. The list of shaders is plain data. {@link #register()} adds
 * {@link #POST_EFFECTS} as a client reload listener under {@link #ID}.
 */
public class ShaderLoader implements ResourceManagerReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final ShaderLoader POST_EFFECTS = new ShaderLoader(DrugRenderer.INSTANCE.getPostEffects())
            .addShader("heat_distortion", UniformBinding.start()
                    .program("heat_distortion", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        float strength = DrugRenderer.INSTANCE.getEnvironmentalEffects().getHeatDistortion();

                        if (strength <= 0 || !PSClientConfig.getConfig().visual.doHeatDistortion) {
                            return;
                        }

                        setter.set("PixelSize", 1F / screenWidth, 1F / screenHeight);
                        setter.set("Strength", strength);
                        setter.set("Ticks", ShaderContext.ticks() * 0.15f);
                        pass.run();
                    })
                    .ubo("heat_distortion", "HeatDistortionConfig", List.of(
                            new UboField("PixelSize", VEC2),
                            new UboField("Strength", FLOAT),
                            new UboField("Ticks", FLOAT))))
            .addShader("underwater_distortion", UniformBinding.start()
                    .program("heat_distortion", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        if (PSClientConfig.getConfig().visual.debugDisableUnderwaterDistortion) {
                            return;
                        }
                        float strength = DrugRenderer.INSTANCE.getEnvironmentalEffects().getWaterDistortion();
                        float peyote = ShaderContext.drug(DrugType.PEYOTE) + ShaderContext.drug(DrugType.LSD);

                        if (peyote <= 0 && (strength <= 0 || !PSClientConfig.getConfig().visual.doWaterDistortion)) {
                            return;
                        }

                        strength = Math.max(peyote * 0.01073F, strength);
                        setter.set("PixelSize", 1F / screenWidth, 1F / screenHeight);
                        setter.set("Strength", strength);
                        setter.set("Ticks", ShaderContext.ticks() * 0.03f);
                        pass.run();
                    })
                    .ubo("heat_distortion", "HeatDistortionConfig", List.of(
                            new UboField("PixelSize", VEC2),
                            new UboField("Strength", FLOAT),
                            new UboField("Ticks", FLOAT))))
            .addShader("simple_effects", UniformBinding.start()
                    .program("simple_effects", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        var h = ShaderContext.hallucinations();
                        if (setter.setIfNonZero("QuickColorRotation", h.getQuickColorRotation(tickDelta))
                         | setter.setIfNonZero("SlowColorRotation", h.getSlowColorRotation(tickDelta))
                         | setter.setIfNonZero("Desaturation", h.getDesaturation(tickDelta))
                         | setter.setIfNonZero("ColorIntensification", h.getColorIntensification(tickDelta))
                         | setter.setIfNonZero("Inversion", ShaderContext.modifier(Drug.INVERSION_HALLUCINATION_STRENGTH))) {
                            setter.set("Ticks", ShaderContext.ticks());
                            pass.run();
                        }
                    })
                    .ubo("simple_effects", "SimpleEffectsConfig", List.of(
                            new UboField("Ticks", FLOAT),
                            new UboField("SlowColorRotation", FLOAT),
                            new UboField("QuickColorRotation", FLOAT),
                            new UboField("ColorIntensification", FLOAT),
                            new UboField("Desaturation", FLOAT),
                            new UboField("Inversion", FLOAT)))
                    .program("simple_effects_depth", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        if (PSClientConfig.getConfig().visual.debugDisableSimpleEffectsDepth) {
                            return;
                        }
                        var h = ShaderContext.hallucinations();
                        float[] worldColorization = h.getContrastColorization(tickDelta);
                        float lsd = ShaderContext.drug(DrugType.LSD);
                        float contrastAlpha = Mth.clamp(worldColorization[3], 0, 1);
                        if (lsd > 0) {
                            // 1.16.5 did not apply a strong full-screen color tint for LSD;
                            // keep contrast colorization subtle so it doesn't black/red-breathe.
                            contrastAlpha *= Mth.clamp(1.0F - lsd * 0.85F, 0.08F, 0.35F);
                        }
                        worldColorization = new float[] {
                                Mth.clamp(worldColorization[0], 0, 1),
                                Mth.clamp(worldColorization[1], 0, 1),
                                Mth.clamp(worldColorization[2], 0, 1),
                                contrastAlpha
                        };
                        if (h.getQuickColorRotation(tickDelta) > 0
                         | h.getSlowColorRotation(tickDelta) > 0
                         | h.getDesaturation(tickDelta) > 0
                         | h.getColorIntensification(tickDelta) > 0
                         | ShaderContext.modifier(Drug.INVERSION_HALLUCINATION_STRENGTH) > 0
                         | worldColorization[3] > 0) {
                            setter.set("Ticks", ShaderContext.ticks());
                            setter.set("ColorSafeMode", GLStateProxy.isColorSafeMode() ? 1 : 0);
                            setter.set("WorldColorization", worldColorization);
                            pass.run();
                        }
                    })
                    .ubo("simple_effects_depth", "SimpleEffectsDepthConfig", List.of(
                            new UboField("Ticks", FLOAT),
                            new UboField("ColorSafeMode", FLOAT),
                            new UboField("WorldColorization", VEC4))))
            .addShader("ps_blur", UniformBinding.start()
                    .program("ps_blur", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        float menuBlur = DrugRenderer.INSTANCE.getMenuBlur() + Math.max(0, ShaderContext.drug(DrugType.SLEEP_DEPRIVATION) - 0.7F) * ShaderContext.tickDelta() * 15;
                        float vBlur = ShaderContext.drug(DrugType.POWER) + menuBlur;
                        float hBlur = menuBlur + (
                              ShaderContext.drug(DrugType.BATH_SALTS) * 6F
                            + ShaderContext.drug(DrugType.BATH_SALTS) * (ShaderContext.ticks() % 5)
                        );

                        if (vBlur <= 0 && hBlur <= 0) {
                            return;
                        }

                        setter.set("PixelSize", 1F / screenWidth, 1F / screenHeight);
                        setter.set("HBlur", hBlur);
                        setter.set("VBlur", vBlur);
                        setter.set("Repeats", Mth.ceil(Math.max(hBlur, vBlur)));
                        pass.run();
                    })
                    .ubo("ps_blur", "PsBlurConfig", List.of(
                            new UboField("PixelSize", VEC2),
                            new UboField("HBlur", FLOAT),
                            new UboField("VBlur", FLOAT),
                            new UboField("Repeats", FLOAT),
                            new UboField("_pad0", FLOAT),
                            new UboField("_pad1", FLOAT),
                            new UboField("_pad2", FLOAT))))
            .addShader("depth_of_field", UniformBinding.start()
                    .program("depth_of_field", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        var config = PSClientConfig.getConfig().visual;

                        if ((config.dofFocalBlurFar <= 0 && config.dofFocalBlurNear <= 0)
                         || (config.dofFocalPointNear <= 0 && config.dofFocalPointFar >= ShaderContext.viewDistace())) {
                            return;
                        }

                        float zNear = 0.05f;
                        float zFar = ShaderContext.viewDistace();

                        setter.set("PixelSize", 1F / screenWidth, 1F / screenHeight);
                        setter.set("Vertical", 0);
                        setter.set("FocalPointNear", config.dofFocalPointNear);
                        setter.set("FocalPointFar", config.dofFocalPointFar);
                        setter.set("FocalBlurNear", config.dofFocalBlurNear);
                        setter.set("FocalBlurFar", config.dofFocalBlurFar);
                        setter.set("DepthRange", zNear, zFar);
                        pass.run();
                    })
                    .ubo("depth_of_field", "DepthOfFieldConfig", List.of(
                            new UboField("PixelSize", VEC2),
                            new UboField("Vertical", FLOAT),
                            new UboField("FocalPointNear", FLOAT),
                            new UboField("FocalPointFar", FLOAT),
                            new UboField("FocalBlurNear", FLOAT),
                            new UboField("FocalBlurFar", FLOAT),
                            new UboField("DepthRange", VEC2))))
            .addShader("double_vision", UniformBinding.start()
                    .program("double_vision", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        float doubleVision = ShaderContext.modifier(Drug.DOUBLE_VISION);
                        if (doubleVision <= 0) {
                            return;
                        }
                        float tick = ShaderContext.ticks();
                        setter.set("TotalAlpha", Mth.clamp(doubleVision, 0, 1));
                        setter.set("Distance", (float) Math.sin(tick / 40F) * 0.01F * doubleVision);
                        setter.set("Stretch", 1F + doubleVision * 0.1F);
                        pass.run();
                    })
                    .ubo("double_vision", "DoubleVisionConfig", List.of(
                            new UboField("TotalAlpha", FLOAT),
                            new UboField("Distance", FLOAT),
                            new UboField("Stretch", FLOAT),
                            new UboField("_pad0", FLOAT))))
            .addShader("kaleidoscope_recursion", UniformBinding.start()
                    .program("kaleidoscope_recursion", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        float dmt = ShaderContext.drug(DrugType.DMT);
                        float lsd = ShaderContext.drug(DrugType.LSD);
                        float lsdPeak = Mth.clamp((lsd - 0.82F) / 0.18F, 0, 1);
                        float dmtAlpha = Mth.clamp(dmt * 1.35F - 0.08F, 0, 1);
                        float lsdAlpha = lsdPeak * 0.18F;
                        float alpha = Math.max(dmtAlpha, lsdAlpha);
                        if (alpha <= 0) {
                            return;
                        }
                        float tick = ShaderContext.ticks();
                        setter.set("TotalAlpha", alpha);
                        setter.set("SegmentCount", Mth.clamp(5F + dmt * 9F + lsdPeak * 1.5F + (float)Math.sin(tick / 80F) * 2F, 4F, 20F));
                        setter.set("Zoom", 1F + dmt * 0.85F + lsdPeak * 0.08F);
                        setter.set("Spin", tick * (0.002F + dmt * 0.003F + lsdPeak * 0.0005F));
                        setter.set("Recursion", Mth.clamp(dmt * 1.2F + lsdPeak * 0.12F, 0, 1));
                        setter.set("Ticks", tick);
                        setter.set("_pad0", 0F);
                        setter.set("_pad1", 0F);
                        pass.run();
                    })
                    .ubo("kaleidoscope_recursion", "KaleidoscopeRecursionConfig", List.of(
                            new UboField("TotalAlpha", FLOAT),
                            new UboField("SegmentCount", FLOAT),
                            new UboField("Zoom", FLOAT),
                            new UboField("Spin", FLOAT),
                            new UboField("Recursion", FLOAT),
                            new UboField("Ticks", FLOAT),
                            new UboField("_pad0", FLOAT),
                            new UboField("_pad1", FLOAT))))
            .addShader("ps_bloom", UniformBinding.start()
                    .program("ps_bloom", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        float bloom = ShaderContext.modifier(Drug.BLOOM_HALLUCINATION_STRENGTH);
                        if (bloom <= 0) {
                            return;
                        }
                        setter.set("PixelSize", 1F / screenWidth, 1F / screenHeight);
                        setter.set("Vertical", 0);
                        setter.set("TotalAlpha", Mth.clamp(bloom, 0, 1));
                        pass.run();
                    })
                    .ubo("ps_bloom", "PsBloomConfig", List.of(
                            new UboField("PixelSize", VEC2),
                            new UboField("Vertical", FLOAT),
                            new UboField("TotalAlpha", FLOAT))))
            .addShader("ps_colored_bloom", UniformBinding.start()
                    .program("ps_colored_bloom", (setter, tickDelta, screenWidth, screenHeight, pass) -> {
                        float bloom = ShaderContext.modifier(Drug.BLOOM_HALLUCINATION_STRENGTH);
                        if (bloom <= 0) {
                            return;
                        }
                        float[] bloomColor = Drug.BLOOM.apply(ShaderContext.properties());
                        if (bloomColor[3] <= 0) {
                            return;
                        }
                        setter.set("PixelSize", 1F / screenWidth, 1F / screenHeight);
                        setter.set("Vertical", 0);
                        setter.set("TotalAlpha", Mth.clamp(bloom * bloomColor[3], 0, 1));
                        setter.set("BloomColor", bloomColor[0], bloomColor[1], bloomColor[2], bloomColor[3]);
                        pass.run();
                    })
                    .ubo("ps_colored_bloom", "PsColoredBloomConfig", List.of(
                            new UboField("PixelSize", VEC2),
                            new UboField("Vertical", FLOAT),
                            new UboField("TotalAlpha", FLOAT),
                            new UboField("BloomColor", VEC4))))
        ;


    private final Minecraft client = Minecraft.getInstance();

    public static final Identifier ID = OrangeSunshine.id("post_effect_shaders");

    private final Map<Identifier, UniformBinding.Set> activeShaderIds = new LinkedHashMap<>();

    private final PostEffectRenderer renderer;

    /** Adds {@link #POST_EFFECTS} as a client reload listener through {@link Services#client()}. */
    public static void register() {
        Services.client().registerReloadListener(ID, POST_EFFECTS);
    }

    public ShaderLoader(PostEffectRenderer renderer) {
        this.renderer = renderer;
    }

    public ShaderLoader addShader(Identifier id, UniformBinding.Set bindings) {
        activeShaderIds.put(id, bindings);
        return this;
    }

    public ShaderLoader addShader(String id, UniformBinding.Set bindings) {
        return addShader(OrangeSunshine.id("shaders/post/" + id + ".json"), bindings);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        renderer.onShadersLoaded(List.of());
        List<LoadedShader> loaded = new ArrayList<>();
        for (var entry : activeShaderIds.entrySet()) {
            LoadedShader shader = loadShader(entry);
            if (shader != null) {
                loaded.add(shader);
                LOGGER.info("[OrangeSunshine] Loaded post shader: {} ({} passes)", entry.getKey(), shader.getPassCount());
            }
        }
        renderer.onShadersLoaded(loaded);
        // The client smokes compare both numbers (dev-tools/prod-smoke/prod_client_smoke.py).
        LOGGER.info("[OrangeSunshine] Post-effect shader pipeline: {} of {} shaders loaded", loaded.size(), activeShaderIds.size());
    }

    public LoadedShader loadShader(Map.Entry<Identifier, UniformBinding.Set> entry) {
        try {
            return new LoadedShader(client, entry.getKey(), entry.getValue());
        } catch (IOException e) {
            LOGGER.warn("[OrangeSunshine] Failed to load shader: {}", entry.getKey(), e);
        }
        return null;
    }
}
