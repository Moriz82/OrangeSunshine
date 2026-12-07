#version 330

// F1 warp pass (library section 2): UV displacement, then the colour terms that need extra taps at the warped UV.
// Block instance names follow the library legend: W is OsWarp, V is OsView.
// Every fx_ body is an identity in Plan 4 Task 5, so this pass copies InSampler until Tasks 8 to 11 fill them in.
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
} W;

in vec2 texCoord;
out vec4 fragColor;

const float NEAR_PLANE = 0.05;

void main() {
    vec2 uv = texCoord;
    vec2 invSize = vec2(W.InvWidth, W.InvHeight);
    float aspect = W.InvHeight / W.InvWidth;
    float depth = 1.0;
    float handMask = 0.0;
    vec3 worldPos = vec3(0.0);
    int plane = 0;
    float depthLinear = 0.0;
    float centreDepth = 0.0;
    if (W.UseDepth > 0.5) {
        // UseDepth is a uniform, so the derivatives inside fx_plane_of run in uniform control flow.
        depth = texture(DepthSampler, uv).r;
        handMask = fx_hand_mask(texture(HandDepthSampler, uv).r);
        worldPos = fx_world_pos(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac);
        plane = fx_plane_of(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac, invSize);
        depthLinear = fx_linearize(depth, NEAR_PLANE, V.FarPlane);
        centreDepth = fx_linearize(texture(DepthSampler, vec2(0.5)).r, NEAR_PLANE, V.FarPlane);
    }

    uv = fx_visual_drifting(uv, worldPos, W.Time, W.DriftAmp, W.DriftLevel,
            vec4(W.DriftSmall, W.DriftLarge, W.DriftLargeMix, W.DriftPhase), W.FlowAmount, FlowSampler, handMask);
    uv = fx_heat(uv, depth, W.Time, W.HeatAmount, NoiseSampler, handMask);
    uv = fx_object_bend(uv, worldPos, W.Time, W.BendAmount, W.DriftLarge, W.DriftPhase, handMask);
    uv = fx_object_breathe(uv, depthLinear, centreDepth, W.BreatheAmount, W.Time, handMask);
    uv = fx_depth_warp(uv, depthLinear, W.DepthWarp, W.Time, handMask);
    uv = fx_depth_scale(uv, depthLinear, W.NearScale, handMask);
    uv = fx_lens(uv, aspect, W.LensWarp, W.Zoom);
    uv = fx_twist(uv, aspect, W.Time, W.TwistAmount, W.TwistRadius);
    uv = fx_stretch(uv, aspect, W.StretchAmount, W.StretchAngle);
    uv = fx_recede(uv, W.RecedeScale);
    uv = fx_pull(uv, aspect, W.PullAmount, W.PullAngle);
    uv = fx_split(uv, aspect, W.SplitAmount, W.SplitAngle);

    vec4 texel = texture(InSampler, uv);
    vec3 c = texel.rgb;
    c = fx_double_vision(c, uv, InSampler, aspect, W.Time, W.DoubleAlpha, W.DoubleDist, W.DoubleAngle);
    c = fx_vibrate(c, uv, InSampler, aspect, W.Time, W.Vibrate, W.VibrateTaps, W.Seed);
    c = fx_symmetry(c, uv, InSampler, DepthSampler, handMask, worldPos, plane, V.ViewProj, V.InvViewProj,
            V.CameraPosFrac, W.SymAmount, W.SymTileLevel, W.SymAxes);
    c = fx_cubism(c, uv, InSampler, aspect, W.Time, W.CubismAmount, W.CubeSize, W.CubeRot, W.CubeTilt,
            W.CubeOffset, W.CubeGap, W.CubeShade, W.CubeWobblePhase, W.Seed);
    c = fx_orbism(c, uv, InSampler, aspect, W.OrbAmount, W.OrbSize, W.OrbRim, W.OrbOffset, W.Seed);
    fragColor = vec4(c, texel.a);
}
