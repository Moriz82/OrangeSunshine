// include/fx/double_vision.glsl: double vision and vibrating vision (F1 colour terms that take extra taps at the warped uv).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// double_vision, library visual/double_vision (F1): second tap along `angle` (radians) at `dist` (aspect corrected), alpha-blended with a slow drift
vec3 fx_double_vision(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    float aspect,
    float t,
    float alpha,
    float dist,
    float angle
) {
    return c;
}

// double_vision, library visual/vibrating_vision (F1): high-frequency jitter averaged over `taps` (1 or 2) taps along the jitter direction
vec3 fx_vibrate(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    float aspect,
    float t,
    float amount,
    float taps,
    float seed
) {
    return c;
}

// ---- Ported reference: post/double_vision.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// uniform sampler2D InSampler;
// layout(std140) uniform DoubleVisionConfig {
//     float TotalAlpha;
//     float Distance;
//     float Stretch;
//     float _pad0;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// void main() {
//     vec4 texel = texture(InSampler, texCoord);
//     vec3 newColor = texel.rgb * 0.35;
//     newColor += texture(InSampler, vec2(0.5 + (texCoord.s - 0.5) / Stretch + Distance, texCoord.t)).rgb * 0.325;
//     newColor += texture(InSampler, vec2(0.5 + (texCoord.s - 0.5) / Stretch - Distance, texCoord.t)).rgb * 0.325;
//     fragColor = vec4(mix(texel.rgb, newColor, TotalAlpha), texel.a);
// }
