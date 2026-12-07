// include/fx/blur_mix.glsl: L-chain stages (bright pass, 9-tap blur), haze and acuity suppression (L, F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// blur_mix, library L1 os_downsample: bright pass, keeps the part of c above threshold
vec3 fx_bright_pass(
    vec3 c,
    float threshold
) {
    return c;
}

// blur_mix, library L2 and L3 os_blur: separable 9-tap blur, tapStep is the per-tap uv step (BlurDir times the texel size)
vec3 fx_blur9(
    sampler2D tex,
    vec2 uv,
    vec2 tapStep
) {
    return texture(tex, uv).rgb;
}

// blur_mix, library visual/visual_haze (F2): mix toward the L-chain buffer with a lift toward light neutral, weighted by mix(0.4, 1, smoothstep(8, hazeFar, depthLinear)), black lift
vec3 fx_haze(
    vec3 c,
    vec3 blurC,
    float depthLinear,
    float haze,
    float hazeFar,
    float blackLift
) {
    return c;
}

// blur_mix, library visual/visual_acuity_suppression (F2): mix toward blurC with an edge-keep mask and a depth-of-field mask about focusDepth, saturation drop
vec3 fx_blur_mix(
    vec3 c,
    vec3 blurC,
    vec2 uv,
    sampler2D tex,
    float depthLinear,
    vec2 invSize,
    float amount,
    float focusDepth,
    float focusBand,
    float edgeKeep,
    float acuitySat
) {
    return c;
}

// ---- Ported reference: post/ps_bloom.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// uniform sampler2D InSampler;
// layout(std140) uniform PsBloomConfig {
//     vec2 PixelSize;
//     float Vertical;
//     float TotalAlpha;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// void main() {
//     vec4 texel = texture(InSampler, texCoord);
//     vec3 newColor = texel.rgb;
//     vec3 bloomColor = vec3(0.0);
//     vec2 dirVec = vec2((Vertical == 0.0) ? PixelSize.x : 0.0, (Vertical == 1.0) ? PixelSize.y : 0.0) * 3.0;
//     float colorInfluence = 15.0 / (5.0 + newColor.r + newColor.g + newColor.b);
//     colorInfluence = colorInfluence * colorInfluence;
//     for (float i = -1.0; i < 2.0; i += 2.0) {
//         vec2 activeDirVec = i * dirVec;
//         bloomColor += texture(InSampler, clamp(texCoord + 1.0 * activeDirVec, 0.0, 1.0)).rgb * 0.028 * colorInfluence;
//         bloomColor += texture(InSampler, clamp(texCoord + 2.0 * activeDirVec, 0.0, 1.0)).rgb * 0.020 * colorInfluence;
//         bloomColor += texture(InSampler, clamp(texCoord + 3.0 * activeDirVec, 0.0, 1.0)).rgb * 0.016 * colorInfluence;
//         bloomColor += texture(InSampler, clamp(texCoord + 4.0 * activeDirVec, 0.0, 1.0)).rgb * 0.012 * colorInfluence;
//     }
//     newColor += bloomColor * bloomColor * bloomColor;
//     fragColor = vec4(mix(texel.rgb, newColor, TotalAlpha), texel.a);
// }

// ---- Ported reference: post/ps_blur.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// uniform sampler2D InSampler;
// layout(std140) uniform PsBlurConfig {
//     vec2 PixelSize;
//     float HBlur;
//     float VBlur;
//     float Repeats;
//     float _pad0;
//     float _pad1;
//     float _pad2;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// vec3 blurPass(vec3 outcolor, int axis, float totalAlpha) {
//     vec3 newColor = outcolor * 0.2;
//     float xMul = (axis == 0) ? PixelSize.x * HBlur : 0.0;
//     float yMul = (axis == 1) ? PixelSize.y * VBlur : 0.0;
//     for (float i = -1.0; i < 2.0; i += 2.0) {
//         newColor += texture(InSampler, clamp(vec2(texCoord[0] + 1.0 * i * xMul, texCoord[1] + 1.0 * i * yMul), 0.0, 1.0)).rgb * 0.15;
//         newColor += texture(InSampler, clamp(vec2(texCoord[0] + 2.0 * i * xMul, texCoord[1] + 2.0 * i * yMul), 0.0, 1.0)).rgb * 0.11;
//         newColor += texture(InSampler, clamp(vec2(texCoord[0] + 3.0 * i * xMul, texCoord[1] + 3.0 * i * yMul), 0.0, 1.0)).rgb * 0.09;
//         newColor += texture(InSampler, clamp(vec2(texCoord[0] + 4.0 * i * xMul, texCoord[1] + 4.0 * i * yMul), 0.0, 1.0)).rgb * 0.05;
//     }
//     return mix(outcolor, newColor, totalAlpha);
// }
// void main() {
//     vec4 texel = texture(InSampler, texCoord);
//     vec3 outcolor = texel.rgb;
//     int repeatsInt = int(Repeats);
//     for (int n = 0; n < repeatsInt; n++) {
//         float activeHBlur = min(1.0, HBlur - float(n));
//         float activeVBlur = min(1.0, VBlur - float(n));
//         if (activeHBlur > 0.0 && activeVBlur > 0.0) {
//             outcolor = mix(blurPass(outcolor, 0, activeHBlur), blurPass(outcolor, 1, activeVBlur), 0.5);
//         } else {
//             if (activeHBlur > 0.0) {
//                 outcolor = blurPass(outcolor, 0, activeHBlur);
//             }
//             if (activeVBlur > 0.0) {
//                 outcolor = blurPass(outcolor, 1, activeVBlur);
//             }
//         }
//     }
//     fragColor = vec4(outcolor, texel.a);
// }

