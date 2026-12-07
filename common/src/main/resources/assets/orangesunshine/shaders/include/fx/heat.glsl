// include/fx/heat.glsl: heat shimmer and underwater wobble (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// heat, library visual/visual_drifting heat term (F1): depth-weighted noise displacement, `depth` is the raw DepthSnap value
vec2 fx_heat(
    vec2 uv,
    float depth,
    float t,
    float amount,
    sampler2D noiseTex,
    float handMask
) {
    return uv;
}

// ---- Ported reference: post/heat_distortion.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// uniform sampler2D InSampler;
// uniform sampler2D DepthSampler;
// uniform sampler2D NoiseSampler;
// layout(std140) uniform HeatDistortionConfig {
//     vec2 PixelSize;
//     float Strength;
//     float Ticks;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// void main() {
//     vec4 texel = texture(InSampler, texCoord.st);
//     vec4 depthPixel = texture(DepthSampler, texCoord.st);
//     vec4 noisePixel1 = texture(NoiseSampler, texCoord.st * 4.0 + vec2(Ticks * 0.324823048, Ticks * 0.48913801));
//     vec4 noisePixel2 = texture(NoiseSampler, texCoord.ts * 4.0 + vec2(Ticks * 0.52890348, Ticks * 0.6318212));
//     vec4 joinedNoise = noisePixel1 + noisePixel2 - 1.0;
//     float depthMul = min(0.4 / sqrt(sqrt(sqrt(1.0 - depthPixel.r))) - 0.4, 1.0);
//     vec3 newColor = texture(InSampler, clamp(texCoord.st + joinedNoise.rg * Strength * depthMul, 0.0, 1.0)).rgb;
//     fragColor = vec4(newColor, texel.a);
// }
