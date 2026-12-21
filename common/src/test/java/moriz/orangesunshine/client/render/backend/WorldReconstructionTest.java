package moriz.orangesunshine.client.render.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import moriz.orangesunshine.client.render.backend.r2.R2Uniforms;
import moriz.orangesunshine.test.AllocationProbe;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The view capture of the depth snapshot (library sections 3 and 4.2): the matrices the post passes use to rebuild
 * the world position, the 60-block anchor and the camera motion values.
 */
class WorldReconstructionTest {
    private static final float FAR = 1024f;

    /** {@code GameRenderer.getProjectionMatrix}: JOML perspective, near 0.05, standard GL depth range. */
    private static Matrix4f perspective(float fovDegrees, float aspect) {
        return new Matrix4f().perspective((float) Math.toRadians(fovDegrees), aspect, R2Uniforms.NEAR_PLANE, FAR);
    }

    /**
     * The view rotation {@code GameRenderer.renderLevel} draws with: the conjugate of {@code Camera.rotation()}, which
     * {@code Camera.setRotation} builds as {@code rotationYXZ(pi - yaw, -pitch, 0)}.
     */
    private static Quaternionf view(float yawDegrees, float pitchDegrees) {
        Quaternionf camera = new Quaternionf().rotationYXZ((float) Math.PI - (float) Math.toRadians(yawDegrees),
                -(float) Math.toRadians(pitchDegrees), 0f);
        return camera.conjugate(new Quaternionf());
    }

    private static void assertVector(Vector3f expected, Vector3f actual, float delta) {
        assertEquals(expected.x, actual.x, delta, "x");
        assertEquals(expected.y, actual.y, delta, "y");
        assertEquals(expected.z, actual.z, delta, "z");
    }

    @Test
    void captureViewInvertsProject() {
        Matrix4f vp = new Matrix4f();
        Matrix4f inv = new Matrix4f();
        Quaternionf rot = view(30, -20);
        R2Uniforms.captureView(perspective(70, 16 / 9f), rot, vp, inv);
        // A camera-relative world point in front of the camera: view space (0.4, -0.3, -7.9) rotated back to world.
        Vector3f p = rot.transformInverse(new Vector3f(0.4f, -0.3f, -7.9f));
        Vector4f ndc = vp.transform(new Vector4f(p, 1));
        ndc.div(ndc.w);
        assertTrue(Math.abs(ndc.x) <= 1 && Math.abs(ndc.y) <= 1 && Math.abs(ndc.z) <= 1, "the point is on screen: " + ndc);
        Vector4f back = inv.transform(new Vector4f(ndc.x, ndc.y, ndc.z, 1));
        back.div(back.w);
        assertVector(p, new Vector3f(back.x, back.y, back.z), 1e-3f);
    }

    @Test
    void captureViewIsProjectionTimesViewRotation() {
        Matrix4f proj = perspective(90, 1.5f);
        Quaternionf rot = view(-120, 45);
        Matrix4f vp = new Matrix4f();
        R2Uniforms.captureView(proj, rot, vp, new Matrix4f());
        // LevelRenderer draws with projection * rotation(viewRot), camera-relative (no translation).
        assertTrue(vp.equals(new Matrix4f(proj).mul(new Matrix4f().rotation(rot)), 1e-6f));
    }

    @Test
    void cameraPosFracWraps() {
        assertEquals(1.5f, R2Uniforms.posFrac(61.5), 1e-6f);
        assertEquals(59.5f, R2Uniforms.posFrac(-0.5), 1e-6f);
        assertEquals(0.25f, R2Uniforms.posFrac(2040.25), 1e-6f);
        assertEquals(5f, R2Uniforms.posFrac(30_000_005.0), 1e-4f);
        assertEquals(0f, R2Uniforms.posFrac(-60.0), 1e-6f);
        assertEquals(0f, R2Uniforms.posFrac(0.0), 0f);
    }

    /**
     * 1.21.11 draws the level with a standard depth buffer: JOML {@code perspective} without zZeroToOne (NDC z -1 to
     * 1), no clip control, depth cleared to 1 and LEQUAL tests. A depth value is {@code ndc.z * 0.5 + 0.5}, and
     * {@code fx_linearize} (copied here from {@code fx/common.glsl}) gives back the eye distance along the view axis.
     */
    @Test
    void linearizeMatchesTheVanillaDepthConvention() {
        Matrix4f proj = perspective(70, 16 / 9f);
        Quaternionf rot = view(10, 5);
        Matrix4f vp = new Matrix4f();
        R2Uniforms.captureView(proj, rot, vp, new Matrix4f());
        for (float distance : new float[] {0.3f, 2f, 17.5f, 200f, 900f}) {
            // A point straight ahead at this eye distance.
            Vector3f ahead = rot.transformInverse(new Vector3f(0, 0, -distance));
            Vector4f clip = vp.transform(new Vector4f(ahead, 1));
            float depth = clip.z / clip.w * 0.5f + 0.5f;
            assertEquals(distance, linearize(depth, R2Uniforms.NEAR_PLANE, FAR), distance * 1e-3f, "distance " + distance);
        }
    }

    /** The GLSL {@code fx_linearize} body. */
    private static float linearize(float value, float zNear, float zFar) {
        return (2f * zNear * zFar) / (zFar + zNear - (value * 2f - 1f) * (zFar - zNear));
    }

