// include/fx/symmetry.glsl: world-plane mirror tiling (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// symmetry, library visual/symmetrical_texture_repetition (F1): mirror-fold the plane coordinates into tiles of the size level, reproject, keep c where the folded sample lies on another plane, on the hand or off screen. axes = 1 or 2
vec3 fx_symmetry(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    sampler2D depthTex,
    float handMask,
    vec3 worldPos,
    int plane,
    mat4 viewProj,
    mat4 invViewProj,
    vec3 camFrac,
    float amount,
    float tileLevel,
    float axes
) {
    return c;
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
