package moriz.orangesunshine.substance;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.EffectSink;
import moriz.orangesunshine.effect.Effects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * The consequences around a player's doses (FS 4.5, 4.6, 4.7, 4.10, judgment calls 20 and 25):
 * effect contributions that the effect sources write next to the substances, and the counters of
 * {@link ConsequenceTicker} and {@link SeizureTrigger}.
 *
 * <ul>
 *   <li><b>Held channels</b> ({@link #hold}) keep their value until the server changes it: the
 *       interaction levels and the overdose respiratory depression.</li>
 *   <li><b>Timed channels</b> ({@link #start}) run for a number of ticks: withdrawal, blackout,
 *       seizure, the dazed after-effect and the craving HUD flag. Both sides count them down, so
 *       the client needs no payload when one ends.</li>
 * </ul>
 *
 * The drug state payload carries the saved form ({@link #toNbt}), so the client sees the same
 * channels. {@link #write} and {@link #tick} do not allocate.
 */
public final class ConsequenceState {
    /** One contribution. {@code effect} is an effect library id; an alias writes to its target. */
    public enum Channel {
        /** FS 4.5 Caution and Unsafe nausea (held). */
        INTERACTION_NAUSEA("physical/nausea"),
        /** FS 4.5 Caution anxiety (held). */
        INTERACTION_ANXIETY("cognitive/anxiety"),
        /** FS 4.6 opioid overdose: air drains on land (held). */
        RESPIRATORY("physical/respiratory_depression"),
        /** FS 4.5 Dangerous blackout (timed). */
        BLACKOUT("cognitive/cognitive_disconnection"),
        /** FS 4.7 naloxone withdrawal (timed). */
        WITHDRAWAL_NAUSEA("physical/nausea"),
        WITHDRAWAL_ANXIETY("cognitive/anxiety"),
        /** Judgment call 25: the no-flash collapse event (timed). */
        SEIZURE("physical/seizure"),
        /** Judgment call 25: the dazed after-effect of a seizure (timed). */
        DAZED_NAUSEA("physical/nausea"),
        /** FS 4.10 compulsive redosing: the craving HUD icon (timed). Writes no effect. */
        CRAVING(null);

        @Nullable
        private final EffectKey key;
        private final String name = name().toLowerCase(Locale.ROOT);

        Channel(@Nullable String effect) {
            this.key = effect == null ? null : Effects.resolve(OrangeSunshine.id(effect)).orElseThrow();
        }

        /** The effect this channel writes to, or null. */
        @Nullable
        public EffectKey key() {
            return key;
        }
    }

    /** The number of Minecraft days whose smoked units count for the smoker's cough (judgment call 20). */
    public static final int SMOKE_DAYS = 3;
    private static final long TICKS_PER_DAY = 24_000L;
    private static final Channel[] CHANNELS = Channel.values();
    /** The remaining ticks of a held channel. */
    private static final int HELD = -1;

    private static final String CHANNELS_KEY = "channels";
    private static final String VALUE = "value";
    private static final String TICKS = "ticks";
    private static final String SINCE_SEIZURE = "ticks_since_seizure";
    private static final String SMOKE = "smoke";
    private static final String DAY = "day";
    private static final String UNITS = "units";

    private final float[] value = new float[CHANNELS.length];
    private final int[] ticks = new int[CHANNELS.length];
    private int endedMask;

    /** Engine ticks since the last seizure ({@link SeizureTrigger}). Starts high, so the first seizure needs no cooldown. */
    int ticksSinceSeizure = Integer.MAX_VALUE;
    /** Judgment call 20: smoked units per Minecraft day, in {@link #SMOKE_DAYS} slots by day. */
    private final long[] smokeDay = {-1L, -1L, -1L};
    private final float[] smokeUnits = new float[SMOKE_DAYS];

    // Counters of the tickers. They count engine ticks and are not saved.
    int unsafeDamageTicks;
    int unsafeVomitTicks;
    int dangerousDamageTicks;
    int blackoutTicks;
    int overdoseDamageTicks;
    int sleepDamageTicks;
    int seizureRollTicks;

    /** Sets a held channel. A value of 0 or less clears it. Returns true when the value changed. */
    public boolean hold(Channel channel, float newValue) {
        int c = channel.ordinal();
        float clamped = newValue > 0f ? newValue : 0f;
        int newTicks = clamped > 0f ? HELD : 0;
        if (value[c] == clamped && ticks[c] == newTicks) {
            return false;
        }
        value[c] = clamped;
        ticks[c] = newTicks;
        return true;
    }

    /** Starts a timed channel at {@code newValue} for {@code duration} ticks (at least 1). */
    public void start(Channel channel, float newValue, int duration) {
        int c = channel.ordinal();
        value[c] = newValue;
        ticks[c] = Math.max(1, duration);
    }

    /**
     * One tick: timed channels count down and clear at 0, and the seizure cooldown advances.
     *
     * @return true when a timed channel ended in this tick
     */
    public boolean tick() {
        endedMask = 0;
        for (int c = 0; c < CHANNELS.length; c++) {
            if (ticks[c] > 0 && --ticks[c] == 0) {
                value[c] = 0f;
                endedMask |= 1 << c;
            }
        }
        if (ticksSinceSeizure < Integer.MAX_VALUE) {
            ticksSinceSeizure++;
        }
        return endedMask != 0;
    }

    /** True when the timed {@code channel} ended in the last {@link #tick}. */
    public boolean endedThisTick(Channel channel) {
        return (endedMask & (1 << channel.ordinal())) != 0;
    }

    public float value(Channel channel) {
        return value[channel.ordinal()];
    }

    public boolean isActive(Channel channel) {
        return value[channel.ordinal()] > 0f;
    }

    /** True when any channel is active. Does not allocate. */
    public boolean hasEffects() {
        for (float v : value) {
            if (v > 0f) {
                return true;
            }
        }
        return false;
    }

    /** Adds every active channel to its effect. Does not allocate. */
    public void write(EffectSink sink) {
        for (int c = 0; c < CHANNELS.length; c++) {
            EffectKey key = CHANNELS[c].key;
            if (key != null && value[c] > 0f) {
                sink.add(key, value[c]);
            }
        }
    }

    /** Judgment call 20: records {@code units} of smoked nicotine or cannabis at {@code gameTime}. */
    public void recordSmoked(float units, long gameTime) {
        long day = Math.floorDiv(gameTime, TICKS_PER_DAY);
        int slot = (int) Math.floorMod(day, (long) SMOKE_DAYS);
        if (smokeDay[slot] != day) {
            smokeDay[slot] = day;
            smokeUnits[slot] = 0f;
        }
        smokeUnits[slot] += units;
    }

    /** The smoked units of the last {@link #SMOKE_DAYS} Minecraft days up to {@code gameTime}. */
    public float smokedUnits(long gameTime) {
        long day = Math.floorDiv(gameTime, TICKS_PER_DAY);
        float sum = 0f;
        for (int slot = 0; slot < SMOKE_DAYS; slot++) {
            if (smokeDay[slot] > day - SMOKE_DAYS && smokeDay[slot] <= day) {
                sum += smokeUnits[slot];
            }
        }
        return sum;
    }

    /** Death: every channel and counter clears. The smoking history and the seizure cooldown stay. */
    public void clearEffects() {
        for (int c = 0; c < CHANNELS.length; c++) {
            value[c] = 0f;
            ticks[c] = 0;
        }
        endedMask = 0;
        unsafeDamageTicks = 0;
        unsafeVomitTicks = 0;
        dangerousDamageTicks = 0;
        blackoutTicks = 0;
        overdoseDamageTicks = 0;
        sleepDamageTicks = 0;
        seizureRollTicks = 0;
    }

    /** Replaces this state with a copy of {@code other}. */
    public void copyFrom(ConsequenceState other) {
        System.arraycopy(other.value, 0, value, 0, value.length);
        System.arraycopy(other.ticks, 0, ticks, 0, ticks.length);
        System.arraycopy(other.smokeDay, 0, smokeDay, 0, smokeDay.length);
        System.arraycopy(other.smokeUnits, 0, smokeUnits, 0, smokeUnits.length);
        endedMask = other.endedMask;
        ticksSinceSeizure = other.ticksSinceSeizure;
        unsafeDamageTicks = other.unsafeDamageTicks;
        unsafeVomitTicks = other.unsafeVomitTicks;
        dangerousDamageTicks = other.dangerousDamageTicks;
        blackoutTicks = other.blackoutTicks;
        overdoseDamageTicks = other.overdoseDamageTicks;
        sleepDamageTicks = other.sleepDamageTicks;
        seizureRollTicks = other.seizureRollTicks;
    }

    /**
     * Writes the active channels ({@code channels}, keyed by channel name, each with {@code value}
     * and {@code ticks}, -1 for held), {@code ticks_since_seizure} and the smoking history
     * ({@code smoke}). The ticker counters are not saved.
     */
    public void toNbt(CompoundTag tag) {
        CompoundTag channels = new CompoundTag();
        for (int c = 0; c < CHANNELS.length; c++) {
            if (value[c] > 0f) {
                CompoundTag entry = new CompoundTag();
                entry.putFloat(VALUE, value[c]);
                entry.putInt(TICKS, ticks[c]);
                channels.put(CHANNELS[c].name, entry);
            }
        }
        tag.put(CHANNELS_KEY, channels);
        tag.putInt(SINCE_SEIZURE, ticksSinceSeizure);
        ListTag smoke = new ListTag();
        for (int slot = 0; slot < SMOKE_DAYS; slot++) {
            if (smokeDay[slot] >= 0 && smokeUnits[slot] > 0f) {
                CompoundTag entry = new CompoundTag();
                entry.putLong(DAY, smokeDay[slot]);
                entry.putFloat(UNITS, smokeUnits[slot]);
                smoke.add(entry);
            }
        }
        tag.put(SMOKE, smoke);
    }

    /** Replaces this state with the saved {@code tag}. Unknown channel names are ignored. */
    public void fromNbt(CompoundTag tag) {
        clearEffects();
        CompoundTag channels = tag.getCompoundOrEmpty(CHANNELS_KEY);
        for (Channel channel : CHANNELS) {
            CompoundTag entry = channels.getCompoundOrEmpty(channel.name);
            float saved = entry.getFloatOr(VALUE, 0f);
            int savedTicks = entry.getIntOr(TICKS, 0);
            if (saved > 0f && (savedTicks > 0 || savedTicks == HELD)) {
                value[channel.ordinal()] = saved;
                ticks[channel.ordinal()] = savedTicks;
            }
        }
        ticksSinceSeizure = Math.max(0, tag.getIntOr(SINCE_SEIZURE, Integer.MAX_VALUE));
        for (int slot = 0; slot < SMOKE_DAYS; slot++) {
            smokeDay[slot] = -1L;
            smokeUnits[slot] = 0f;
        }
        for (Tag element : tag.getListOrEmpty(SMOKE)) {
            if (element instanceof CompoundTag entry) {
                long day = entry.getLongOr(DAY, -1L);
                float units = entry.getFloatOr(UNITS, 0f);
                if (day >= 0 && units > 0f) {
                    int slot = (int) Math.floorMod(day, (long) SMOKE_DAYS);
                    if (day > smokeDay[slot]) {
                        smokeDay[slot] = day;
                        smokeUnits[slot] = units;
                    }
                }
            }
        }
    }
}
