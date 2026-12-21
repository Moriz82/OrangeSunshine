#version 330

// REDUCED quality (library section 2): one pass with no depth, no quarter-resolution chain and no History.
// It declares OsWarp, OsComposite and OsTemporal and no OsView. The three blocks share field names (Time, InvWidth,
// InvHeight, Seed), so each one has an instance name: W is OsWarp, C is OsComposite, T is OsTemporal (library legend).
// Surface-anchored terms (symmetry, patterning, world-phase shift, depth parallax) are off here, so worldPos is
// vec3(0.0), UseDepth is 0 and handMask is 0. Drifting reads a screen-space stand-in for the world position, so it
// becomes a screen term here.
#moj_import <orangesunshine:fx/common.glsl>
#moj_import <orangesunshine:fx/world.glsl>
#moj_import <orangesunshine:fx/visual_drifting.glsl>
#moj_import <orangesunshine:fx/heat.glsl>
#moj_import <orangesunshine:fx/double_vision.glsl>
#moj_import <orangesunshine:fx/slicing.glsl>
#moj_import <orangesunshine:fx/cells.glsl>
#moj_import <orangesunshine:fx/twist.glsl>
#moj_import <orangesunshine:fx/colour.glsl>
#moj_import <orangesunshine:fx/radial_blur.glsl>
#moj_import <orangesunshine:fx/chroma.glsl>
#moj_import <orangesunshine:fx/vignette.glsl>
#moj_import <orangesunshine:fx/breakthrough.glsl>
#moj_import <orangesunshine:fx/being.glsl>

uniform sampler2D InSampler;
uniform sampler2D FlowSampler;

layout(std140) uniform OsWarp {
    float Time;
    float InvWidth;
    float InvHeight;
    float UseDepth;
    float DriftAmp;
    float DriftLevel;
    float DriftSmall;
    float DriftLarge;
    float DriftLargeMix;
    float DriftPhase;
    float FlowAmount;
    float HeatAmount;
    float BendAmount;
    float BreatheAmount;
    float DoubleAlpha;
    float DoubleDist;
    float DoubleAngle;
    float Vibrate;
    float VibrateTaps;
    float SymAmount;
    float SymTileLevel;
    float SymAxes;
    float CubismAmount;
    float CubeSize;
    float CubeRot;
    float CubeTilt;
    float CubeOffset;
    float CubeGap;
    float CubeShade;
    float CubeWobblePhase;
    float OrbAmount;
    float OrbSize;
    float OrbRim;
    float OrbOffset;
    float DepthWarp;
    float NearScale;
    float LensWarp;
    float Zoom;
    float TwistAmount;
    float TwistRadius;
    float StretchAmount;
    float StretchAngle;
    float RecedeScale;
    float PullAmount;
    float PullAngle;
    float SplitAmount;
    float SplitAngle;
    float Seed;
    float BreatheTarget;
} W;

layout(std140) uniform OsComposite {
    float Time;
    float InvWidth;
    float InvHeight;
    float UseDepth;
    vec4 TintColor;
    float ShiftAmount;
    float ShiftPhase;
    float ShiftSpatial;
    float ShiftScaleLevel;
    float ShiftSat;
    float Enhance;
    float Contrast;
    float Darken;
    float CoolTint;
    float GreyLift;
    float Exposure;
    float ReplaceAmount;
    float ReplaceFrom;
    float ReplaceTo;
    float Inversion;
    float TintAmount;
    float Haze;
    float HazeFar;
    float BlackLift;
    float GeoLevel;
    float GeoAlpha;
    float GeoStyle;
    float GeoPhase;
    float GeoCell;
    float GeoAngle;
    float GeoHuePhase;
    float WhiteOut;
    float PatternAmount;
    float PatternSizeLevel;
    float PatternHue;
    float PatternLine;
    float PatternMorphPhase;
    float RecursionAmount;
    float RecursionScale;
    float RecursionPhase;
    float RecursionTwist;
    float RecursionDisc;
    float Glare;
    float StreakGain;
    float StreakLen;
    float RingRadius;
    float RingGain;
    float FringeOffset;
    float ChromaAmount;
    float AfterStrength;
    float AfterEdge;
    float AcuityBlur;
    float FocusDepth;
    float FocusBand;
    float EdgeKeep;
    float AcuitySat;
    float Sharpen;
    float Bumpy;
    float SharpSat;
    float LiquidAmount;
    float RadialBlur;
    float RadialStart;
    float DiscLevel;
    float EdgeMix;
    float SceneDim;
    float CentreDark;
    float InternalAlpha;
    float InternalLevel;
    float Vignette;
    float Seed;
    float WorldVis;
    float BtStyle;
    float BtPhase;
    float BtPhaseT;
    float BtTime;
    float BtBright;
    float BeingAlpha;
    float TunnelPhase;
    float TunnelAngle;
    float BtHue;
    float BtEdge;
} C;

