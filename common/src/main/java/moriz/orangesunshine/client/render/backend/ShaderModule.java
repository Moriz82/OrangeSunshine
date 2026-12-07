package moriz.orangesunshine.client.render.backend;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.effect.EffectKey;

/**
 * The screen part of one effect: it writes its uniforms for one frame. A key can have several modules (a warp and
 * a composite module). The union of the {@link #passMask()} values of a key's modules equals
 * {@link ShaderModules#passMaskOf} once every part exists. {@link #pack} must not allocate.
 */
public interface ShaderModule {
    EffectKey key();

    /** {@link PassPlan} bits this module needs. */
    int passMask();

    /**
     * Writes the uniforms at intensity {@code i} through the combine operations of {@code out}. Rates go to
     * {@code out.clocks()}, sizes to {@code out.sizeLevels()}.
     */
    void pack(float i, EffectFrame f, UniformTarget out);
}
