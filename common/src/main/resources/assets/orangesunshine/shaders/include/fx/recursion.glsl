// include/fx/recursion.glsl: analytic Droste mapping with twist and disc mix (F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// recursion, library visual/recursion (F2): one log-polar tap with a spiral twist, mixed in a soft disc about the centre
vec3 fx_recursion(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    float aspect,
    float amount,
    float scale,
    float phase,
    float twist,
    float disc
) {
    return c;
}

// ---- Ported reference: 1.16.5 recursion.fsh (layered form that the Droste mapping replaces) (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// uniform sampler2D DiffuseSampler;
// uniform float TimePassed;
// uniform float Layers;
// uniform float Gap;
// uniform float Speed;
// uniform float Intensity;
// uniform float Extend;
// varying vec2 texCoord;
// void main() {
//     vec2 ndc = texCoord*2.0 - 1.0;
//     vec4 col;
//     for (float i = 0.0; i < Layers; i += Gap) {
//         vec2 s = ndc*(i - fract(TimePassed*Speed)*Gap);
//         vec2 t = s*0.5 + 0.5;
//         if (fract(t) == t) {
//             float alpha = (1.0 - s.x*s.x*s.x*s.x)*(1.0 - s.y*s.y*s.y*s.y);
//             col.rgb = alpha*texture2D(DiffuseSampler, t).rgb + (1.0 - alpha)*col.rgb;
//             col.a = alpha + (1.0 - col.a);
//         }
//     }
//     // vignette masking (https://www.shadertoy.com/view/lsKSWR)
//     vec2 uv = texCoord*(1.0 - texCoord);
//     float alpha = pow(uv.x*uv.y * Intensity, Extend);
//     vec3 final = mix(col.rgb, texture2D(DiffuseSampler, texCoord).rgb, min(alpha, 1.0));
//     gl_FragColor = vec4(final, 1.0);
// }
