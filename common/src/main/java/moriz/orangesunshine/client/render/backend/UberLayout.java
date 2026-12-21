package moriz.orangesunshine.client.render.backend;

import java.util.List;

/**
 * Byte offsets of the std140 uniform blocks {@code OsWarp}, {@code OsComposite}, {@code OsTemporal},
 * {@code OsLowRes} and {@code OsView} (library section 3, after the A1 review). Every field is a {@code float}
 * unless its constant says otherwise. {@code UberLayoutTest} checks every offset against the vanilla
 * {@code Std140SizeCalculator}, and {@code ShaderLayoutConsistencyTest} (Task 5) checks the GLSL blocks against
 * {@link #fieldsOf}.
 */
public final class UberLayout {
    public static final int WARP_SIZE = 208;
    public static final int COMPOSITE_SIZE = 336;
    /** 15 floats and one float of padding (ruling P4-R9 N4). */
    public static final int TEMPORAL_SIZE = 64;
    public static final int LOWRES_SIZE = 32;
    public static final int VIEW_SIZE = 144;

    private static final List<String> WARP_FIELDS = List.of(
            "Time", "InvWidth", "InvHeight", "UseDepth", "DriftAmp", "DriftLevel", "DriftSmall", "DriftLarge",
            "DriftLargeMix", "DriftPhase", "FlowAmount", "HeatAmount", "BendAmount", "BreatheAmount", "DoubleAlpha",
            "DoubleDist", "DoubleAngle", "Vibrate", "VibrateTaps", "SymAmount", "SymTileLevel", "SymAxes",
            "CubismAmount", "CubeSize", "CubeRot", "CubeTilt", "CubeOffset", "CubeGap", "CubeShade", "CubeWobblePhase",
            "OrbAmount", "OrbSize", "OrbRim", "OrbOffset", "DepthWarp", "NearScale", "LensWarp", "Zoom", "TwistAmount",
            "TwistRadius", "StretchAmount", "StretchAngle", "RecedeScale", "PullAmount", "PullAngle", "SplitAmount",
            "SplitAngle", "Seed", "BreatheTarget");
    private static final List<String> COMPOSITE_FIELDS = List.of(
            "Time", "InvWidth", "InvHeight", "UseDepth", "TintColor", "ShiftAmount", "ShiftPhase", "ShiftSpatial",
            "ShiftScaleLevel", "ShiftSat", "Enhance", "Contrast", "Darken", "CoolTint", "GreyLift", "Exposure",
            "ReplaceAmount", "ReplaceFrom", "ReplaceTo", "Inversion", "TintAmount", "Haze", "HazeFar", "BlackLift",
            "GeoLevel", "GeoAlpha", "GeoStyle", "GeoPhase", "GeoCell", "GeoAngle", "GeoHuePhase", "WhiteOut",
            "PatternAmount", "PatternSizeLevel", "PatternHue", "PatternLine", "PatternMorphPhase", "RecursionAmount",
            "RecursionScale", "RecursionPhase", "RecursionTwist", "RecursionDisc", "Glare", "StreakGain", "StreakLen",
            "RingRadius", "RingGain", "FringeOffset", "ChromaAmount", "AfterStrength", "AfterEdge", "AcuityBlur",
            "FocusDepth", "FocusBand", "EdgeKeep", "AcuitySat", "Sharpen", "Bumpy", "SharpSat", "LiquidAmount",
            "RadialBlur", "RadialStart", "DiscLevel", "EdgeMix", "SceneDim", "CentreDark", "InternalAlpha",
            "InternalLevel", "Vignette", "Seed", "WorldVis", "BtStyle", "BtPhase", "BtPhaseT", "BtTime", "BtBright",
            "BeingAlpha", "TunnelPhase", "TunnelAngle", "BtHue", "BtEdge");
    private static final List<String> TEMPORAL_FIELDS = List.of(
            "TracerWeight", "TracerHue", "HoldMix", "DitherSeed", "Time", "InvWidth", "InvHeight", "SliceAmount",
            "SliceCount", "SliceAngle", "SliceOffset", "SliceDelayed", "SliceStep", "SliceFringe", "Seed");
    private static final List<String> LOWRES_FIELDS = List.of(
            "InvWidth", "InvHeight", "BlurDirX", "BlurDirY", "Threshold", "AfterDecay", "AfterInject", "AfterMotion");
    private static final List<String> VIEW_FIELDS = List.of(
            "ViewProj", "InvViewProj", "CameraPosFrac", "FarPlane");

    private UberLayout() {
    }