    @Test
    void linearizeBodyAndNearPlaneLiveInCommonGlsl() throws IOException {
        String common = ShaderLayoutConsistencyTest.read("include/fx/common.glsl");
        assertTrue(common.contains("return (2.0 * zNear * zFar) / (zFar + zNear - (value * 2.0 - 1.0) * (zFar - zNear));"),
                "fx_linearize is the body this test copies");
        Matcher near = Pattern.compile("const float FX_NEAR_PLANE = ([0-9.]+);").matcher(common);
        assertTrue(near.find(), "FX_NEAR_PLANE in fx/common.glsl");
        assertEquals(R2Uniforms.NEAR_PLANE, Float.parseFloat(near.group(1)));
        for (String pass : new String[] {"os_warp", "os_composite"}) {
            String source = ShaderLayoutConsistencyTest.read("post/" + pass + ".fsh");
            assertFalse(source.contains("const float NEAR_PLANE"), pass + " keeps no copy of the near plane");
            assertTrue(source.contains("FX_NEAR_PLANE"), pass + " uses FX_NEAR_PLANE");
        }
        try (InputStream in = getClass().getResourceAsStream("/assets/orangesunshine/shaders/include/fx/common.glsl")) {
            assertNotNull(in);
            assertTrue(new String(in.readAllBytes(), StandardCharsets.UTF_8).contains("FX_NEAR_PLANE"));
        }
    }

    // Camera motion (ruling P4-R9 N8): speed and turn rate only between captures of consecutive frames.

    private static Quaternionf yaw(float degrees) {
        return new Quaternionf().rotationY((float) Math.toRadians(degrees));
    }

    @Test
    void consecutiveCapturesMeasureSpeedAndTurnRate() {
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        motion.update(10, 0.05f, 0, 64, 0, yaw(0));
        motion.update(11, 0.05f, 0.3, 64, 0.4, yaw(9));
        assertEquals(10f, motion.speed(), 1e-4f);
        assertEquals((float) Math.toRadians(9) / 0.05f, motion.turnRate(), 1e-3f);
    }

    @Test
    void firstCaptureWritesZero() {
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        motion.update(1, 0.016f, 100, 64, 100, yaw(40));
        assertEquals(0f, motion.speed());
        assertEquals(0f, motion.turnRate());
    }

    /** No capture ran in the sober frames between, so the first capture after the gap measures nothing. */
    @Test
    void firstCaptureAfterASoberGapWritesZero() {
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        motion.update(10, 0.016f, 0, 64, 0, yaw(0));
        motion.update(11, 0.016f, 0.1, 64, 0, yaw(1));
        assertTrue(motion.speed() > 0f);
        motion.update(250, 0.016f, 500, 64, -300, yaw(170));
        assertEquals(0f, motion.speed());
        assertEquals(0f, motion.turnRate());
    }

    /**
     * A frame time below 0.002 s (a duplicate or a clamped hitch report of 0) would divide a real move into a spike,
     * so it writes 0.
     */
    @Test
    void frameSecondsBelowTwoMillisecondsWritesZero() {
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        motion.update(10, 0.016f, 0, 64, 0, yaw(0));
        motion.update(11, 0.0019f, 2, 64, 0, yaw(30));
        assertEquals(0f, motion.speed());
        assertEquals(0f, motion.turnRate());
        motion.update(12, 0f, 4, 64, 0, yaw(60));
        assertEquals(0f, motion.speed());
        motion.update(13, 0.002f, 4.02, 64, 0, yaw(60));
        assertEquals(10f, motion.speed(), 1e-3f);
    }

    /**
     * Review I14: two captures of the same rotation give turn rate 0 for every view direction, also at 144 and 250 fps,
     * although a float quaternion is not exactly unit length.
     */
    @Test
    void equalRotationsGiveTurnRateZero() {
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        long frame = 0;
        for (float dt : new float[] {1f / 60f, 1f / 144f, 1f / 250f}) {
            for (int yaw = -180; yaw < 180; yaw += 7) {
                for (int pitch = -90; pitch <= 90; pitch += 15) {
                    motion.update(frame++, dt, 0, 64, 0, view(yaw, pitch));
                    motion.update(frame++, dt, 0, 64, 0, view(yaw, pitch));
                    assertEquals(0f, motion.turnRate(), 1e-3f, "yaw " + yaw + " pitch " + pitch + " dt " + dt);
                }
            }
        }
    }

    /** The chord formula keeps small turns exact: 0.1 degree in one 250 fps frame. */
    @Test
    void smallTurnsKeepTheirRate() {
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        motion.update(1, 0.004f, 0, 64, 0, view(-90f, 30f));
        motion.update(2, 0.004f, 0, 64, 0, view(-89.9f, 30f));
        assertEquals((float) Math.toRadians(0.1) / 0.004f, motion.turnRate(), 0.02f);
    }

    /** The turn rate is the rotation angle between captures, so it does not jump at the yaw wrap. */
    @Test
    void turnRateAcrossTheYawWrap() {
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        motion.update(1, 0.05f, 0, 64, 0, yaw(179));
        motion.update(2, 0.05f, 0, 64, 0, yaw(-179));
        assertEquals((float) Math.toRadians(2) / 0.05f, motion.turnRate(), 1e-2f);
    }

    @Tag("alloc")
    @Test
    void viewCaptureDoesNotAllocate() {
        Matrix4f proj = perspective(70, 16 / 9f);
        Quaternionf rot = view(30, -20);
        Matrix4f vp = new Matrix4f();
        Matrix4f inv = new Matrix4f();
        R2Uniforms.CameraMotion motion = new R2Uniforms.CameraMotion();
        long[] frame = {0};
        AllocationProbe.assertNoAllocation("view capture", () -> {
            R2Uniforms.captureView(proj, rot, vp, inv);
            float x = R2Uniforms.posFrac(1234.5 + frame[0]);
            motion.update(++frame[0], 0.016f, x, 64, 0, rot);
        }, 20_000, 100_000);
    }
}
