package moriz.orangesunshine.client.render.fx;

import moriz.orangesunshine.client.effect.EffectFrame;
import moriz.orangesunshine.client.render.backend.ShaderModule;
import moriz.orangesunshine.client.render.backend.UniformTarget;
import moriz.orangesunshine.effect.EffectKey;

/** A screen module with a fixed key and pass mask. {@link #pack} writes nothing until its task overrides it. */
abstract class KeyedModule implements ShaderModule {
    private final EffectKey key;
    private final int passMask;

    KeyedModule(EffectKey key, int passMask) {
        this.key = key;
        this.passMask = passMask;
    }

    @Override
    public final EffectKey key() {
        return key;
    }

    @Override
    public final int passMask() {
        return passMask;
    }

    @Override
    public void pack(float i, EffectFrame f, UniformTarget out) {
    }
}
