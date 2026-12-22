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
uniform sampler2D SceneSampler;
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

// What a pixel shows: the source uv after every term, the uv after the screen terms alone, and whether the depth and
// surface terms apply to it (they never do on the hand).
struct Shown {
    vec2 source;
    vec2 screen;
    bool world;
};

// The scene colour of a pixel, `shift` away for the copies of double vision, vibration and flow. The hand stays where the
// screen terms put it, so a copy that meets it there shows it unmoved. A source under the hand is read from
// SceneSampler, the picture before the hand was drawn (ruling P4-R25, B2). Every other tap reads InSampler, which also
// has the screen overlays.
vec3 os_tap(Shown p, vec2 shift, vec2 invSize) {
    vec2 at = fx_mirror_uv(p.source + shift);
    if (p.world) {
        vec2 copyAt = fx_mirror_uv(p.screen + shift);
        if (shift != vec2(0.0) && textureLod(HandDepthSampler, copyAt, 0.0).r < 1.0) {
            at = copyAt;
        } else if (fx_hand_near(at, HandDepthSampler, invSize)) {
            return textureLod(SceneSampler, at, 0.0).rgb;
        }
    }
    return textureLod(InSampler, at, 0.0).rgb;
}

// os_tap through double vision (ruling P4-R15, I13). Every scene tap of the pass uses it.
vec3 os_scene(Shown p, vec2 shift, vec2 invSize, float aspect) {
    if (W.DoubleAlpha <= 0.0 || W.DoubleDist <= 0.0) {
        return os_tap(p, shift, invSize);
    }
    vec4 copies = fx_double_uv(shift, aspect, W.Time, W.DoubleAlpha, W.DoubleDist, W.DoubleAngle);
    return mix(os_tap(p, copies.xy, invSize), os_tap(p, copies.zw, invSize), W.DoubleAlpha);
}

void main() {
    vec2 uv = texCoord;
    vec2 invSize = vec2(W.InvWidth, W.InvHeight);
    float aspect = W.InvHeight / W.InvWidth;

    // 1. Screen terms move the view first (ruling P4-R15, I2), so the surface terms below read the depth, hand and
    // world position of the surface each pixel then shows.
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
    uv = fx_heat(uv, W.Time, W.HeatAmount, NoiseSampler);
    uv = fx_water_wobble(uv, W.Time, W.FlowAmount, NoiseSampler);
    uv = fx_mirror_uv(uv);

    // 2. Depth and surface terms at the shown surface. None moves a hand pixel, and none makes a world pixel show the
    // hand (I1). They read the world behind the hand, so the hand does not change them (ruling P4-R25, B2).
    float keepMask = 0.0;
    Shown shown = Shown(uv, uv, false);
    if (W.UseDepth > 0.5) {
        float handMask = fx_hand_mask(texture(HandDepthSampler, uv).r);
        vec2 g = uv;
        g = fx_depth_scale(g, W.NearScale, DepthSampler, V.FarPlane, handMask);
        g = fx_depth_warp(g, W.DepthWarp, aspect, W.Time, DepthSampler, V.FarPlane, handMask);
        g = fx_object_breathe(g, W.BreatheTarget, W.BreatheAmount, W.Time, DepthSampler, V.FarPlane, handMask);
        g = fx_mirror_uv(g);
        float depth = texture(DepthSampler, g).r;
        keepMask = max(handMask, fx_sky_mask(depth));
        if (W.DriftAmp > 0.0 || W.BendAmount > 0.0) {
            vec4 surface = fx_footprint(g, DepthSampler, V.InvViewProj, invSize, V.FarPlane);
            // On a block outline this is the point of the surface under it.
            vec3 worldPos = V.CameraPosFrac + (fx_world_pos(g, DepthSampler, V.InvViewProj, V.CameraPosFrac)
                    - V.CameraPosFrac) / (surface.w * fx_linearize(depth, FX_NEAR_PLANE, V.FarPlane));
            vec2 off = fx_visual_drifting(g, worldPos, surface.x, W.DriftAmp, W.DriftLevel,
                    vec4(W.DriftSmall, W.DriftLarge, W.DriftLargeMix, W.DriftPhase), SceneSampler, invSize, aspect, keepMask);
            off += fx_object_bend(g, worldPos, surface.x, aspect, W.BendAmount, W.DriftLarge, W.DriftPhase, invSize.y,
                    keepMask);
            if (keepMask < 0.5) {
                off *= fx_fade_offset(g, off, surface, invSize, DepthSampler, V.FarPlane);
            }
            g = fx_mirror_uv(g + off);
        }
        shown.world = handMask < 0.5;
        if (shown.world) {
            g = fx_one_layer(g, DepthSampler, invSize, V.FarPlane);
        }
        uv = g;
        shown.source = g;
    }

    // 3. Colour terms. The two-phase water flow takes two scene taps (I15).
    vec3 c;
    if (W.FlowAmount > 0.0) {
        float weightA;
        vec4 flow = fx_flow_uv(uv, W.Time, W.FlowAmount, FlowSampler, aspect, weightA);
        c = os_scene(shown, flow.xy - uv, invSize, aspect) * weightA
                + os_scene(shown, flow.zw - uv, invSize, aspect) * (1.0 - weightA);
    } else {
        c = os_scene(shown, vec2(0.0), invSize, aspect);
    }
    if (W.Vibrate > 0.0 && W.VibrateTaps > 1.0) {
        c = fx_vibrate(c, os_scene(shown, fx_vibrate_back(vec2(0.0), aspect, W.Time, W.Vibrate), invSize, aspect),
                W.Vibrate, W.VibrateTaps);
    }
    if (W.SymAmount > 0.0) {
        // SymAmount is a uniform, so the plane derivatives run in uniform control flow. The world position is read
        // at the final uv, so the mirror lattice stays on the surface the pixel now shows.
        vec3 symPos = fx_world_pos(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac);
        int plane = fx_plane_of(uv, DepthSampler, V.InvViewProj, V.CameraPosFrac, invSize);
        float symDepth = texture(DepthSampler, uv).r;
        float symKeep = max(keepMask, fx_sky_mask(symDepth));
        c = fx_symmetry(c, uv, InSampler, SceneSampler, DepthSampler, HandDepthSampler, invSize, symKeep, symPos,
                plane, V.ViewProj,
                V.InvViewProj, V.CameraPosFrac, W.SymAmount, W.SymTileLevel, W.SymAxes,
                vec4(W.DoubleAlpha, W.DoubleDist, W.DoubleAngle, W.Time), aspect);
    }
    float gap = cube.z;
    c *= cube.w * orb.z;
    // A gap between cards is dark, never pure black (library visual/environmental_cubism).
    c = mix(c, c * 0.1, gap);
    fragColor = vec4(c, gap);
}
