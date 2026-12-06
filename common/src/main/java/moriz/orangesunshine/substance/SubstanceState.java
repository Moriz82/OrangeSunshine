package moriz.orangesunshine.substance;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import moriz.orangesunshine.config.SubstanceConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

/**
 * The substances of one player (FS 3.1, 3.4): compact arrays indexed like the {@link SubstanceIndex}
 * they are sized to. For each substance: accumulated units, phase, ticks in the phase, route and
 * tolerance.
 *
 * <ul>
 *   <li><b>Stacking (FS 3.1).</b> A dose adds its units, capped at {@code maxUnits}. In the onset or
 *       come-up it keeps the phase. In the peak or offset it restarts the come-up on the dose's route,
 *       at the point whose curve value is the value before the dose (ruling P3-R16: a redose never
 *       lowers the effect).
 *       In the after-effects, or with no dose, it starts a new timeline with the dose's units.</li>
 *   <li><b>Change reports (FS 3.4).</b> {@link #tick} returns true when a tier or phase changed since
 *       the last report or {@link #markSent}, whatever changed it (a dose, the timeline, the tolerance
 *       decay, {@link #clearDoses}). The owner sends the state only then.</li>
 *   <li><b>Lazy tolerance (FS 3.4).</b> Tolerance values hold at {@code toleranceTime}.
 *       {@link #decayTolerance} brings them to a game time; the owner calls it when the player is
 *       dosed, ticked or saved. Only an active state ({@link #isActive}) ticks.</li>
 *   <li><b>Wearing off (FS 3.3, 4.10).</b> A dose wears off when it leaves the offset. It then adds
 *       its tolerance gain once ({@link ToleranceModel#applyCompletedDose}, cross-tolerance included),
 *       and {@link #woreOff} reports it until the next tick.</li>
 *   <li><b>Dormant entries.</b> A saved entry whose id the index does not know is kept as it was
 *       saved and written back unchanged. It comes back when the index knows the id again
 *       ({@link #resize}).</li>
 * </ul>
 *
 * Saved form ({@link #toNbt}): {@code tolerance_time} (long) and {@code entries}, a compound keyed by
 * substance id. An entry holds {@code units}, {@code phase}, {@code ticks_in_phase} and {@code route}
 * while dosed, and {@code tolerance} when it is not 0.
 */
public final class SubstanceState {
    /** FS 3.1: accumulated units are capped at three heavy doses. */
    public static final float MAX_UNITS = 3 * PotencyTier.HEAVY.units();
    /** FS 3.3 tolerance range. */
    public static final float MIN_TOLERANCE = -0.3f;
    public static final float MAX_TOLERANCE = 0.9f;
    /** FS 3.2, 3.3: one wiki day is one Minecraft day at time scale 1. */
    private static final long TICKS_PER_DAY = 24_000L;
    /** A decayed tolerance closer to 0 than this becomes 0, so it leaves the saved state. */
    private static final double TOLERANCE_EPSILON = 1e-4;

    private static final String TOLERANCE_TIME = "tolerance_time";
    private static final String ENTRIES = "entries";
    private static final String UNITS = "units";
    private static final String PHASE = "phase";
    private static final String TICKS_IN_PHASE = "ticks_in_phase";
    private static final String ROUTE = "route";
    private static final String TOLERANCE = "tolerance";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Phase[] PHASES = Phase.values();
    private static final Route[] ROUTES = Route.values();
    private static final byte NO_PHASE = (byte) Phase.NONE.ordinal();
    private static final int LAST_PHASE = Phase.AFTER.ordinal();
    private static final int OFFSET = Phase.OFFSET.ordinal();

    private SubstanceIndex index = SubstanceIndex.EMPTY;
    private float[] units = new float[0];
    private byte[] phase = new byte[0];
    private int[] ticksInPhase = new int[0];
    private byte[] route = new byte[0];
    private float[] tolerance = new float[0];
    /** The dose wore off in the last tick ({@link #woreOff}). */
    private boolean[] wornOff = new boolean[0];
    private boolean anyWornOff;
    /** The game time that {@link #tolerance} values hold at. */
    private long toleranceTime;
    /** The time scale of the last decay or tick. {@link #tolerance(int, long)} decays with it, and {@link #phaseTicks} uses it. */
    private float timeScale = 1f;
    /** The minimum active ticks of the last tick (FS 3.2). {@link #phaseTicks} uses it. */
    private int minActiveTicks = SubstanceConfig.DEFAULT_MIN_ACTIVE_TICKS;
    private final Map<Identifier, CompoundTag> dormant = new HashMap<>();