    /**
     * The GLSL field names of {@code block} ({@code "OsWarp"}, {@code "OsComposite"}, {@code "OsTemporal"},
     * {@code "OsLowRes"} or {@code "OsView"}) in offset order. {@code TintColor} is one {@code vec4} field. The
     * padding slot of {@code OsTemporal} is not listed.
     */
    public static List<String> fieldsOf(String block) {
        return switch (block) {
            case "OsWarp" -> WARP_FIELDS;
            case "OsComposite" -> COMPOSITE_FIELDS;
            case "OsTemporal" -> TEMPORAL_FIELDS;
            case "OsLowRes" -> LOWRES_FIELDS;
            case "OsView" -> VIEW_FIELDS;
            default -> throw new IllegalArgumentException("unknown uniform block " + block);
        };
    }

    /** {@code OsWarp} (F1, 48 floats). */
    public static final class Warp {
        public static final int TIME = 0;
        public static final int INV_WIDTH = 4;
        public static final int INV_HEIGHT = 8;
        public static final int USE_DEPTH = 12;
        public static final int DRIFT_AMP = 16;
        public static final int DRIFT_LEVEL = 20;
        public static final int DRIFT_SMALL = 24;
        public static final int DRIFT_LARGE = 28;
        public static final int DRIFT_LARGE_MIX = 32;
        public static final int DRIFT_PHASE = 36;
        public static final int FLOW_AMOUNT = 40;
        public static final int HEAT_AMOUNT = 44;
        public static final int BEND_AMOUNT = 48;
        public static final int BREATHE_AMOUNT = 52;
        public static final int DOUBLE_ALPHA = 56;
        public static final int DOUBLE_DIST = 60;
        public static final int DOUBLE_ANGLE = 64;
        public static final int VIBRATE = 68;
        public static final int VIBRATE_TAPS = 72;
        public static final int SYM_AMOUNT = 76;
        public static final int SYM_TILE_LEVEL = 80;
        public static final int SYM_AXES = 84;
        public static final int CUBISM_AMOUNT = 88;
        public static final int CUBE_SIZE = 92;
        public static final int CUBE_ROT = 96;
        public static final int CUBE_TILT = 100;
        public static final int CUBE_OFFSET = 104;
        public static final int CUBE_GAP = 108;
        public static final int CUBE_SHADE = 112;
        public static final int CUBE_WOBBLE_PHASE = 116;
        public static final int ORB_AMOUNT = 120;
        public static final int ORB_SIZE = 124;
        public static final int ORB_RIM = 128;
        public static final int ORB_OFFSET = 132;
        public static final int DEPTH_WARP = 136;
        public static final int NEAR_SCALE = 140;
        public static final int LENS_WARP = 144;
        public static final int ZOOM = 148;
        public static final int TWIST_AMOUNT = 152;
        public static final int TWIST_RADIUS = 156;
        public static final int STRETCH_AMOUNT = 160;
        public static final int STRETCH_ANGLE = 164;
        public static final int RECEDE_SCALE = 168;
        public static final int PULL_AMOUNT = 172;
        public static final int PULL_ANGLE = 176;
        public static final int SPLIT_AMOUNT = 180;
        public static final int SPLIT_ANGLE = 184;
        public static final int SEED = 188;
        /** Ruling P4-R15 (3): the eased crosshair distance in blocks that {@code object_activation} breathes around. */
        public static final int BREATHE_TARGET = 192;

        private Warp() {
        }
    }

