#version 330

// F2 composite pass (library section 2): colour, surface recolour, overlays, acuity, blur mix, radial blur, edges,
// recursion and the breakthrough layer. Block instance names follow the library legend: C is OsComposite, V is OsView.
// Every fx_ body is an identity in Plan 4 Task 5, so this pass copies InSampler until Tasks 8 to 11 fill them in.
#moj_import <orangesunshine:fx/common.glsl>
#moj_import <orangesunshine:fx/world.glsl>
#moj_import <orangesunshine:fx/colour.glsl>
#moj_import <orangesunshine:fx/patterning.glsl>
#moj_import <orangesunshine:fx/geometry.glsl>
#moj_import <orangesunshine:fx/internal.glsl>
#moj_import <orangesunshine:fx/recursion.glsl>
#moj_import <orangesunshine:fx/edges.glsl>
#moj_import <orangesunshine:fx/chroma.glsl>
#moj_import <orangesunshine:fx/liquid.glsl>
#moj_import <orangesunshine:fx/acuity.glsl>
#moj_import <orangesunshine:fx/blur_mix.glsl>
#moj_import <orangesunshine:fx/diffraction.glsl>
#moj_import <orangesunshine:fx/after.glsl>
#moj_import <orangesunshine:fx/radial_blur.glsl>
#moj_import <orangesunshine:fx/vignette.glsl>
#moj_import <orangesunshine:fx/breakthrough.glsl>
#moj_import <orangesunshine:fx/being.glsl>

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D HandDepthSampler;
uniform sampler2D BlurSampler;
uniform sampler2D AfterSampler;

layout(std140) uniform OsView {
    mat4 ViewProj;
    mat4 InvViewProj;
    vec3 CameraPosFrac;
    float FarPlane;
} V;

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

in vec2 texCoord;
out vec4 fragColor;

const float NEAR_PLANE = 0.05;

void main() {
    vec2 uv = texCoord;
    vec2 invSize = vec2(C.InvWidth, C.InvHeight);
    float aspect = C.InvHeight / C.InvWidth;
    float depth = 1.0;
    float handMask = 0.0;
    vec3 worldPos = vec3(0.0);
    int plane = 0;
    float depthLinear = 0.0;
    float centreDepth = 0.0;
    if (C.UseDepth > 0.5) {
        // UseDepth is a uniform, so the derivatives inside fx_plane_of run in uniform control flow.
        depth = texture(DepthSampler, uv).r;
        handMask = fx_hand_mask(texture(HandDepthSampler, uv).r);
        worldPos = fx_world_pos(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac);
        plane = fx_plane_of(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac, invSize);
        depthLinear = fx_linearize(depth, NEAR_PLANE, V.FarPlane);
        centreDepth = fx_linearize(texture(DepthSampler, vec2(0.5)).r, NEAR_PLANE, V.FarPlane);
    }

    vec4 texel = texture(InSampler, uv);
    vec3 c = texel.rgb;
    vec3 blurC = texture(BlurSampler, uv).rgb;
    // Local luminance variance for the geometry overlay and the patterning mask.
    float variance = fx_variance(uv, InSampler, invSize);
    float luma = fx_luma(c);

    c = fx_colour(c, worldPos, C.UseDepth, C.ShiftAmount, C.ShiftPhase, C.ShiftSpatial, C.ShiftScaleLevel, C.ShiftSat,
            C.Enhance, C.Contrast, C.Darken, C.CoolTint, C.GreyLift, C.Exposure);
    c = fx_colour_replace(c, C.ReplaceAmount, C.ReplaceFrom, C.ReplaceTo, C.Inversion);
    c = fx_colour_tint(c, C.TintColor, C.TintAmount);
    c = fx_haze(c, blurC, depthLinear, C.Haze, C.HazeFar, C.BlackLift);
    c = fx_patterning(c, worldPos, plane, variance, handMask, C.PatternAmount, C.PatternSizeLevel, C.PatternHue,
            C.PatternLine, C.PatternMorphPhase);

    vec4 geo = fx_geometry(uv, aspect, worldPos, C.UseDepth, variance, luma, C.GeoLevel, C.GeoAlpha, C.GeoStyle,
            C.GeoPhase, C.GeoCell, C.GeoAngle, C.GeoHuePhase, C.WhiteOut, C.Seed);
    c = mix(c, geo.rgb, geo.a);

    c = fx_recursion(c, uv, InSampler, aspect, C.RecursionAmount, C.RecursionScale, C.RecursionPhase,
            C.RecursionTwist, C.RecursionDisc);
    c = fx_diffraction(c, uv, InSampler, BlurSampler, aspect, C.Glare, C.StreakGain, C.StreakLen, C.RingRadius,
            C.RingGain, C.FringeOffset);
    c = fx_chroma(c, uv, InSampler, aspect, C.ChromaAmount);
    c = fx_after(c, uv, AfterSampler, invSize, C.AfterStrength, C.AfterEdge);
    c = fx_acuity(c, uv, InSampler, BlurSampler, invSize, C.Sharpen, C.Bumpy, C.SharpSat);
    c = fx_blur_mix(c, blurC, uv, InSampler, depthLinear, invSize, C.AcuityBlur, C.FocusDepth, C.FocusBand,
            C.EdgeKeep, C.AcuitySat);
    c = fx_liquid(c, uv, InSampler, BlurSampler, worldPos, C.UseDepth, invSize, C.LiquidAmount, C.EdgeKeep, C.Time);
    c = fx_radial_blur(c, uv, InSampler, aspect, C.RadialBlur, C.RadialStart);
    c = fx_disconnection(c, uv, InSampler, invSize, aspect, C.DiscLevel, C.EdgeMix, C.SceneDim, C.CentreDark,
            C.TunnelAngle);
    c = fx_internal(c, uv, aspect, C.Time, C.InternalAlpha, C.InternalLevel, C.Seed);
    c = fx_vignette(c, uv, aspect, C.Vignette);

    // Breakthrough layer: style content and the procedural being, mixed over the world by 1 - WorldVis.
    vec4 layer = fx_breakthrough(uv, worldPos, C.BtStyle, C.BtPhase, C.BtPhaseT, C.BtTime, C.BtBright, C.BtHue,
            C.BtEdge, C.TunnelPhase, C.TunnelAngle, aspect, C.Seed);
    vec4 being = fx_being(uv, aspect, C.BtTime, C.BeingAlpha, C.BtStyle, C.Seed);
    layer = vec4(mix(layer.rgb, being.rgb, being.a), max(layer.a, being.a));
    c = mix(c, layer.rgb, layer.a * (1.0 - C.WorldVis));
    fragColor = vec4(c, texel.a);
}