    /** The tier of each substance at the last report: 0 for none, else the tier ordinal + 1. */
    private byte[] reportedTier = new byte[0];
    /** A phase changed or restarted since the last report. */
    private boolean phaseChanged;

    /** Phase lengths per substance and route ({@code s * ROUTES.length + route}), for {@link #timelineIndex}. */
    private int[][] timelineTicks = new int[0][];
    private SubstanceIndex timelineIndex;
    private float timelineScale = Float.NaN;
    private int timelineMinActive;

    /**
     * Sizes the arrays to {@code idx}. When {@code idx} is another index (a data pack reload, or the
     * client's first definitions), each substance keeps its state by id, ids that {@code idx} does not
     * know become dormant, and dormant ids it knows come back.
     */
    public void resize(SubstanceIndex idx) {
        if (idx == index) {
            return;
        }
        boolean unreported = hasUnreportedChange();
        CompoundTag saved = new CompoundTag();
        toNbt(saved);
        fromNbt(saved, idx);
        phaseChanged = unreported;
    }

    /**
     * Applies one dose of tier {@code t} by route {@code r} with the FS 3.1 stacking rules.
     *
     * @return true when the dose started a phase or changed the units. A dose that the cap absorbs
     *         in the onset or come-up changes nothing.
     */
    public boolean dose(int s, Route r, PotencyTier t, float maxUnits) {
        float before = units[s];
        switch (phase(s)) {
            case NONE, AFTER -> {
                units[s] = Math.min(t.units(), maxUnits);
                start(s, Phase.ONSET, r);
                return true;
            }
            case ONSET, COMEUP -> units[s] = Math.min(units[s] + t.units(), maxUnits);
            case PEAK, OFFSET -> {
                float curve = Timeline.curve(phase(s), ticksInPhase[s], phaseTicks(s));
                units[s] = Math.min(units[s] + t.units(), maxUnits);
                start(s, Phase.COMEUP, r);
                ticksInPhase[s] = comeupTicksAt(curve, phaseTicks(s));
                return true;
            }
        }
        return units[s] != before;
    }

    /**
     * Ruling P3-R16: the ticks into the come-up whose curve value is at least {@code curve}, the value
     * just before a peak or offset redose, so the redose never lowers the effect. Clamped to the
     * come-up: a value below the start of the come-up starts it at 0.
     */
    private static int comeupTicksAt(float curve, int[] ticks) {
        int ramp = ticks[0] + ticks[1];
        int needed = (int) Math.ceil(curve * ramp - ticks[0]);
        return Math.max(0, Math.min(ticks[1], needed));
    }

    private void start(int s, Phase newPhase, Route r) {
        phase[s] = (byte) newPhase.ordinal();
        ticksInPhase[s] = 0;
        route[s] = (byte) r.ordinal();
        phaseChanged = true;
    }

    /**
     * Advances every dosed substance by one tick on its route's timeline ({@link Timeline#toTicks}
     * with {@code cfg}). A phase that ends passes its extra ticks to the next one, so a phase of length
     * 0 is skipped. The end of the after-effects clears the units.
     *
     * @return true when a tier or phase changed since the last report or {@link #markSent}
     */
    public boolean tick(SubstanceIndex idx, SubstanceConfig cfg) {
        resize(idx);
        clearWornOff();
        timeScale = cfg.clampedTimeScale();
        minActiveTicks = cfg.minActiveTicks;
        int[][] ticks = timelineTicks(timeScale, minActiveTicks);
        for (int s = 0; s < phase.length; s++) {
            int current = phase[s];
            if (current == NO_PHASE) {
                continue;
            }
            int[] lengths = ticks[s * ROUTES.length + route[s]];
            int next = current;
            int elapsed = ticksInPhase[s] + 1;
            while (next != NO_PHASE && elapsed >= lengths[next - 1]) {
                elapsed -= lengths[next - 1];
                next = next == LAST_PHASE ? NO_PHASE : next + 1;
            }
            if (next != current) {
                phaseChanged = true;
                if (current <= OFFSET && (next == NO_PHASE || next > OFFSET)) {
                    wearOff(s);
                }
            }
            if (next == NO_PHASE) {
                units[s] = 0f;
                elapsed = 0;
            }
            phase[s] = (byte) next;
            ticksInPhase[s] = elapsed;
        }
        boolean changed = phaseChanged;
        phaseChanged = false;
        for (int s = 0; s < phase.length; s++) {
            byte tier = tierCode(s);
            if (tier != reportedTier[s]) {
                reportedTier[s] = tier;
                changed = true;
            }
        }
        return changed;
    }

