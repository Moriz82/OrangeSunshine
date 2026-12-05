package moriz.orangesunshine.client.render.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import moriz.orangesunshine.OrangeSunshine;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The Dr. Fleur villager (FS 10.2, ruling P3-R48): a port of the owner-reviewed Blockbench model
 * {@code art/models/dr_fleur.bbmodel} with its 64x64 texture {@code art/models/dr_fleur.png}.
 * <p>
 * The bones and cubes below keep the Blockbench numbers: absolute pivots and cube corners in
 * Blockbench space (1 unit = 1 px, Y up, feet at 0, the face looks north to -Z, the character's
 * right side at +X), rotations in degrees, and one UV rectangle per face. {@link #createRoot()}
 * converts them to the vanilla model space as Blockbench's Java export does: x and y negate, y
 * counts down from the feet at 24, and the x and y rotations negate. Only bones rotate, so each
 * bone becomes one {@link ModelPart}. Vanilla cubes take box UVs, so each face gets its
 * Blockbench rectangle afterwards; the up and down rectangles turn by 180 degrees on the way,
 * because both axes of those faces flip.
 * <p>
 * The eye: the {@code eye} bone holds two planes, which the port splits into the child parts
 * {@code iris} and {@code eyelid} at the eye pivot. The iris moves up to 1 px in the direction the
 * head looks (the villager looks at the nearest player), and every {@link #BLINK_PERIOD_TICKS}
 * ticks the eyelid replaces it for {@link #BLINK_TICKS} ticks.
 * <p>
 * The petals and the iris are planes with a front and a back face in the same place, so the
 * model draws with back-face culling ({@link RenderTypes#entityCutout}), as Blockbench shows it.
 */
public final class DrFleurModel extends EntityModel<VillagerRenderState> {
    /** The reviewed art, in place of the old profession overlay (Plan 5 refines it). */
    public static final Identifier TEXTURE = OrangeSunshine.id("textures/entity/villager/profession/dr_fleur.png");
    static final int BLINK_PERIOD_TICKS = 90;
    static final int BLINK_TICKS = 3;

    private static final int TEXTURE_SIZE = 64;
    /** The vanilla model space puts the feet at y 24, Blockbench at y 0. */
    private static final float FEET_Y = 24;
    /** The iris moves at most this far (px) from the middle of the eye. */
    private static final float IRIS_RANGE = 1;
    /** The head yaw and pitch (degrees) at which the iris reaches {@link #IRIS_RANGE}. */
    private static final float IRIS_FULL_YAW = 45;
    private static final float IRIS_FULL_PITCH = 30;

    /** Blockbench {@code head}: the sunflower. Its pivot is the neck. */
    private static final Bone HEAD = new Bone("head", 0, 24, 0, 0, 0, 0, List.of(
            new Box(-1, 22, -1, 1, 27, 1, 0,
                    north(27, 39, 29, 44), south(29, 39, 31, 44), east(31, 39, 33, 44), west(33, 39, 35, 44)),
            new Box(-3.5F, 26.5F, -1, 3.5F, 33.5F, 1.5F, 0,
                    north(20, 32, 27, 39), south(27, 32, 34, 39), east(34, 32, 36.5F, 39), west(37, 32, 39.5F, 39),
                    up(40, 32, 47, 34.5F), down(47, 32, 54, 34.5F)),
            // The seed disc, with the sclera and the closed-lid frame painted on its front.
            new Box(-5, 25, -4, 5, 35, -1, 0,
                    north(4, 12, 14, 22), south(14, 12, 24, 22), east(24, 12, 27, 22), west(27, 12, 30, 22),
                    up(30, 12, 40, 15), down(40, 12, 50, 15))),
            List.of(
                    new Bone("eye", 0, 30, -4, 0, 0, 0, List.of(), List.of(
                            new Bone("iris", 0, 30, -4, 0, 0, 0, List.of(
                                    new Box(-2, 28, -4.05F, 2, 32, -4.05F, 0, north(35, 39, 39, 43))), List.of()),
                            new Bone("eyelid", 0, 30, -4, 0, 0, 0, List.of(
                                    new Box(-4, 28, -4.1F, 4, 32, -4.1F, 0, north(40, 22, 48, 26))), List.of()))),
                    // Two rings of 12 petals: the front ring tilts 16 degrees forward, the back ring
                    // 8 degrees and turns 15 degrees, so its petals show between the front ones.
                    petalRing("petals_front", "petal_f", -2.75F, -16, 0, 34,
                            north(54, 32, 57, 38), south(57, 32, 60, 38)),
                    petalRing("petals_back", "petal_b", -1.75F, -8, 15, 34.5F,
                            north(60, 32, 63, 38), south(0, 39, 3, 45))));

    /** Blockbench {@code body}: lab coat, coat skirt (the villager robe, inflated 0.5) and stethoscope. */
    private static final Bone BODY = new Bone("body", 0, 24, 0, 0, 0, 0, List.of(
            new Box(-4, 12, -3, 4, 24, 3, 0,
                    north(0, 0, 8, 12), south(8, 0, 16, 12), east(16, 0, 22, 12), west(22, 0, 28, 12),
                    up(28, 0, 36, 6), down(36, 0, 44, 6)),
            new Box(-4, 6, -3, 4, 12, 3, 0.5F,
                    north(48, 22, 56, 28), south(56, 22, 64, 28), east(0, 32, 6, 38), west(6, 32, 12, 38),
                    down(12, 32, 20, 38)),
            new Box(-3, 14.5F, -3.5F, -1.5F, 16, -3, 0,
                    north(10, 45, 11.5F, 46.5F), south(12, 45, 13.5F, 46.5F), east(14, 45, 14.5F, 46.5F),
                    west(15, 45, 15.5F, 46.5F), up(16, 45, 17.5F, 45.5F), down(18, 45, 19.5F, 45.5F))),
            List.of());

    /** The sleeve faces, shared by the upper arms. */
    private static final Face[] UPPER_ARM = {
            north(16, 22, 20, 31), south(20, 22, 24, 31), east(24, 22, 28, 31), west(28, 22, 32, 31),
            up(32, 22, 36, 26), down(36, 22, 40, 26)};
    /** The forearm faces, shared by the forearms. */
    private static final Face[] FOREARM = {
            north(3, 39, 7, 45), south(7, 39, 11, 45), east(11, 39, 15, 45), west(15, 39, 19, 45),
            up(19, 39, 23, 43), down(23, 39, 27, 43)};
    /** The fist faces, shared by the hands. */
    private static final Face[] FIST = {
            north(39, 39, 42.5F, 42.5F), south(43, 39, 46.5F, 42.5F), east(47, 39, 50.5F, 42.5F),
            west(51, 39, 54.5F, 42.5F), up(55, 39, 58.5F, 42.5F), down(59, 39, 62.5F, 42.5F)};

    /** Blockbench {@code right_arm}: the thumbs-up at chest height beside the head (art batch 1b). */
    private static final Bone RIGHT_ARM = new Bone("right_arm", 6, 22, 0, 10, 0, 12, List.of(
            new Box(4, 15, -2, 8, 24, 2, 0, UPPER_ARM)), List.of(
            new Bone("right_forearm", 6, 16, 0, 116, -24, 0, List.of(
                    new Box(4, 10, -2, 8, 16, 2, 0, FOREARM),
                    new Box(4.25F, 6.5F, -1.75F, 7.75F, 10, 1.75F, 0, FIST)), List.of(
                    new Bone("right_thumb", 6, 8.5F, -1.75F, -126, 0, 0, List.of(
                            new Box(5, 8, -2.75F, 7, 12, -0.75F, 0,
                                    north(0, 45, 2, 49), south(2, 45, 4, 49), east(4, 45, 6, 49), west(6, 45, 8, 49),
                                    up(8, 45, 10, 47))), List.of())))));

    /** Blockbench {@code left_arm}: the forearm forward, holding the blue clipboard. */
    private static final Bone LEFT_ARM = new Bone("left_arm", -6, 22, 0, 8, 0, 0, List.of(
            new Box(-8, 15, -2, -4, 24, 2, 0, UPPER_ARM)), List.of(
            new Bone("left_forearm", -6, 16, 0, 88, -6, 0, List.of(
                    new Box(-8, 10, -2, -4, 16, 2, 0, FOREARM),
                    new Box(-7.75F, 6.5F, -1.75F, -4.25F, 10, 1.75F, 0, FIST)), List.of(
                    new Bone("clipboard", -6, 8.5F, 0, -25, 0, 0, List.of(
                            new Box(-9, 6.5F, -2.25F, -2, 16.5F, -1.75F, 0,
                                    north(50, 12, 57, 22), south(57, 12, 64, 22), east(0, 22, 0.5F, 32),
                                    west(1, 22, 1.5F, 32), up(2, 22, 9, 22.5F), down(9, 22, 16, 22.5F)),
                            new Box(-6.5F, 15.5F, -2.75F, -4.5F, 17, -1.75F, 0,
                                    north(20, 45, 22, 46.5F), south(22, 45, 24, 46.5F), east(24, 45, 25, 46.5F),
                                    west(25, 45, 26, 46.5F), up(26, 45, 28, 46), down(28, 45, 30, 46))), List.of())))));

    /** The trouser and shoe faces, shared by the legs. */
    private static final Face[] LEG = {
            north(44, 0, 48, 12), south(48, 0, 52, 12), east(52, 0, 56, 12), west(56, 0, 60, 12),
            up(60, 0, 64, 4), down(0, 12, 4, 16)};
    private static final Bone RIGHT_LEG = new Bone("right_leg", 2, 12, 0, 0, 0, 0, List.of(
            new Box(0, 0, -2, 4, 12, 2, 0, LEG)), List.of());
    private static final Bone LEFT_LEG = new Bone("left_leg", -2, 12, 0, 0, 0, 0, List.of(
            new Box(-4, 0, -2, 0, 12, 2, 0, LEG)), List.of());

    /** The model root sits at the vanilla origin, which is Blockbench (0, 24, 0). */
    private static final Bone ROOT = new Bone("root", 0, FEET_Y, 0, 0, 0, 0, List.of(),
            List.of(HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG));

    private final ModelPart head;
    private final ModelPart iris;
    private final ModelPart eyelid;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public DrFleurModel() {
        super(createRoot(), RenderTypes::entityCutout);
        this.head = root.getChild("head");
        ModelPart eye = head.getChild("eye");
        this.iris = eye.getChild("iris");
        this.eyelid = eye.getChild("eyelid");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    /** The parts of the Blockbench model in the vanilla model space. */
    public static ModelPart createRoot() {
        return ROOT.toPart(ROOT);
    }

    /** Head look, unhappy head shake and walking legs as on the vanilla villager, then the eye. */
    @Override
    public void setupAnim(VillagerRenderState state) {
        super.setupAnim(state);
        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        if (state.isUnhappy) {
            head.zRot = 0.3F * Mth.sin(0.45F * state.ageInTicks);
            head.xRot = 0.4F;
        }
        rightLeg.xRot = Mth.cos(state.walkAnimationPos * 0.6662F) * 1.4F * state.walkAnimationSpeed * 0.5F;
        leftLeg.xRot = Mth.cos(state.walkAnimationPos * 0.6662F + Mth.PI) * 1.4F * state.walkAnimationSpeed * 0.5F;

        // A positive yaw turns the face toward model -X and a positive pitch toward model +Y (down),
        // so the iris moves the same way, further toward the player the head turns to.
        iris.x = -IRIS_RANGE * Mth.clamp(state.yRot / IRIS_FULL_YAW, -1, 1);
        iris.y = IRIS_RANGE * Mth.clamp(state.xRot / IRIS_FULL_PITCH, -1, 1);
        boolean blinking = isBlinking(state.ageInTicks);
        iris.visible = !blinking;
        eyelid.visible = blinking;
    }

    /** True for the first {@link #BLINK_TICKS} ticks of every {@link #BLINK_PERIOD_TICKS} ticks of the villager's age. */
    static boolean isBlinking(float ageInTicks) {
        return Mth.positiveModulo(ageInTicks, BLINK_PERIOD_TICKS) < BLINK_TICKS;
    }

    // Blockbench data

    /** A Blockbench face side (its own names: {@code up} is +Y in Blockbench space). */
    private enum Side {
        NORTH(Direction.NORTH, false),
        SOUTH(Direction.SOUTH, false),
        EAST(Direction.WEST, false),
        WEST(Direction.EAST, false),
        UP(Direction.DOWN, true),
        DOWN(Direction.UP, true);

        /** The vanilla polygon that shows this face. x and y flip, so east and west, up and down swap. */
        final Direction vanilla;
        /** Both axes of the up and down faces flip, so their UV rectangle turns by 180 degrees. */
        final boolean turnUv;

        Side(Direction vanilla, boolean turnUv) {
            this.vanilla = vanilla;
            this.turnUv = turnUv;
        }
    }

    /** One Blockbench face: its side and UV rectangle {@code [u1, v1, u2, v2]} in texture pixels. */
    private record Face(Side side, float u1, float v1, float u2, float v2) {
    }

    private static Face north(float u1, float v1, float u2, float v2) {
        return new Face(Side.NORTH, u1, v1, u2, v2);
    }

    private static Face south(float u1, float v1, float u2, float v2) {
        return new Face(Side.SOUTH, u1, v1, u2, v2);
    }

    private static Face east(float u1, float v1, float u2, float v2) {
        return new Face(Side.EAST, u1, v1, u2, v2);
    }

    private static Face west(float u1, float v1, float u2, float v2) {
        return new Face(Side.WEST, u1, v1, u2, v2);
    }

    private static Face up(float u1, float v1, float u2, float v2) {
        return new Face(Side.UP, u1, v1, u2, v2);
    }

    private static Face down(float u1, float v1, float u2, float v2) {
        return new Face(Side.DOWN, u1, v1, u2, v2);
    }

    /** A Blockbench cube from one corner to the other (absolute), grown by {@code inflate}, with its textured faces. */
    private record Box(float fromX, float fromY, float fromZ, float toX, float toY, float toZ, float inflate, Face... faces) {
        /**
         * The vanilla cube in the space of the part at the Blockbench pivot {@code bone}. A vanilla
         * cube computes box UVs, so each polygon then takes the UV rectangle of its face.
         */
        ModelPart.Cube toCube(Bone bone) {
            EnumSet<Direction> directions = EnumSet.noneOf(Direction.class);
            for (Face face : faces) {
                directions.add(face.side().vanilla);
            }
            ModelPart.Cube cube = new ModelPart.Cube(0, 0,
                    bone.x() - toX, bone.y() - toY, fromZ - bone.z(),
                    toX - fromX, toY - fromY, toZ - fromZ,
                    inflate, inflate, inflate, false, TEXTURE_SIZE, TEXTURE_SIZE, directions);
            for (int i = 0; i < cube.polygons.length; i++) {
                ModelPart.Polygon polygon = cube.polygons[i];
                Face face = face(Direction.getApproximateNearest(polygon.normal().x(), polygon.normal().y(), polygon.normal().z()));
                // The polygon constructor puts u1 and v1 where a vanilla box UV has them. For the
                // side faces that is where Blockbench has them too, for up and down it is the
                // opposite corner.
                cube.polygons[i] = face.side().turnUv
                        ? new ModelPart.Polygon(polygon.vertices(), face.u2(), face.v2(), face.u1(), face.v1(),
                                TEXTURE_SIZE, TEXTURE_SIZE, false, face.side().vanilla)
                        : new ModelPart.Polygon(polygon.vertices(), face.u1(), face.v1(), face.u2(), face.v2(),
                                TEXTURE_SIZE, TEXTURE_SIZE, false, face.side().vanilla);
            }
            return cube;
        }

        private Face face(Direction vanilla) {
            for (Face face : faces) {
                if (face.side().vanilla == vanilla) {
                    return face;
                }
            }
            throw new IllegalStateException("no face for " + vanilla);
        }
    }

    /** A Blockbench bone: absolute pivot, rotation in degrees, its cubes and child bones. */
    private record Bone(String name, float x, float y, float z, float xRot, float yRot, float zRot, List<Box> boxes, List<Bone> children) {
        /** The part of this bone under the part of the bone {@code parent}. */
        ModelPart toPart(Bone parent) {
            List<ModelPart.Cube> cubes = new ArrayList<>();
            for (Box box : boxes) {
                cubes.add(box.toCube(this));
            }
            Map<String, ModelPart> parts = new LinkedHashMap<>();
            for (Bone child : children) {
                parts.put(child.name(), child.toPart(this));
            }
            ModelPart part = new ModelPart(cubes, parts);
            PartPose pose = PartPose.offsetAndRotation(parent.x() - x, parent.y() - y, z - parent.z(),
                    -xRot * Mth.DEG_TO_RAD, -yRot * Mth.DEG_TO_RAD, zRot * Mth.DEG_TO_RAD);
            part.setInitialPose(pose);
            part.loadPose(pose);
            return part;
        }
    }

    /**
     * A ring of 12 petal planes ({@code 3x6}, 4 px above the pivot) around the eye's axis at
     * {@code z}, each turned 30 degrees further from {@code firstAngle}, tilted by {@code tilt}.
     */
    private static Bone petalRing(String name, String petal, float z, float tilt, float firstAngle, float bottom, Face front, Face back) {
        List<Bone> petals = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            petals.add(new Bone(petal + i, 0, 30, z, tilt, 0, firstAngle + 30 * i, List.of(
                    new Box(-1.5F, bottom, z, 1.5F, bottom + 6, z, 0, front, back)), List.of()));
        }
        return new Bone(name, 0, 30, z, 0, 0, 0, List.of(), petals);
    }
}
