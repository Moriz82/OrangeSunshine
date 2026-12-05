package moriz.orangesunshine.client.render.entity;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.util.Mth;
import org.junit.jupiter.api.Test;

/**
 * The Dr. Fleur model (FS 10.2, ruling P3-R48) is a port of the owner-reviewed Blockbench file
 * {@code art/models/dr_fleur.bbmodel}. The client render does not run in the unit tests, so this
 * checks the port: the bones, the conversion from Blockbench space (Y up, the character's right
 * side at +X) to the vanilla model space (Y down, X mirrored, feet at y 24), the per-face UVs,
 * the eye and the blink.
 */
class DrFleurModelTest {
    private static final float EPSILON = 1.0E-5F;
    private static final Path TEXTURE = Path.of("src/main/resources/assets/orangesunshine/textures/entity/villager/profession/dr_fleur.png");
    private static final Path REVIEWED_ART = Path.of("../art/models/dr_fleur.png");

    @Test
    void partsFollowTheBlockbenchBones() {
        ModelPart root = DrFleurModel.createRoot();
        assertEquals(Set.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg"), children(root));
        ModelPart head = root.getChild("head");
        assertEquals(Set.of("eye", "petals_front", "petals_back"), children(head));
        assertEquals(Set.of("iris", "eyelid"), children(head.getChild("eye")));
        assertEquals(12, children(head.getChild("petals_front")).size(), "front petal ring");
        assertEquals(12, children(head.getChild("petals_back")).size(), "back petal ring");
        assertEquals(Set.of("right_forearm"), children(root.getChild("right_arm")));
        assertEquals(Set.of("right_thumb"), children(root.getChild("right_arm").getChild("right_forearm")));
        assertEquals(Set.of("clipboard"), children(root.getChild("left_arm").getChild("left_forearm")));
    }

    /** Blockbench pivots and rotations become vanilla offsets: x and y negate, y counts from the feet at 24. */
    @Test
    void bonePosesConvertToTheVanillaModelSpace() {
        ModelPart root = DrFleurModel.createRoot();
        // Blockbench right_arm: origin [6, 22, 0], rotation [10, 0, 12].
        ModelPart rightArm = root.getChild("right_arm");
        assertPose(rightArm, -6, 2, 0, -10, 0, 12);
        // Blockbench right_forearm: origin [6, 16, 0] (6 below the arm pivot), rotation [116, -24, 0].
        assertPose(rightArm.getChild("right_forearm"), 0, 6, 0, -116, 24, 0);
        // Blockbench petal_f1: origin [0, 30, -2.75] under petals_front at the same origin, rotation [-16, 0, 30].
        assertPose(root.getChild("head").getChild("petals_front").getChild("petal_f1"), 0, 0, 0, 16, 0, 30);
        assertPose(root.getChild("head").getChild("petals_front"), 0, -6, -2.75F, 0, 0, 0);
        assertPose(root.getChild("left_leg"), 2, 12, 0, 0, 0, 0);
    }

    /** The seed disc keeps the Blockbench UVs on every face, oriented as Blockbench shows them. */
    @Test
    void cubesUseTheBlockbenchFaceUvs() {
        ModelPart.Cube disc = onlyCube(DrFleurModel.createRoot().getChild("head"), cube -> cube.maxX - cube.minX == 10);
        // Blockbench disc: from [-5, 25, -4] to [5, 35, -1], relative to the head pivot [0, 24, 0].
        assertEquals(-5, disc.minX, EPSILON);
        assertEquals(-11, disc.minY, EPSILON);
        assertEquals(-4, disc.minZ, EPSILON);
        assertEquals(-1, disc.maxZ, EPSILON);
        // North [4, 12, 14, 22]: u 4 on the character's right (Blockbench +X, model -X), v 12 at the top (model -Y).
        assertEquals(4F / 64, uvAt(disc, disc.minX, disc.minY, disc.minZ)[0], EPSILON);
        assertEquals(14F / 64, uvAt(disc, disc.maxX, disc.minY, disc.minZ)[0], EPSILON);
        assertEquals(12F / 64, uvAt(disc, disc.minX, disc.minY, disc.minZ)[1], EPSILON);
        assertEquals(22F / 64, uvAt(disc, disc.minX, disc.maxY, disc.minZ)[1], EPSILON);
        // Up [30, 12, 40, 15]: u 30 on the west side (Blockbench -X, model +X), v 12 on the north side.
        float[] upNorthWest = uvAt(disc, disc.maxX, disc.minY, disc.minZ, 0, -1, 0);
        assertArrayEquals(new float[] {30F / 64, 12F / 64}, upNorthWest, EPSILON);
        // Down [40, 12, 50, 15]: u 40 on the west side, v 12 on the south side.
        float[] downSouthWest = uvAt(disc, disc.maxX, disc.maxY, disc.maxZ, 0, 1, 0);
        assertArrayEquals(new float[] {40F / 64, 12F / 64}, downSouthWest, EPSILON);
        // East [24, 12, 27, 22] faces Blockbench +X (model -X): u 24 at the back (south).
        assertEquals(24F / 64, uvAt(disc, disc.minX, disc.minY, disc.maxZ, -1, 0, 0)[0], EPSILON);
    }

    @Test
    void everyFaceStaysInsideTheTexture() {
        int[] faces = {0};
        DrFleurModel.createRoot().visit(new PoseStack(), (pose, path, index, cube) -> Arrays.stream(cube.polygons).forEach(polygon -> {
            faces[0]++;
            for (ModelPart.Vertex vertex : polygon.vertices()) {
                assertTrue(vertex.u() >= 0 && vertex.u() <= 1 && vertex.v() >= 0 && vertex.v() <= 1, path + " has UV " + vertex);
            }
        }));
        // The textured faces of the Blockbench file: 14 cubes with 6, the stem with 4, the coat skirt and the
        // thumb with 5, the 24 petal planes with 2, the iris and the eyelid planes with 1.
        assertEquals(14 * 6 + 4 + 5 + 5 + 24 * 2 + 1 + 1, faces[0], "textured faces");
    }

    /** The iris moves at most 1 px toward the player, in the direction the head turns. */
    @Test
    void irisFollowsTheHeadLookByAtMostOnePixel() {
        DrFleurModel model = new DrFleurModel();
        ModelPart iris = model.root().getChild("head").getChild("eye").getChild("iris");
        VillagerRenderState state = new VillagerRenderState();
        state.ageInTicks = DrFleurModel.BLINK_PERIOD_TICKS / 2F;

        state.yRot = 90;
        state.xRot = 60;
        model.setupAnim(state);
        // A positive head yaw turns the face toward model -X, a positive pitch toward model +Y (down).
        assertEquals(-1, iris.x, EPSILON);
        assertEquals(1, iris.y, EPSILON);

        state.yRot = -90;
        state.xRot = -60;
        model.setupAnim(state);
        assertEquals(1, iris.x, EPSILON);
        assertEquals(-1, iris.y, EPSILON);

        state.yRot = 10;
        state.xRot = 0;
        model.setupAnim(state);
        assertTrue(iris.x < 0 && iris.x > -1, "a small turn moves the iris less than 1 px, got " + iris.x);
        assertEquals(0, iris.y, EPSILON);
        assertEquals(10 * Mth.DEG_TO_RAD, model.root().getChild("head").yRot, EPSILON);
    }

    /** Every few seconds the eyelid covers the eye for a few ticks. */
    @Test
    void eyeBlinksEveryFewSeconds() {
        DrFleurModel model = new DrFleurModel();
        ModelPart eye = model.root().getChild("head").getChild("eye");
        VillagerRenderState state = new VillagerRenderState();
        List<Boolean> closed = new ArrayList<>();
        for (int tick = 0; tick < DrFleurModel.BLINK_PERIOD_TICKS * 2; tick++) {
            state.ageInTicks = tick + 0.5F;
            model.setupAnim(state);
            assertEquals(eye.getChild("eyelid").visible, !eye.getChild("iris").visible, "the eyelid or the iris shows at tick " + tick);
            closed.add(eye.getChild("eyelid").visible);
        }
        long closedTicks = closed.stream().filter(Boolean::booleanValue).count();
        assertEquals(2L * DrFleurModel.BLINK_TICKS, closedTicks, "closed ticks in two blink periods");
        assertTrue(DrFleurModel.BLINK_PERIOD_TICKS >= 40 && DrFleurModel.BLINK_PERIOD_TICKS <= 120, "a blink every 2 to 6 seconds");
        assertFalse(closed.get(DrFleurModel.BLINK_PERIOD_TICKS / 2), "the eye is open between blinks");
    }

    /** The shipped texture is the owner-reviewed 64x64 art, unchanged (Plan 5 refines it). */
    @Test
    void textureIsTheReviewedArt() throws IOException {
        assertArrayEquals(Files.readAllBytes(REVIEWED_ART), Files.readAllBytes(TEXTURE), TEXTURE + " equals " + REVIEWED_ART);
    }

    private static Set<String> children(ModelPart part) {
        Set<String> names = new TreeSet<>();
        for (String name : List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg", "eye", "iris", "eyelid",
                "petals_front", "petals_back", "right_forearm", "right_thumb", "left_forearm", "clipboard")) {
            if (part.hasChild(name)) {
                names.add(name);
            }
        }
        for (int i = 0; i < 12; i++) {
            for (String ring : List.of("petal_f", "petal_b")) {
                if (part.hasChild(ring + i)) {
                    names.add(ring + i);
                }
            }
        }
        return names;
    }