    /** FS 3.3: the dose of {@code s} wore off. Its units add their tolerance gain, cross-tolerance included. */
    private void wearOff(int s) {
        ToleranceModel.applyCompletedDose(tolerance, index, s, units[s]);
        wornOff[s] = true;
        anyWornOff = true;
    }

    /**
     * True when the dose of {@code s} wore off (left its offset) in the last {@link #tick}. The
     * flags clear at the start of the next tick and with {@link #clearWornOff}.
     */
    public boolean woreOff(int s) {
        return wornOff[s];
    }

    /** Clears the {@link #woreOff} flags, for an owner that skips {@link #tick} while the state is inactive. Does not allocate. */
    public void clearWornOff() {
        if (anyWornOff) {
            Arrays.fill(wornOff, false);
            anyWornOff = false;
        }
    }

    /** Records that the full state went out, so {@link #tick} reports only later changes. */
    public void markSent() {
        phaseChanged = false;
        for (int s = 0; s < phase.length; s++) {
            reportedTier[s] = tierCode(s);
        }
    }

    /** True when a substance is dosed or a change is not reported yet. Only an active state ticks (FS 3.4). */
    public boolean isActive() {
        return phaseChanged || hasDose();
    }

    /** True when a substance is dosed, in any phase. Does not allocate. */
    public boolean hasDose() {
        for (byte p : phase) {
            if (p != NO_PHASE) {
                return true;
            }
        }
        return false;
    }

    /** The tier band of the effective units (FS 3.1). Empty with no dose and below the threshold band. */
    public Optional<PotencyTier> tier(int s) {
        return phase[s] == NO_PHASE ? Optional.empty() : PotencyTier.ofUnits(effectiveUnits(s));
    }

    /**
     * The tier that consequences count (ruling P3-R61): the {@link #tier} while the dose is active,
     * from its onset through its offset. Empty in the after-effects, which carry no interaction,
     * overdose, seizure or in-sleep risk. Does not allocate.
     */
    public Optional<PotencyTier> consequenceTier(int s) {
        return phase[s] == NO_PHASE || phase[s] > OFFSET ? Optional.empty() : PotencyTier.ofUnits(effectiveUnits(s));
    }

    public Phase phase(int s) {
        return PHASES[phase[s]];
    }

    public int ticksInPhase(int s) {
        return ticksInPhase[s];
    }

    /**
     * The phase lengths ({@link Timeline#toTicks}) of the route that substance {@code s} follows, for
     * {@link Timeline#curve}. They use the time scale and minimum active ticks of the last
     * {@link #tick} (the FS 3.2 defaults before the first one), so the server and a client that ticks
     * with the server's timing agree. The array is shared; callers must not change it. Does not
     * allocate unless the index, the time scale or the minimum changed since the last call.
     */
    public int[] phaseTicks(int s) {
        return timelineTicks(timeScale, minActiveTicks)[s * ROUTES.length + route[s]];
    }

    /**
     * Test hook: puts the dosed substance {@code s} at {@code ticks} ticks into {@code newPhase}, as
     * if its timeline had advanced there. The change counts as unreported.
     */
    public void setPhaseForTest(int s, Phase newPhase, int ticks) {
        phase[s] = (byte) newPhase.ordinal();
        ticksInPhase[s] = ticks;
        phaseChanged = true;
    }

    /** The route whose timeline the substance follows. Meaningful only while dosed. */
    public Route route(int s) {
        return ROUTES[route[s]];
    }

    /** FS 3.1: {@code units x (1 - tolerance)}, with the tolerance at the last decay. */
    public float effectiveUnits(int s) {
        return units[s] * (1f - tolerance[s]);
    }

    /** The accumulated units of {@code s}, 0 with no dose. */
    public float units(int s) {
        return units[s];
    }

    /**
     * Clears the dose of {@code s} and keeps its tolerance (FS 4.7 naloxone). No tolerance gain:
     * the dose did not wear off.
     *
     * @return true when {@code s} was dosed
     */
    public boolean clearDose(int s) {
        if (phase[s] == NO_PHASE) {
            return false;
        }
        units[s] = 0f;
        phase[s] = NO_PHASE;
        ticksInPhase[s] = 0;
        route[s] = 0;
        phaseChanged = true;
        return true;
    }

    /**
     * FS 4.7 furosemide: clears every oral dose still in its onset, the doses waiting in the stomach.
     * Doses past the onset and doses by other routes stay.
     *
     * @return true when a dose was cleared
     */
    public boolean clearPendingOral() {
        boolean cleared = false;
        for (int s = 0; s < phase.length; s++) {
            if (phase[s] == Phase.ONSET.ordinal() && route[s] == Route.ORAL.ordinal()) {
                cleared |= clearDose(s);
            }
        }
        return cleared;
    }