layout(std140) uniform OsTemporal {
    float TracerWeight;
    float TracerHue;
    float HoldMix;
    float DitherSeed;
    float Time;
    float InvWidth;
    float InvHeight;
    float SliceAmount;
    float SliceCount;
    float SliceAngle;
    float SliceOffset;
    float SliceDelayed;
    float SliceStep;
    float SliceFringe;
    float Seed;
} T;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 uv = texCoord;
    vec2 invSize = vec2(W.InvWidth, W.InvHeight);
    float aspect = W.InvHeight / W.InvWidth;
    vec3 worldPos = vec3(0.0);
    float handMask = 0.0;

    // A screen-space stand-in for the world position: 6 blocks per screen height, so a pixel covers 6 / height blocks.
    vec3 screenPos = vec3(uv.x * aspect, uv.y, 0.0) * 6.0;
    uv += fx_visual_drifting(uv, screenPos, 6.0 * invSize.y, W.DriftAmp, W.DriftLevel,
            vec4(W.DriftSmall, W.DriftLarge, W.DriftLargeMix, W.DriftPhase), InSampler, invSize, aspect, handMask);
    uv = fx_slicing_offset(uv, aspect, T.Time, T.SliceAmount, T.SliceCount, T.SliceAngle, T.SliceOffset,
            T.SliceStep, T.Seed);
    uv = fx_twist(uv, aspect, W.Time, W.TwistAmount, W.TwistRadius);
    uv = fx_stretch(uv, aspect, W.StretchAmount, W.StretchAngle);
    uv = fx_recede(uv, W.RecedeScale);
    uv = fx_pull(uv, aspect, W.PullAmount, W.PullAngle);
    uv = fx_split(uv, aspect, W.SplitAmount, W.SplitAngle);
    uv = fx_vibrate_uv(uv, aspect, W.Time, W.Vibrate);
    vec4 cube = fx_cubism(uv, aspect, W.CubismAmount, W.CubeSize, W.CubeRot, W.CubeTilt, W.CubeOffset, W.CubeGap,
            W.CubeShade, W.CubeWobblePhase, W.Seed);
    uv = cube.xy;
    // REDUCED binds no noise texture, so the underwater wobble reads its noise from the flow map (ruling P4-R15, I15).
    uv = fx_water_wobble(uv, W.Time, W.FlowAmount, FlowSampler);
    uv = fx_mirror_uv(uv);

    vec3 c;
    if (W.FlowAmount > 0.0) {
        float weightA;
        vec4 flow = fx_flow_uv(uv, W.Time, W.FlowAmount, FlowSampler, aspect, weightA);
        c = fx_double_scene(flow.xy, InSampler, aspect, W.Time, W.DoubleAlpha, W.DoubleDist, W.DoubleAngle) * weightA
                + fx_double_scene(flow.zw, InSampler, aspect, W.Time, W.DoubleAlpha, W.DoubleDist, W.DoubleAngle)
                * (1.0 - weightA);
    } else {
        c = fx_double_scene(uv, InSampler, aspect, W.Time, W.DoubleAlpha, W.DoubleDist, W.DoubleAngle);
    }
    if (W.Vibrate > 0.0 && W.VibrateTaps > 1.0) {
        c = fx_vibrate(c, fx_double_scene(fx_vibrate_back(uv, aspect, W.Time, W.Vibrate), InSampler, aspect, W.Time,
                W.DoubleAlpha, W.DoubleDist, W.DoubleAngle), W.Vibrate, W.VibrateTaps);
    }
    c *= cube.w;
    c = mix(c, c * 0.1, cube.z);

    c = fx_colour(c, worldPos, 0.0, C.ShiftAmount, C.ShiftPhase, C.ShiftSpatial, C.ShiftScaleLevel, C.ShiftSat,
            C.Enhance, C.Contrast, C.Darken, C.CoolTint, C.GreyLift, C.Exposure);
    c = fx_colour_replace(c, C.ReplaceAmount, C.ReplaceFrom, C.ReplaceTo, C.Inversion);
    c = fx_colour_tint(c, C.TintColor, C.TintAmount);
    c = fx_radial_blur(c, uv, InSampler, aspect, C.RadialBlur, C.RadialStart);
    c = fx_chroma(c, uv, InSampler, aspect, C.ChromaAmount);
    c = fx_vignette(c, uv, aspect, C.Vignette);

    vec4 layer = fx_breakthrough(uv, worldPos, C.BtStyle, C.BtPhase, C.BtPhaseT, C.BtTime, C.BtBright, C.BtHue,
            C.BtEdge, C.TunnelPhase, C.TunnelAngle, aspect, C.Seed);
    vec4 being = fx_being(uv, aspect, C.BtTime, C.BeingAlpha, C.BtStyle, C.Seed);
    layer = vec4(mix(layer.rgb, being.rgb, being.a), max(layer.a, being.a));
    c = mix(c, layer.rgb, layer.a * (1.0 - C.WorldVis));
    fragColor = vec4(c, texture(InSampler, uv).a);
}
