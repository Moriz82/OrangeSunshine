package moriz.orangesunshine.substance.effect;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import moriz.orangesunshine.effect.BreakthroughStyle;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.Effects;
import moriz.orangesunshine.substance.EffectEntry;
import moriz.orangesunshine.substance.GeometryStyle;
import moriz.orangesunshine.substance.Phase;
import moriz.orangesunshine.substance.PotencyTier;
import moriz.orangesunshine.substance.SubstanceIndex;
import moriz.orangesunshine.substance.SubstanceState;
import moriz.orangesunshine.substance.Timeline;

/**
 * Turns a player's {@link SubstanceState} into effect intensities (FS 3.1). Pure, and it does not
 * allocate while the state stays sized to the same index.
 *
 * <p>Each effect entry of a dosed substance writes {@code curve x ramp x weight} to its key
 * ({@link SubstanceIndex#effectKeys}: an alias writes to its target, an omitted id writes nothing):
 * <ul>
 *   <li>{@code curve}: {@link Timeline#curve} at the tick in the phase plus the partial tick, or
 *       {@link Timeline#afterCurve} for an after-only entry (FS 4.9 mark ‡).</li>
 *   <li>{@code ramp}: 0 below the entry's start tier, else the effective units over the heavy units,
 *       capped at 1. It rises linearly with the units to 1 at heavy.</li>
 * </ul>
 * The sink combines the contributions of several substances to one key as {@code 1 - (1 - a)(1 - b)}.
 * {@code physical/seizure} is skipped: only {@code SeizureTrigger} (Plan 3 Task 6) writes it. The
 * substance with the highest {@code visual/colour_tinting} intensity sets the tint colour, and the
 * one with the highest {@code visual/geometry} intensity sets the geometry style, each only when
 * that substance has one. A tie keeps the first substance in index order.
 *
 * <p>Breakthrough (FS 4.9, owner decisions P4-R5 and P4-R6): when {@code breakthroughs} (the FS 13
 * switch) is on, a substance with the {@code breakthrough} field whose effective units reach the
 * heavy tier writes {@code visual/breakthrough} at its timeline curve, and the substance with the
 * highest breakthrough intensity sets the breakthrough style (a tie keeps the first substance in
 * index order). Only this gate writes the key: an effect entry that names it is skipped. With the
 * switch off neither is written, and every other effect is written as before.
 */
public final class EffectEvaluator {
    private EffectEvaluator() {
    }

    public static void evaluate(SubstanceState state, SubstanceIndex index, float partialTick, boolean breakthroughs, EffectSink out) {
        state.resize(index);
        float bestBreakthrough = 0f;
        int breakthroughSubstance = -1;
        float bestTint = 0f;
        int tintSubstance = -1;
        float bestGeometry = 0f;
        int geometrySubstance = -1;
        for (int s = 0; s < index.size(); s++) {
            Phase phase = state.phase(s);
            if (phase == Phase.NONE) {
                continue;
            }
            int[] ticks = state.phaseTicks(s);
            float elapsed = state.ticksInPhase(s) + partialTick;
            float curve = Timeline.curve(phase, elapsed, ticks);
            float after = Timeline.afterCurve(phase, elapsed, ticks);
            if (curve <= 0f && after <= 0f) {
                continue;
            }
            float units = state.effectiveUnits(s);
            List<EffectEntry> entries = index.get(s).effects();
            EffectKey[] keys = index.effectKeys(s);
            for (int e = 0; e < keys.length; e++) {
                EffectKey key = keys[e];
                if (key == null || key == Effects.SEIZURE || key == Effects.BREAKTHROUGH) {
                    continue;
                }
                EffectEntry entry = entries.get(e);
                float value = (entry.afterOnly() ? after : curve) * ramp(units, entry.start()) * entry.weight();
                if (!(value > 0f)) {
                    continue;
                }
                out.add(key, value);
                if (key == Effects.COLOUR_TINTING && value > bestTint) {
                    bestTint = value;
                    tintSubstance = s;
                } else if (key == Effects.GEOMETRY && value > bestGeometry) {
                    bestGeometry = value;
                    geometrySubstance = s;
                }
            }
            if (breakthroughs && curve > 0f && units >= PotencyTier.HEAVY.units() && index.get(s).breakthrough().isPresent()) {
                out.add(Effects.BREAKTHROUGH, curve);
                if (curve > bestBreakthrough) {
                    bestBreakthrough = curve;
                    breakthroughSubstance = s;
                }
            }
        }
        if (tintSubstance >= 0) {
            OptionalInt tint = index.get(tintSubstance).tintRgb();
            if (tint.isPresent()) {
                out.setTintRgb(tint.getAsInt());
            }
        }
        if (geometrySubstance >= 0) {
            Optional<GeometryStyle> style = index.get(geometrySubstance).geometryStyle();
            if (style.isPresent()) {
                out.setGeometryStyle(style.get().ordinal());
            }
        }
        if (breakthroughSubstance >= 0) {
            BreakthroughStyle style = index.get(breakthroughSubstance).breakthrough().orElseThrow();
            out.setBreakthroughStyle(style.ordinal());
        }
    }

    /** FS 3.1 tier ramp: 0 below {@code start}, else {@code units / heavy units}, at most 1. */
    private static float ramp(float units, PotencyTier start) {
        if (!(units >= start.units())) {
            return 0f;
        }
        return Math.min(1f, units / PotencyTier.HEAVY.units());
    }
}