    /** The tolerance at {@code gameTime}. Reading does not apply the decay; {@link #decayTolerance} does. */
    public float tolerance(int s, long gameTime) {
        return decayed(s, tolerance[s], gameTime - toleranceTime);
    }

    /** Sets the tolerance at {@code gameTime}, clamped to -0.3 to 0.9 (FS 3.3). The others decay to that time first. */
    public void setTolerance(int s, float value, long gameTime) {
        decayTolerance(gameTime, timeScale);
        tolerance[s] = Float.isNaN(value) ? 0f : Math.max(MIN_TOLERANCE, Math.min(MAX_TOLERANCE, value));
    }

    /**
     * Applies the tolerance decay up to {@code gameTime}: each tolerance halves every half-life
     * ({@code halfLifeDays x 24000 x timeScale} ticks, FS 3.2, 3.3). A half-life of 0 (no tolerance)
     * does not decay. A game time before the last update moves the update time back without decay.
     *
     * @param timeScale the clamped config time scale, above 0
     */
    public void decayTolerance(long gameTime, float timeScale) {
        this.timeScale = timeScale;
        long elapsed = gameTime - toleranceTime;
        if (elapsed > 0) {
            for (int s = 0; s < tolerance.length; s++) {
                tolerance[s] = decayed(s, tolerance[s], elapsed);
            }
        }
        toleranceTime = gameTime;
    }

    private float decayed(int s, float value, long elapsed) {
        if (value == 0f || elapsed <= 0) {
            return value;
        }
        float halfLifeDays = index.get(s).tolerance().halfLifeDays();
        if (!(halfLifeDays > 0f)) {
            return value;
        }
        float result = ToleranceModel.decay(value, halfLifeDays * (double) TICKS_PER_DAY * timeScale, elapsed);
        return Math.abs(result) < TOLERANCE_EPSILON ? 0f : result;
    }

    /** Clears every dose and keeps the tolerance (death, FS 13 {@code /drug clear}). Dormant entries lose their doses too. */
    public void clearDoses() {
        for (int s = 0; s < phase.length; s++) {
            if (phase[s] != NO_PHASE) {
                phaseChanged = true;
            }
            units[s] = 0f;
            phase[s] = NO_PHASE;
            ticksInPhase[s] = 0;
            route[s] = 0;
        }
        Iterator<CompoundTag> entries = dormant.values().iterator();
        while (entries.hasNext()) {
            CompoundTag entry = entries.next();
            entry.remove(UNITS);
            entry.remove(PHASE);
            entry.remove(TICKS_IN_PHASE);
            entry.remove(ROUTE);
            if (entry.isEmpty()) {
                entries.remove();
            }
        }
    }

    /** Replaces this state with a copy of {@code other}. */
    public void copyFrom(SubstanceState other) {
        index = other.index;
        units = other.units.clone();
        phase = other.phase.clone();
        ticksInPhase = other.ticksInPhase.clone();
        route = other.route.clone();
        tolerance = other.tolerance.clone();
        wornOff = other.wornOff.clone();
        anyWornOff = other.anyWornOff;
        toleranceTime = other.toleranceTime;
        timeScale = other.timeScale;
        minActiveTicks = other.minActiveTicks;
        reportedTier = other.reportedTier.clone();
        phaseChanged = other.phaseChanged;
        dormant.clear();
        other.dormant.forEach((id, entry) -> dormant.put(id, entry.copy()));
    }

    /** Writes the state. Substances with no dose and no tolerance are left out. Dormant entries are written unchanged. */
    public void toNbt(CompoundTag tag) {
        CompoundTag entries = new CompoundTag();
        for (int s = 0; s < phase.length; s++) {
            boolean dosed = phase[s] != NO_PHASE;
            if (!dosed && tolerance[s] == 0f) {
                continue;
            }
            CompoundTag entry = new CompoundTag();
            if (dosed) {
                entry.putFloat(UNITS, units[s]);
                entry.putString(PHASE, PHASES[phase[s]].name().toLowerCase(Locale.ROOT));
                entry.putInt(TICKS_IN_PHASE, ticksInPhase[s]);
                entry.putString(ROUTE, ROUTES[route[s]].getSerializedName());
            }
            if (tolerance[s] != 0f) {
                entry.putFloat(TOLERANCE, tolerance[s]);
            }
            entries.put(index.get(s).id().toString(), entry);
        }
        dormant.forEach((id, entry) -> entries.put(id.toString(), entry.copy()));
        tag.putLong(TOLERANCE_TIME, toleranceTime);
        tag.put(ENTRIES, entries);
    }