    /** {@code OsComposite} (F2, 84 floats). */
    public static final class Composite {
        public static final int TIME = 0;
        public static final int INV_WIDTH = 4;
        public static final int INV_HEIGHT = 8;
        public static final int USE_DEPTH = 12;
        /** {@code vec4}, floats 4 to 7. */
        public static final int TINT_COLOR = 16;
        public static final int SHIFT_AMOUNT = 32;
        public static final int SHIFT_PHASE = 36;
        public static final int SHIFT_SPATIAL = 40;
        public static final int SHIFT_SCALE_LEVEL = 44;
        public static final int SHIFT_SAT = 48;
        public static final int ENHANCE = 52;
        public static final int CONTRAST = 56;
        public static final int DARKEN = 60;
        public static final int COOL_TINT = 64;
        public static final int GREY_LIFT = 68;
        public static final int EXPOSURE = 72;
        public static final int REPLACE_AMOUNT = 76;
        public static final int REPLACE_FROM = 80;
        public static final int REPLACE_TO = 84;
        public static final int INVERSION = 88;
        public static final int TINT_AMOUNT = 92;
        public static final int HAZE = 96;
        public static final int HAZE_FAR = 100;
        public static final int BLACK_LIFT = 104;
        public static final int GEO_LEVEL = 108;
        public static final int GEO_ALPHA = 112;
        public static final int GEO_STYLE = 116;
        public static final int GEO_PHASE = 120;
        public static final int GEO_CELL = 124;
        public static final int GEO_ANGLE = 128;
        public static final int GEO_HUE_PHASE = 132;
        public static final int WHITE_OUT = 136;
        public static final int PATTERN_AMOUNT = 140;
        public static final int PATTERN_SIZE_LEVEL = 144;
        public static final int PATTERN_HUE = 148;
        public static final int PATTERN_LINE = 152;
        public static final int PATTERN_MORPH_PHASE = 156;
        public static final int RECURSION_AMOUNT = 160;
        public static final int RECURSION_SCALE = 164;
        public static final int RECURSION_PHASE = 168;
        public static final int RECURSION_TWIST = 172;
        public static final int RECURSION_DISC = 176;
        public static final int GLARE = 180;
        public static final int STREAK_GAIN = 184;
        public static final int STREAK_LEN = 188;
        public static final int RING_RADIUS = 192;
        public static final int RING_GAIN = 196;
        public static final int FRINGE_OFFSET = 200;
        public static final int CHROMA_AMOUNT = 204;
        public static final int AFTER_STRENGTH = 208;
        public static final int AFTER_EDGE = 212;
        public static final int ACUITY_BLUR = 216;
        public static final int FOCUS_DEPTH = 220;
        public static final int FOCUS_BAND = 224;
        public static final int EDGE_KEEP = 228;
        public static final int ACUITY_SAT = 232;
        public static final int SHARPEN = 236;
        public static final int BUMPY = 240;
        public static final int SHARP_SAT = 244;
        public static final int LIQUID_AMOUNT = 248;
        public static final int RADIAL_BLUR = 252;
        public static final int RADIAL_START = 256;
        public static final int DISC_LEVEL = 260;
        public static final int EDGE_MIX = 264;
        public static final int SCENE_DIM = 268;
        public static final int CENTRE_DARK = 272;
        public static final int INTERNAL_ALPHA = 276;
        public static final int INTERNAL_LEVEL = 280;
        public static final int VIGNETTE = 284;
        public static final int SEED = 288;
        public static final int WORLD_VIS = 292;
        public static final int BT_STYLE = 296;
        public static final int BT_PHASE = 300;
        public static final int BT_PHASE_T = 304;
        public static final int BT_TIME = 308;
        public static final int BT_BRIGHT = 312;
        public static final int BEING_ALPHA = 316;
        public static final int TUNNEL_PHASE = 320;
        public static final int TUNNEL_ANGLE = 324;
        public static final int BT_HUE = 328;
        public static final int BT_EDGE = 332;

        private Composite() {
        }
    }

    /** {@code OsTemporal} (F3, 15 floats and padding). */
    public static final class Temporal {
        public static final int TRACER_WEIGHT = 0;
        public static final int TRACER_HUE = 4;
        public static final int HOLD_MIX = 8;
        public static final int DITHER_SEED = 12;
        public static final int TIME = 16;
        public static final int INV_WIDTH = 20;
        public static final int INV_HEIGHT = 24;
        public static final int SLICE_AMOUNT = 28;
        public static final int SLICE_COUNT = 32;
        public static final int SLICE_ANGLE = 36;
        public static final int SLICE_OFFSET = 40;
        public static final int SLICE_DELAYED = 44;
        public static final int SLICE_STEP = 48;
        public static final int SLICE_FRINGE = 52;
        public static final int SEED = 56;

        private Temporal() {
        }
    }

    /** {@code OsLowRes} (L1 to L4, 8 floats). */
    public static final class LowRes {
        public static final int INV_WIDTH = 0;
        public static final int INV_HEIGHT = 4;
        public static final int BLUR_DIR_X = 8;
        public static final int BLUR_DIR_Y = 12;
        public static final int THRESHOLD = 16;
        public static final int AFTER_DECAY = 20;
        public static final int AFTER_INJECT = 24;
        public static final int AFTER_MOTION = 28;

        private LowRes() {
        }
    }

    /** {@code OsView} (F1 and F2 while {@code UseDepth} is 1). */
    public static final class View {
        /** {@code mat4}, camera-relative, column-major. */
        public static final int VIEW_PROJ = 0;
        /** {@code mat4}, the inverse of {@code ViewProj}. */
        public static final int INV_VIEW_PROJ = 64;
        /** {@code vec3}: the camera position floor-modulo 60 blocks. */
        public static final int CAMERA_POS_FRAC = 128;
        /** Packed into the fourth float of the {@code CameraPosFrac} slot (std140). */
        public static final int FAR_PLANE = 140;

        private View() {
        }
    }
}
