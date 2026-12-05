package moriz.orangesunshine.effect;

import net.minecraft.resources.Identifier;

/** One effect module. {@code index} is dense, stable and addresses the intensity array. */
public record EffectKey(Identifier id, int index, EffectCategory category) {
}
