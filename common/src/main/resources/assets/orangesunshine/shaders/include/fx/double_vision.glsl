// include/fx/double_vision.glsl: double vision and vibrating vision (F1 colour terms that take extra taps at the warped uv).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// double_vision, library visual/double_vision (F1): two copies `dist` (h) apart along `angle` (radians from horizontal),
// alpha-blended, their centroid on the pixel. The direction and the distance drift slowly (period 32 s, 1/32 Hz).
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
    if (alpha <= 0.0 || dist <= 0.0) {
        return c;
    }
    float drift = t * (FX_TAU / 32.0);
    float a = angle * cos(drift);
    vec2 off = vec2(cos(a), sin(a)) * dist * (0.85 + 0.15 * sin(drift)) * vec2(1.0 / aspect, 1.0);
    vec3 first = texture(tex, uv - off * alpha).rgb;
    vec3 second = texture(tex, uv + off * (1.0 - alpha)).rgb;
    return mix(first, second, alpha);
}

// The vibration offset at time t in h: a Lissajous of 12 Hz and 7.5 Hz (multiples of 1/64 Hz, at most 12 Hz), so the
// image shakes smoothly and never jumps.
vec2 fx_vibrate_offset(float t, float amount) {
    return amount * vec2(sin(t * FX_TAU * 12.0), 0.6 * sin(t * FX_TAU * 7.5 + 1.3));
}

// double_vision, library visual/vibrating_vision (F1): moves the sample point by the vibration offset (amount in h)
vec2 fx_vibrate_uv(
    vec2 uv,
    float aspect,
    float t,
    float amount
) {
    if (amount <= 0.0) {
        return uv;
    }
    return uv + fx_vibrate_offset(t, amount) * vec2(1.0 / aspect, 1.0);
}

// double_vision, library visual/vibrating_vision (F1): the doubled, motion-blurred edge. With `taps` 2 the pixel mixes
// in a second tap half a shake back along the motion, at `taps` 1 none (fractions blend). It moves pixels only.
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
    float w = clamp(taps - 1.0, 0.0, 1.0) * 0.5;
    if (amount <= 0.0 || w <= 0.0) {
        return c;
    }
    vec2 back = (fx_vibrate_offset(t - 1.0 / 48.0, amount) - fx_vibrate_offset(t, amount)) * vec2(1.0 / aspect, 1.0);
    return mix(c, texture(tex, uv + back).rgb, w);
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