    /**
     * Replaces this state with the saved {@code tag}, sized to {@code idx}. Entry ids resolve through
     * {@link SubstanceIndex#indexOf}, so old drug ids (FS 14 aliases) load as their substance. An id
     * that {@code idx} does not know becomes dormant. The loaded state counts as reported.
     */
    public void fromNbt(CompoundTag tag, SubstanceIndex idx) {
        int size = idx.size();
        index = idx;
        units = new float[size];
        phase = new byte[size];
        ticksInPhase = new int[size];
        route = new byte[size];
        tolerance = new float[size];
        wornOff = new boolean[size];
        anyWornOff = false;
        reportedTier = new byte[size];
        dormant.clear();
        toleranceTime = tag.getLongOr(TOLERANCE_TIME, 0L);
        CompoundTag entries = tag.getCompoundOrEmpty(ENTRIES);
        for (String key : entries.keySet()) {
            CompoundTag entry = entries.getCompoundOrEmpty(key);
            Identifier id = Identifier.tryParse(key);
            if (id == null) {
                LOGGER.warn("Saved substance state names {}, which is not an id; dropped", key);
                continue;
            }
            int s = idx.indexOf(id);
            if (s < 0) {
                dormant.put(id, entry.copy());
            } else {
                read(s, entry);
            }
        }
        markSent();
    }

    private void read(int s, CompoundTag entry) {
        float value = entry.getFloatOr(TOLERANCE, 0f);
        tolerance[s] = Float.isNaN(value) ? 0f : Math.max(MIN_TOLERANCE, Math.min(MAX_TOLERANCE, value));
        Phase saved = parsePhase(entry.getStringOr(PHASE, ""));
        float savedUnits = entry.getFloatOr(UNITS, 0f);
        if (saved == Phase.NONE || !(savedUnits > 0f)) {
            return;
        }
        units[s] = Math.min(savedUnits, MAX_UNITS);
        phase[s] = (byte) saved.ordinal();
        ticksInPhase[s] = Math.max(0, entry.getIntOr(TICKS_IN_PHASE, 0));
        route[s] = (byte) parseRoute(entry.getStringOr(ROUTE, ""), index.get(s).routes()).ordinal();
    }

    private static Phase parsePhase(String name) {
        for (Phase candidate : PHASES) {
            if (candidate.name().toLowerCase(Locale.ROOT).equals(name)) {
                return candidate;
            }
        }
        return Phase.NONE;
    }

    /** The saved route, or the substance's first route when the name is unknown. */
    private static Route parseRoute(String name, List<SubstanceRoute> routes) {
        for (Route candidate : ROUTES) {
            if (candidate.getSerializedName().equals(name)) {
                return candidate;
            }
        }
        return routes.get(0).route();
    }

    private byte tierCode(int s) {
        if (phase[s] == NO_PHASE) {
            return 0;
        }
        Optional<PotencyTier> tier = PotencyTier.ofUnits(effectiveUnits(s));
        return tier.isPresent() ? (byte) (tier.get().ordinal() + 1) : 0;
    }

    private boolean hasUnreportedChange() {
        if (phaseChanged) {
            return true;
        }
        for (int s = 0; s < phase.length; s++) {
            if (tierCode(s) != reportedTier[s]) {
                return true;
            }
        }
        return false;
    }

    /**
     * The phase lengths of every substance and route for the current index and timing, built when
     * either changes. A route the substance does not have uses its first route.
     */
    private int[][] timelineTicks(float scale, int minActive) {
        if (timelineIndex != index || timelineScale != scale || timelineMinActive != minActive) {
            int[][] ticks = new int[index.size() * ROUTES.length][];
            for (int s = 0; s < index.size(); s++) {
                List<SubstanceRoute> routes = index.get(s).routes();
                int[] first = routes.get(0).timeline().toTicks(scale, minActive);
                for (Route r : ROUTES) {
                    ticks[s * ROUTES.length + r.ordinal()] = first;
                }
                for (SubstanceRoute substanceRoute : routes) {
                    ticks[s * ROUTES.length + substanceRoute.route().ordinal()] = substanceRoute.timeline().toTicks(scale, minActive);
                }
            }
            timelineTicks = ticks;
            timelineIndex = index;
            timelineScale = scale;
            timelineMinActive = minActive;
        }
        return timelineTicks;
    }
}
