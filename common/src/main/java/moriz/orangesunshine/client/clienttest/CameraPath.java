package moriz.orangesunshine.client.clienttest;

import java.util.Arrays;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * A scripted camera path of the motion scenarios (Plan 4 Task 8) in the {@code SURFACES_FAR} scene: a straight run
 * along +x across the 60-block wrap at x 2040, or a yaw sweep in place. Each recorded frame teleports the player
 * (position, rotation and the previous-frame values, so the frame does not interpolate) and the path advances by
 * {@code speed * frameSeconds}, so a slow frame does not change the speed the guard sees (N10). A recording is a
 * {@link R2Debug.FrameRecorder}: it reads each frame's region means back. Test code only.
 */
public final class CameraPath {
    /** The 60-block wrap of {@code CameraPosFrac} that the straight paths cross. */
    public static final double WRAP_X = 2040.0;
    /** The {@code SURFACES_FAR} camera: feet at (2000.5, 70, -1500.5), looking south and 45 degrees down. */
    static final double START_X = 2000.5;
    static final double Y = 70.0;
    static final double Z = -1500.5;
    static final float PITCH = 45f;
    /** A straight path reaches the wrap this many seconds after its start. */
    static final double SECONDS_TO_WRAP = 1.25;
    static final double STRAIGHT_SECONDS = 2.5;
    static final double SWEEP_SECONDS = 1.0;

    private final String name;
    private final double speed;
    private final double yawRate;
    private final double seconds;

    private CameraPath(String name, double speed, double yawRate, double seconds) {
        this.name = name;
        this.speed = speed;
        this.yawRate = yawRate;
        this.seconds = seconds;
    }

    /** Along +x at {@code blocksPerSecond}, crossing x 2040 after 1.25 s, for 2.5 s. */
    public static CameraPath straight(float blocksPerSecond) {
        return new CameraPath(String.format(Locale.ROOT, "straight_%.1f", blocksPerSecond), blocksPerSecond, 0, STRAIGHT_SECONDS);
    }

    /** A turn at the {@code SURFACES_FAR} camera from yaw -90 at {@code radiansPerSecond} for 1 s. */
    public static CameraPath yawSweep(double radiansPerSecond) {
        return new CameraPath(String.format(Locale.ROOT, "yaw_%.0f", Math.toDegrees(radiansPerSecond)), 0, radiansPerSecond, SWEEP_SECONDS);
    }

    public String name() {
        return name;
    }

    public boolean crossesWrap() {
        return speed > 0;
    }

    /** The pose {@code t} seconds after the start into {@code out} (x, y, z, yaw degrees, pitch degrees). */
    void pose(double t, double[] out) {
        boolean straight = speed > 0;
        out[0] = straight ? WRAP_X + 0.5 - speed * SECONDS_TO_WRAP + speed * t : START_X;
        out[1] = Y;
        out[2] = Z;
        out[3] = straight ? 0 : -90 + Math.toDegrees(yawRate * t);
        out[4] = PITCH;
    }

    /** The start pose, for the teleport before a recording. */
    double[] start() {
        double[] p = new double[5];
        pose(0, p);
        return p;
    }

    /** The first recorded frame at or past the wrap, -1 when none. */
    public static int wrapFrame(double[][] poses) {
        for (int f = 0; f < poses.length; f++) {
            if (poses[f][0] >= WRAP_X) {
                return f;
            }
        }
        return -1;
    }

    /** Moves the client player to {@code p} without interpolation. Render or client thread. */
    static void apply(double[] p) {
        LocalPlayer player = Minecraft.getInstance().player;
        player.snapTo(p[0], p[1], p[2], (float) p[3], (float) p[4]);
        player.setDeltaMovement(Vec3.ZERO);
        player.setYHeadRot((float) p[3]);
    }

    /** A recording along this path, or along the poses of {@code replay} frame by frame when it is not null. */
    Recorder recorder(Run replay) {
        return new Recorder(replay);
    }

    /** The region means, the summed frame seconds and the pose of each recorded frame. */
    public record Run(float[][] regionMeans, float[] times, double[][] poses) {
    }

    /** Drives the path frame by frame and reads the 4 x 4 region means of each frame back. */
    final class Recorder implements R2Debug.FrameRecorder {
        private final Run replay;
        private float[][] means = new float[256][];
        private float[] times = new float[256];
        private double[][] poses = new double[256][];
        private double t;
        private int frames;
        private int received;

        private Recorder(Run replay) {
            this.replay = replay;
        }

        @Override
        public boolean beforeFrame(int step, float frameSeconds) {
            double[] p = new double[5];
            if (replay != null) {
                if (step >= replay.poses().length) {
                    return false;
                }
                System.arraycopy(replay.poses()[step], 0, p, 0, 5);
            } else {
                t += step == 0 ? 0 : frameSeconds;
                if (t > seconds) {
                    return false;
                }
                pose(t, p);
            }
            if (step >= poses.length) {
                int n = poses.length * 2;
                means = Arrays.copyOf(means, n);
                times = Arrays.copyOf(times, n);
                poses = Arrays.copyOf(poses, n);
            }
            poses[step] = p;
            times[step] = replay != null ? replay.times()[step] : (float) t;
            frames = step + 1;
            apply(p);
            return true;
        }

        @Override
        public void onFrame(int step, Image image) {
            float[] m = new float[16];
            ImageMetrics.regionMeans(image, 4, m);
            means[step] = m;
            received++;
        }

        /** The finished run. Call once {@link R2Debug#recordingDone()} holds. */
        Run run() {
            if (received != frames) {
                throw new IllegalStateException(name + ": " + received + " of " + frames + " frames read back");
            }
            return new Run(Arrays.copyOf(means, frames), Arrays.copyOf(times, frames), Arrays.copyOf(poses, frames));
        }
    }
}
