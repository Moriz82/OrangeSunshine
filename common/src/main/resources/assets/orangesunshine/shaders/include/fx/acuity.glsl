// include/fx/acuity.glsl: acuity enhancement: unsharp mask, bumpy relief and saturation lift (F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// acuity, library visual/visual_acuity_enhancement and visual/magnification (F2): unsharp mask against blurTex masked by local variance, 4-tap bumpy relief, saturation lift
vec3 fx_acuity(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    sampler2D blurTex,
    vec2 invSize,
    float sharpen,
    float bumpy,
    float sharpSat
) {
    return c;
}

// ---- Ported reference: 1.16.5 bumpy.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// uniform sampler2D DiffuseSampler;
// uniform float Intensity;
// varying vec2 texCoord;
// varying vec2 oneTexel;
// void main(){
//     vec4 c = texture2D(DiffuseSampler, texCoord);
//     vec4 nc = normalize(c);
//     float du = dot(nc, normalize(texture2D(DiffuseSampler, texCoord + vec2(        0.0, -oneTexel.y))));
//     float dd = dot(nc, normalize(texture2D(DiffuseSampler, texCoord + vec2(        0.0,  oneTexel.y))));
//     float dl = dot(nc, normalize(texture2D(DiffuseSampler, texCoord + vec2(-oneTexel.x,         0.0))));
//     float dr = dot(nc, normalize(texture2D(DiffuseSampler, texCoord + vec2( oneTexel.x,         0.0))));
//     float f = 1.0;
//     f += (du * Intensity) - (dd * Intensity);
//     f += (dr * Intensity) - (dl * Intensity);
//     vec4 color = c * clamp(f, 0.5, 2.0);
//     gl_FragColor = vec4(color.rgb, 1.0);
// }
