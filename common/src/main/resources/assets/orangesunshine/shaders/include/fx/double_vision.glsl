// include/fx/double_vision.glsl: double vision and vibrating vision (F1 colour terms that take extra taps at the warped uv).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// double_vision, library visual/double_vision (F1): the uvs of two copies of the scene `dist` (h) apart along `angle`
// (radians from horizontal), with their centroid on uv. The second copy has the weight alpha. The direction and the
// distance drift slowly (period 32 s, 1/32 Hz).
vec4 fx_double_uv(vec2 uv, float aspect, float t, float alpha, float dist, float angle) {
    float drift = t * (FX_TAU / 32.0);
    float a = angle * cos(drift);
    vec2 off = vec2(cos(a), sin(a)) * dist * (0.85 + 0.15 * sin(drift)) * vec2(1.0 / aspect, 1.0);
    return vec4(uv - off * alpha, uv + off * (1.0 - alpha));
}

// double_vision, library visual/double_vision (F1): the scene colour at uv as the two copies of fx_double_uv,
// alpha-blended. Every scene tap of the warp pass is doubled (ruling P4-R15, I13), so vibration and symmetry show the
// doubled scene too. Taps mirror at the frame border (I8). With alpha 0 it is one tap.
vec3 fx_double_scene(
    vec2 uv,
    sampler2D tex,
    float aspect,
    float t,
    float alpha,
    float dist,
    float angle
) {
    if (alpha <= 0.0 || dist <= 0.0) {
        return texture(tex, fx_mirror_uv(uv)).rgb;
    }
    vec4 copies = fx_double_uv(uv, aspect, t, alpha, dist, angle);
    return mix(texture(tex, fx_mirror_uv(copies.xy)).rgb, texture(tex, fx_mirror_uv(copies.zw)).rgb, alpha);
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

// double_vision, library visual/vibrating_vision (F1): the uv of the motion-blur tap, half a shake back along the motion.
vec2 fx_vibrate_back(
    vec2 uv,
    float aspect,
    float t,
    float amount
) {
    return uv + (fx_vibrate_offset(t - 1.0 / 48.0, amount) - fx_vibrate_offset(t, amount)) * vec2(1.0 / aspect, 1.0);
}

// double_vision, library visual/vibrating_vision (F1): the doubled, motion-blurred edge. With `taps` 2 the pixel mixes
// in `back`, the scene colour at fx_vibrate_back, at `taps` 1 none (fractions blend). It moves pixels only.
vec3 fx_vibrate(
    vec3 c,
    vec3 back,
    float amount,
    float taps
) {
    float w = clamp(taps - 1.0, 0.0, 1.0) * 0.5;
    if (amount <= 0.0 || w <= 0.0) {
        return c;
    }
    return mix(c, back, w);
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