// ---- Ported reference: post/ps_blur_noise.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// float randomFromVec(vec2 aVec) {
//     return fract(sin(dot(aVec.xy, vec2(12.9898,78.233))) * 43758.5453);
// }
// float randomFromSeed(float aSeed) {
//     return fract(mod(aSeed * 12374.123814, 18034.805912));
// }
// uniform sampler2D InSampler;
// layout(std140) uniform PsBlurNoiseConfig {
//     vec2 PixelSize;
//     float TotalAlpha;
//     float Seed;
//     float Strength;
//     float _pad0;
//     float _pad1;
//     float _pad2;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// void main() {
//     vec2 newTexCoords = floor(texCoord / PixelSize) * PixelSize;
//     newTexCoords.t += (mod(randomFromSeed(Seed), 1.0) - 0.5) * Strength * 0.04;
//     vec4 texel = texture(InSampler, newTexCoords);
//     vec3 newColor = texel.rgb;
//     float blurChance = Strength * 0.01;
//     for (float f = -Strength * 40.0; f < Strength * 40.0 + 0.5; f += 1.0) {
//         if (f != 0.0) {
//             vec2 bTexCoords = vec2(newTexCoords.s, newTexCoords.t + f * PixelSize.y);
//             if (bTexCoords.t > 0.0 && bTexCoords.t < 1.0) {
//                 float randomOne = randomFromVec(vec2(bTexCoords.s, bTexCoords.t + Seed));
//                 if (randomOne < blurChance) {
//                     newColor = mix(newColor, texture(InSampler, bTexCoords).rgb, 1.0 / (f * f * 0.004 + 1.0));
//                 }
//             }
//         }
//     }
//     fragColor = vec4(mix(texel.rgb, newColor, TotalAlpha), texel.a);
// }

// ---- Ported reference: post/depth_of_field.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// uniform sampler2D InSampler;
// uniform sampler2D DepthSampler;
// layout(std140) uniform DepthOfFieldConfig {
//     vec2 PixelSize;
//     float Vertical;
//     float FocalPointNear;
//     float FocalPointFar;
//     float FocalBlurNear;
//     float FocalBlurFar;
//     float _pad0;
//     vec2 DepthRange;
//     float _pad1;
//     float _pad2;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// float linearize(float value, float zNear, float zFar) {
//     return (2.0 * zNear) / (zFar + zNear - value * (zFar - zNear));
// }
// float getLinearDepth(vec2 newUV) {
//     float depth = texture(DepthSampler, newUV).r;
//     return linearize(depth, DepthRange.x, DepthRange.y);
// }
// void main() {
//     vec4 texel = texture(InSampler, texCoord.st);
//     vec3 newColor = texel.rgb * 0.2;
//     float depth = getLinearDepth(texCoord.st);
//     float focalDepth = 0.0;
//     if (depth < FocalPointNear) {
//         focalDepth = (FocalPointNear - depth) / FocalPointNear * FocalBlurNear;
//     } else if (depth > FocalPointFar) {
//         focalDepth = (depth - FocalPointFar) / FocalPointFar * FocalBlurFar;
//     }
//     focalDepth = min(focalDepth, 1.0);
//     if (focalDepth > 0.0) {
//         float xMul = (Vertical == 0.0) ? PixelSize.x : 0.0;
//         float yMul = (Vertical == 1.0) ? PixelSize.y : 0.0;
//         for (float i = -1.0; i < 2.0; i += 2.0) {
//             newColor += texture(InSampler, vec2(texCoord.s + 1.0 * i * xMul, texCoord.t + 1.0 * i * yMul)).rgb * 0.15;
//             newColor += texture(InSampler, vec2(texCoord.s + 2.0 * i * xMul, texCoord.t + 2.0 * i * yMul)).rgb * 0.11;
//             newColor += texture(InSampler, vec2(texCoord.s + 3.0 * i * xMul, texCoord.t + 3.0 * i * yMul)).rgb * 0.09;
//             newColor += texture(InSampler, vec2(texCoord.s + 4.0 * i * xMul, texCoord.t + 4.0 * i * yMul)).rgb * 0.05;
//         }
//         newColor = mix(texel.rgb, newColor, focalDepth);
//     }
//     fragColor = vec4(newColor, texel.a);
// }
