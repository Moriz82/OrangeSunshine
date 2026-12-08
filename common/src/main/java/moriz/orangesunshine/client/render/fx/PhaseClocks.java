package moriz.orangesunshine.client.render.fx;

/**
 * CPU phase integrators for rates that depend on intensity (library section 1, rate changes). Modules request a rate
 * per clock during packing. The packer then advances every clock once per frame by the shader step, so the phase
 * never jumps when a rate changes and a clock shared by two modules advances once at the combined rate. Phases are
 * {@code double} and wrap to the fixed period of their clock. One instance lives in the uniform target. It does not
 * allocate.
 */
public final class PhaseClocks {
    /** {@code W.DriftPhase}, cycles. */
    public static final int DRIFT = 0;
    /** {@code W.CubeWobblePhase}, cycles. */
    public static final int CUBE_WOBBLE = 1;
    /** {@code W.OrbOffset}, in orbism cells (one cell per period). The packer converts it to h. */
    public static final int ORB = 2;
    /** {@code C.ShiftPhase}, cycles. */
    public static final int SHIFT = 3;
    /** {@code C.GeoPhase}, cycles. */
    public static final int GEO = 4;
    /** {@code C.GeoAngle}, radians. */
    public static final int GEO_ANGLE = 5;
    /** {@code C.GeoHuePhase}, cycles. */
    public static final int GEO_HUE = 6;
    /** {@code C.PatternMorphPhase}, cycles. */
    public static final int PATTERN_MORPH = 7;
    /** {@code C.RecursionPhase}, cycles. */
    public static final int RECURSION = 8;
    /** {@code C.TunnelPhase}, cycles. */
    public static final int TUNNEL = 9;
    /** {@code C.TunnelAngle}, radians. Shared by {@code visual_disconnection} and the ketamine and PCP tunnels. */
    public static final int TUNNEL_ANGLE = 10;
    /** {@code C.BtHue}, cycles. */
    public static final int BT_HUE = 11;
    /**
     * The {@code physical/increased_heart_rate} vignette pulse (1.2 + 1.3i Hz, Task 9) and the PCP heartbeat, cycles.
     * It has no phase field: the module reads the phase.
     */
    public static final int HEART = 12;
    public static final int COUNT = 13;

    private static final double TWO_PI = 2 * Math.PI;
    private static final double[] PERIODS = new double[COUNT];
    /** Clocks whose phase moves a term that keeps pixel luminance (library section 1: patterning and colour shift). */
    private static final boolean[] KEEPS_LUMINANCE = new boolean[COUNT];

    static {
        java.util.Arrays.fill(PERIODS, 1.0);
        PERIODS[GEO_ANGLE] = TWO_PI;
        PERIODS[TUNNEL_ANGLE] = TWO_PI;
        KEEPS_LUMINANCE[SHIFT] = true;
        KEEPS_LUMINANCE[PATTERN_MORPH] = true;
    }

    private final double[] phases = new double[COUNT];
    private final float[] requests = new float[COUNT];
    private final boolean[] requested = new boolean[COUNT];
    private final float[] rates = new float[COUNT];
    private final boolean[] wasRequested = new boolean[COUNT];

    /** The wrap period of {@code clock}: 1 cycle, 2 pi radians or one orbism cell. */
    public static double period(int clock) {
        return PERIODS[clock];
    }

    /**
     * True when the term the clock drives changes pixel luminance, so the photosensitivity limit applies to it. Colour
     * shifting and the patterning morph keep luminance (each pixel's change is clamped to 0.05, library section 1).
     */
    public static boolean changesLuminance(int clock) {
        return !KEEPS_LUMINANCE[clock];
    }

    /**
     * Records the rate a module wants for {@code clock} in this frame, in periods of the clock per second. Several
     * requests combine by the largest absolute value, sign kept (library section 1).
     */
    public void request(int clock, float rate) {
        if (!requested[clock] || Math.abs(rate) > Math.abs(requests[clock])) {
            requests[clock] = rate;
        }
        requested[clock] = true;
    }

    /** True when a module requested {@code clock} in this frame. */
    public boolean requested(int clock) {
        return requested[clock];
    }

    /** The combined rate requested for {@code clock} in this frame, 0 without a request. */
    public float requestedRate(int clock) {
        return requests[clock];
    }

    /** Limits the requested rate of {@code clock} to {@code maxAbs}, sign kept. */
    public void clampRequest(int clock, float maxAbs) {
        float rate = requests[clock];
        if (rate > maxAbs) {
            requests[clock] = maxAbs;
        } else if (rate < -maxAbs) {
            requests[clock] = -maxAbs;
        }
    }

    /**
     * Adds {@code rate * dt} to every clock once, wraps each phase to its period and clears the requests. A clock
     * without a request holds its phase.
     */
    public void advanceAll(float dt) {
        for (int clock = 0; clock < COUNT; clock++) {
            float rate = requests[clock];
            rates[clock] = rate;
            wasRequested[clock] = requested[clock];
            if (rate != 0f && dt > 0f) {
                double period = PERIODS[clock];
                double phase = phases[clock] + (double) rate * dt;
                phase -= Math.floor(phase / period) * period;
                // Guard the rounding at the top of the range, so the phase stays in [0, period).
                phases[clock] = phase >= period ? 0.0 : phase;
            }
            requests[clock] = 0f;
            requested[clock] = false;
        }
    }

    /**
     * {@link #advanceAll} at a fixed shader time (ruling P4-R13, tests only): every requested clock sits at its rate
     * times {@code seconds}, wrapped, whatever ran before. A clock without a request holds its phase.
     */
    public void setAllAt(float seconds) {
        for (int clock = 0; clock < COUNT; clock++) {
            float rate = requests[clock];
            rates[clock] = rate;
            wasRequested[clock] = requested[clock];
            if (requested[clock]) {
                double period = PERIODS[clock];
                double phase = (double) rate * seconds;
                phase -= Math.floor(phase / period) * period;
                phases[clock] = phase >= period ? 0.0 : phase;
            }
            requests[clock] = 0f;
            requested[clock] = false;
        }
    }

    /** The wrapped phase of {@code clock}, 0 up to its period. */
    public float phase(int clock) {
        return (float) phases[clock];
    }

    /** The combined rate {@code clock} advanced at in the last {@link #advanceAll}. */
    public float rate(int clock) {
        return rates[clock];
    }

    /** True when a module requested {@code clock} before the last {@link #advanceAll}. */
    public boolean wasRequested(int clock) {
        return wasRequested[clock];
    }
}
