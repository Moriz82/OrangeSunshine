// include/fx/symmetry.glsl: world-plane mirror tiling (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// symmetry: the tile in blocks of size level 0, 1 and 2 (library section 4.1: 1.5, 1.25, 1.0). The mirror period is
// twice the tile (3, 2.5 and 2 blocks), and each divides the 60 block wrap (library section 4.2).
float fx_sym_tile(float level) {
    return level < 0.5 ? 1.5 : (level < 1.5 ? 1.25 : 1.0);
}

// symmetry: mirror fold of a world coordinate (wallpaper group pmm). In each period of 2 tiles the second tile shows
// the first one mirrored at their shared edge, so the fold stays within one tile of the pixel.
float fx_sym_fold(float x, float tile) {
    float period = 2.0 * tile;
    float base = floor(x / period) * period;
    float local = x - base;
    return base + (local < tile ? local : period - local);
}

// symmetry: the colour at the folded world point of p (rgb) and 1 in alpha, or alpha 0 where the folded point is off
// screen or not on the same axis-aligned plane within 0.05 blocks (another surface), or occluded.
// twoAxes 0 folds the first plane axis only, 1 both. dbl = (DoubleAlpha, DoubleDist, DoubleAngle, Time): the folded
// tap is the doubled scene, so double vision stays on mirrored tiles (ruling P4-R15, I13). A folded point on the hand
// takes its colour from sceneTex, the picture behind the hand (ruling P4-R25).
vec4 fx_sym_sample(vec3 p, int plane, float tile, float twoAxes, vec3 c, sampler2D tex, sampler2D sceneTex,
        sampler2D depthTex, sampler2D handTex, vec2 invSize, mat4 viewProj, mat4 invViewProj, vec3 camFrac, vec4 dbl, float aspect) {
    vec3 q = p;
    float normalDelta;
    if (plane == 0) {
        q.x = fx_sym_fold(p.x, tile);
        q.z = twoAxes > 0.5 ? fx_sym_fold(p.z, tile) : p.z;
    } else if (plane == 1) {
        q.x = fx_sym_fold(p.x, tile);
        q.y = twoAxes > 0.5 ? fx_sym_fold(p.y, tile) : p.y;
    } else {
        q.z = fx_sym_fold(p.z, tile);
        q.y = twoAxes > 0.5 ? fx_sym_fold(p.y, tile) : p.y;
    }
    if (q == p) {
        return vec4(c, 1.0);
    }
    vec2 suv = fx_reproject(q - camFrac, viewProj);
    if (suv.x < 0.0 || suv.y < 0.0 || suv.x > 1.0 || suv.y > 1.0) {
        return vec4(0.0);
    }
    vec3 s = fx_world_pos(suv, depthTex, invViewProj, camFrac);
    if (plane == 0) {
        normalDelta = abs(s.y - q.y);
    } else if (plane == 1) {
        normalDelta = abs(s.z - q.z);
    } else {
        normalDelta = abs(s.x - q.x);
    }
    // In the plane the reprojected pixel centre may miss q by up to a pixel, which grows with the distance.
    if (normalDelta > 0.05 || length(s - q) > 0.1 + 0.01 * length(q - camFrac)) {
        return vec4(0.0);
    }
    if (fx_hand_near(suv, handTex, invSize)) {
        return vec4(fx_double_scene(suv, sceneTex, aspect, dbl.w, dbl.x, dbl.y, dbl.z), 1.0);
    }
    return vec4(fx_double_scene(suv, tex, aspect, dbl.w, dbl.x, dbl.y, dbl.z), 1.0);
}

// symmetry, library visual/symmetrical_texture_repetition (F1): mirror-fold the plane coordinates into tiles of the size level, reproject, keep c where the folded sample lies on another plane or off screen.
// tileLevel 0 to 2 cross-fades the two neighbouring tile lattices, axes 1 to 2 cross-fades the second mirror axis.
// keepMask is 1 on hand and sky pixels, which keep c. dbl and aspect pass to fx_sym_sample.
vec3 fx_symmetry(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    sampler2D sceneTex,
    sampler2D depthTex,
    sampler2D handTex,
    vec2 invSize,
    float keepMask,
    vec3 worldPos,
    int plane,
    mat4 viewProj,
    mat4 invViewProj,
    vec3 camFrac,
    float amount,
    float tileLevel,
    float axes,
    vec4 dbl,
    float aspect
) {
    if (amount <= 0.0 || keepMask > 0.5) {
        return c;
    }
    float level = clamp(tileLevel, 0.0, 2.0);
    float la = floor(level);
    float f = level - la;
    float second = clamp(axes - 1.0, 0.0, 1.0);
    vec3 acc = vec3(0.0);
    for (int k = 0; k < 2; k++) {
        float wl = k == 0 ? 1.0 - f : f;
        if (wl <= 0.0) {
            continue;
        }
        float tile = fx_sym_tile(min(la + float(k), 2.0));
        for (int a = 0; a < 2; a++) {
            float wa = a == 0 ? 1.0 - second : second;
            if (wa <= 0.0) {
                continue;
            }
            vec4 s = fx_sym_sample(worldPos, plane, tile, float(a), c, tex, sceneTex, depthTex, handTex, invSize, viewProj,
                    invViewProj, camFrac, dbl, aspect);
            acc += (s.a > 0.5 ? s.rgb : c) * wl * wa;
        }
    }
    return mix(c, acc, amount);
}

// ---- Ported reference: 1.16.5 kaleidoscope.fsh (radial fold, the screen form survives only in internal.glsl and the breakthrough tunnel) (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// #define TAU 6.283185
// uniform sampler2D DiffuseSampler;
// uniform float SegmentCount;
// uniform float Intensity;
// uniform float Extend;
// varying vec2 texCoord;
// void main() {
//     // https://danielilett.com/2020-02-19-tut3-8-crazy-kaleidoscopes/
//     vec2 offset = vec2(0.5);
//     vec2 shiftST = texCoord - offset;
//     float radius = length(shiftST);
//     float angle = atan(shiftST.y, shiftST.x);
//     float segmentAngle = TAU/SegmentCount;
//     angle -= segmentAngle*floor(angle/segmentAngle);
//     angle = min(angle, segmentAngle - angle);
//     vec2 st = vec2(cos(angle), sin(angle))*radius + (1.0 - offset);
//     st = max(min(st, 2.0 - st), -st);
//     // vignette masking (https://www.shadertoy.com/view/lsKSWR)
//     // I would've done blending w/ another shader but for some reason the destination color is always black?
//     vec2 uv = texCoord*(1.0 - texCoord);
//     float alpha = pow(uv.x*uv.y * Intensity, Extend);
//     vec3 col = mix(texture2D(DiffuseSampler, st).rgb, texture2D(DiffuseSampler, texCoord).rgb, min(alpha, 1.0));
//     gl_FragColor = vec4(col, 1.0);
// }
