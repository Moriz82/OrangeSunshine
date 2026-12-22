// include/fx/heat.glsl: heat shimmer and underwater wobble (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// How often the heat noise repeats over the frame (ruling P4-R16, Psychedelicraft 4). With HeatAmount 0.5 the offset
// changes by less than one pixel from pixel to pixel, so a thin pillar wavers as one piece and never tears.
const float FX_HEAT_SCALE = 1.4;

// The noise offset of the Psychedelicraft heat_distortion program: two noise taps that repeat `scale` times over the
// frame, scrolled at rates r (Hz), -1 to 1.
vec2 fx_heat_noise(vec2 uv, float scale, float t, vec4 r, sampler2D noiseTex) {
    vec2 n1 = texture(noiseTex, uv * scale + vec2(t * r.x, t * r.y)).rg;
    vec2 n2 = texture(noiseTex, uv.yx * scale + vec2(t * r.z, t * r.w)).rg;
    return n1 + n2 - 1.0;
}

// heat, library physical/increased_bodily_temperature (F1): Psychedelicraft heat shimmer, two scrolling noise taps.
// The offset is amount * 0.05 of the old Strength scale, and the scroll rates are multiples of 1/64 Hz. A screen term.
// The old depth weight is the constant 1 (ruling P4-R15, I12): the depth pass that another effect turns on never
// changes the shimmer, which keeps the look it had without depth.
vec2 fx_heat(
    vec2 uv,
    float t,
    float amount,
    sampler2D noiseTex
) {
    if (amount <= 0.0) {
        return uv;
    }
    return uv + fx_heat_noise(uv, FX_HEAT_SCALE, t, vec4(0.25, 0.375, 0.40625, 0.46875), noiseTex) * amount * 0.05;
}

// heat, Psychedelicraft underwater_distortion (ruling P4-R15, I15): the same noise program at the slower water rates
// (old Ticks * 0.03, as multiples of 1/64 Hz: 13/64, 19/64, 20/64 and 24/64) with a constant weight. amount is
// FlowAmount (h), and the wobble moves the image by up to half of it. A screen term.
vec2 fx_water_wobble(
    vec2 uv,
    float t,
    float amount,
    sampler2D noiseTex
) {
    if (amount <= 0.0) {
        return uv;
    }
    return uv + fx_heat_noise(uv, 4.0, t, vec4(0.203125, 0.296875, 0.3125, 0.375), noiseTex) * amount * 0.5;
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
