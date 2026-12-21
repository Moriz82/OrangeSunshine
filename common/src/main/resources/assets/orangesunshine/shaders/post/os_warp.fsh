#version 330

// F1 warp pass (library section 2): UV displacement, then the colour terms that need extra taps at the warped UV.
// Block instance names follow the library legend: W is OsWarp, V is OsView.
// The UV terms run as a chain, so they compose. Alpha carries the cubism gap mask (1 in a gap between cards).
#moj_import <orangesunshine:fx/common.glsl>
#moj_import <orangesunshine:fx/world.glsl>
#moj_import <orangesunshine:fx/visual_drifting.glsl>
#moj_import <orangesunshine:fx/heat.glsl>
#moj_import <orangesunshine:fx/double_vision.glsl>
#moj_import <orangesunshine:fx/symmetry.glsl>
#moj_import <orangesunshine:fx/cells.glsl>
#moj_import <orangesunshine:fx/twist.glsl>
#moj_import <orangesunshine:fx/depth_warp.glsl>
#moj_import <orangesunshine:fx/lens.glsl>

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D HandDepthSampler;
uniform sampler2D NoiseSampler;
uniform sampler2D FlowSampler;

layout(std140) uniform OsView {
    mat4 ViewProj;
    mat4 InvViewProj;
    vec3 CameraPosFrac;
    float FarPlane;
} V;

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

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 uv = texCoord;
    vec2 invSize = vec2(W.InvWidth, W.InvHeight);
    float aspect = W.InvHeight / W.InvWidth;
    float depth = 1.0;
    float handMask = 0.0;
    float keepMask = 0.0;
    vec3 worldPos = vec3(0.0);
    float depthLinear = 0.0;
    float centreDepth = 0.0;
    if (W.UseDepth > 0.5) {
        depth = texture(DepthSampler, uv).r;
        handMask = fx_hand_mask(texture(HandDepthSampler, uv).r);
        // Surface terms leave the hand and the sky alone (library section 1).
        keepMask = max(handMask, fx_sky_mask(depth));
        worldPos = fx_world_pos(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac);
        depthLinear = fx_linearize(depth, FX_NEAR_PLANE, V.FarPlane);
        centreDepth = fx_linearize(texture(DepthSampler, vec2(0.5)).r, FX_NEAR_PLANE, V.FarPlane);
    }

    uv = fx_visual_drifting(uv, worldPos, W.Time, W.DriftAmp, W.DriftLevel,
            vec4(W.DriftSmall, W.DriftLarge, W.DriftLargeMix, W.DriftPhase), W.FlowAmount, FlowSampler, InSampler,
            invSize, aspect, keepMask);
    uv = fx_heat(uv, depth, W.Time, W.HeatAmount, NoiseSampler, handMask);
    uv = fx_object_bend(uv, worldPos, aspect, W.BendAmount, W.DriftLarge, W.DriftPhase, keepMask);
    uv = fx_object_breathe(uv, depthLinear, centreDepth, W.BreatheAmount, W.Time, keepMask);
    uv = fx_depth_warp(uv, depthLinear, centreDepth, W.DepthWarp, aspect, W.Time, DepthSampler, V.FarPlane, keepMask);
    uv = fx_depth_scale(uv, W.NearScale, DepthSampler, V.FarPlane, keepMask);
    uv = fx_lens(uv, aspect, W.LensWarp, W.Zoom);
    uv = fx_twist(uv, aspect, W.Time, W.TwistAmount, W.TwistRadius);
    uv = fx_stretch(uv, aspect, W.StretchAmount, W.StretchAngle);
    uv = fx_recede(uv, W.RecedeScale);
    uv = fx_pull(uv, aspect, W.PullAmount, W.PullAngle);
    uv = fx_split(uv, aspect, W.SplitAmount, W.SplitAngle);
    uv = fx_vibrate_uv(uv, aspect, W.Time, W.Vibrate);
    vec4 cube = fx_cubism(uv, aspect, W.CubismAmount, W.CubeSize, W.CubeRot, W.CubeTilt, W.CubeOffset, W.CubeGap,
            W.CubeShade, W.CubeWobblePhase, W.Seed);
    uv = cube.xy;
    vec3 orb = fx_orbism(uv, aspect, W.OrbAmount, W.OrbSize, W.OrbRim, W.OrbOffset, W.Seed);
    uv = orb.xy;

    vec3 c = texture(InSampler, uv).rgb;
    c = fx_double_vision(c, uv, InSampler, aspect, W.Time, W.DoubleAlpha, W.DoubleDist, W.DoubleAngle);
    c = fx_vibrate(c, uv, InSampler, aspect, W.Time, W.Vibrate, W.VibrateTaps, W.Seed);
    if (W.SymAmount > 0.0) {
        // SymAmount is a uniform, so the plane derivatives run in uniform control flow. The world position is read
        // again at the warped uv, so the mirror lattice stays on the surface the pixel now shows.
        vec3 symPos = fx_world_pos(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac);
        int plane = fx_plane_of(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac, invSize);
        float symDepth = texture(DepthSampler, uv).r;
        float symKeep = max(fx_hand_mask(texture(HandDepthSampler, uv).r), max(handMask, fx_sky_mask(symDepth)));
        c = fx_symmetry(c, uv, InSampler, DepthSampler, HandDepthSampler, symKeep, symPos, plane, V.ViewProj,
                V.InvViewProj, V.CameraPosFrac, W.SymAmount, W.SymTileLevel, W.SymAxes);
    }
    float gap = cube.z;
    c *= cube.w * orb.z;
    // A gap between cards is dark, never pure black (library visual/environmental_cubism).
    c = mix(c, c * 0.1, gap);
    fragColor = vec4(c, gap);
}