    private static void assertPose(ModelPart part, float x, float y, float z, float xDeg, float yDeg, float zDeg) {
        assertEquals(x, part.x, EPSILON, "x");
        assertEquals(y, part.y, EPSILON, "y");
        assertEquals(z, part.z, EPSILON, "z");
        assertEquals(xDeg * Mth.DEG_TO_RAD, part.xRot, EPSILON, "xRot");
        assertEquals(yDeg * Mth.DEG_TO_RAD, part.yRot, EPSILON, "yRot");
        assertEquals(zDeg * Mth.DEG_TO_RAD, part.zRot, EPSILON, "zRot");
    }

    private static ModelPart.Cube onlyCube(ModelPart part, Predicate<ModelPart.Cube> filter) {
        List<ModelPart.Cube> found = new ArrayList<>();
        part.visit(new PoseStack(), (pose, path, index, cube) -> {
            if (path.equals("") && filter.test(cube)) {
                found.add(cube);
            }
        });
        assertEquals(1, found.size(), "matching cubes");
        return found.getFirst();
    }

    /** The UV of the north face (normal 0, 0, -1) at the corner (x, y, z) in pixels. */
    private static float[] uvAt(ModelPart.Cube cube, float x, float y, float z) {
        return uvAt(cube, x, y, z, 0, 0, -1);
    }

    /** The UV of the face with the model-space normal (nx, ny, nz) at the corner (x, y, z) in pixels. */
    private static float[] uvAt(ModelPart.Cube cube, float x, float y, float z, float nx, float ny, float nz) {
        for (ModelPart.Polygon polygon : cube.polygons) {
            if (Math.abs(polygon.normal().x() - nx) > EPSILON || Math.abs(polygon.normal().y() - ny) > EPSILON
                    || Math.abs(polygon.normal().z() - nz) > EPSILON) {
                continue;
            }
            for (ModelPart.Vertex vertex : polygon.vertices()) {
                if (Math.abs(vertex.x() - x) < EPSILON && Math.abs(vertex.y() - y) < EPSILON && Math.abs(vertex.z() - z) < EPSILON) {
                    return new float[] {vertex.u(), vertex.v()};
                }
            }
        }
        throw new AssertionError("no face with normal (" + nx + ", " + ny + ", " + nz + ") has the corner (" + x + ", " + y + ", " + z + ")");
    }
}
