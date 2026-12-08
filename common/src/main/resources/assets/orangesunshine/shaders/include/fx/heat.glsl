// include/fx/heat.glsl: heat shimmer and underwater wobble (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// heat, library physical/increased_bodily_temperature (F1): Psychedelicraft heat shimmer, two scrolling noise taps,
// weighted by depth as in post/heat_distortion.fsh (`depth` is the raw DepthSnap value). The offset is
// amount * 0.05 of the old Strength scale, and the scroll rates are multiples of 1/64 Hz. A screen term.
vec2 fx_heat(
    vec2 uv,
    float depth,
    float t,
    float amount,
    sampler2D noiseTex,
    float handMask
) {
    if (amount <= 0.0) {
        return uv;
    }
    vec2 n1 = texture(noiseTex, uv * 4.0 + vec2(t * 0.25, t * 0.375)).rg;
    vec2 n2 = texture(noiseTex, uv.yx * 4.0 + vec2(t * 0.40625, t * 0.46875)).rg;
    vec2 joined = n1 + n2 - 1.0;
    float depthMul = min(0.4 / sqrt(sqrt(sqrt(max(1.0 - depth, 1e-7)))) - 0.4, 1.0);
    return clamp(uv + joined * amount * 0.05 * depthMul, 0.0, 1.0);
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
