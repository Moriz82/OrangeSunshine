// include/fx/colour.glsl: vibrance, suppression, brightness, hue shift, replacement and tint (F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// colour, library visual/colour_enhancement, colour_suppression, brightness_alteration and colour_shifting (F2): vibrance curve, contrast, grey lift, cool shift, world-phase hue shift
vec3 fx_colour(
    vec3 c,
    vec3 worldPos,
    float useDepth,
    float shiftAmount,
    float shiftPhase,
    float shiftSpatial,
    float shiftScaleLevel,
    float shiftSat,
    float enhance,
    float contrast,
    float darken,
    float coolTint,
    float greyLift,
    float exposure
) {
    return c;
}

// colour, library visual/colour_replacement (F2): hue-band remap, hues within 30 degrees of fromHue rotate to toHue, inversion is the negative mix
vec3 fx_colour_replace(
    vec3 c,
    float amount,
    float fromHue,
    float toHue,
    float inversion
) {
    return c;
}

// colour, library visual/colour_tinting (F2): luminance-preserving mix toward tintColor.rgb
vec3 fx_colour_tint(
    vec3 c,
    vec4 tintColor,
    float amount
) {
    return c;
}

// ---- Ported reference: post/simple_effects.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// moj_import <orangesunshine:get_rotated_color.glsl>
// moj_import <orangesunshine:get_intensified_color.glsl>
// moj_import <orangesunshine:get_desaturated_color.glsl>
// moj_import <orangesunshine:get_inverted_color.glsl>
// uniform sampler2D InSampler;
// layout(std140) uniform SimpleEffectsConfig {
//     float Ticks;
//     float SlowColorRotation;
//     float QuickColorRotation;
//     float ColorIntensification;
//     float Desaturation;
//     float Inversion;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// void main() {
//     vec4 texel = texture(InSampler, texCoord);
//     vec3 outcolor = texel.rgb;
//     float ticks = Ticks;
//     if (SlowColorRotation > 0.0) {
//         outcolor = mix(outcolor, getRotatedColor(outcolor, mod(ticks, 300.0) / 300.0), SlowColorRotation / 2.0);
//     }
//     if (QuickColorRotation > 0.0) {
//         outcolor = mix(outcolor, getRotatedColor(outcolor, mod(ticks, 50.0) / 50.0), clamp(QuickColorRotation * 1.5, 0.0, 1.0));
//     }
//     if (ColorIntensification != 0.0) {
//         outcolor = mix(outcolor, getIntensifiedColor(outcolor), ColorIntensification);
//     }
//     if (Desaturation != 0.0) {
//         outcolor = mix(outcolor, getDesaturatedColor(outcolor), Desaturation);
//     }
//     if (Inversion > 0.0) {
//         outcolor = mix(outcolor, getInvertedColor(outcolor), Inversion);
//     }
//     fragColor = vec4(outcolor, texel.a);
// }

// ---- Ported reference: post/simple_effects_depth.fsh (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// uniform sampler2D InSampler;
// uniform sampler2D DepthSampler;
// layout(std140) uniform SimpleEffectsDepthConfig {
//     float Ticks;
//     float ColorSafeMode;
//     vec4 WorldColorization;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// void main() {
//     vec4 texel = texture(InSampler, texCoord);
//     vec3 outcolor = texel.rgb;
//     float depth = texture(DepthSampler, texCoord).r;
//     if (WorldColorization.a > 0.0) {
//         float mix_val = clamp(WorldColorization.a * 0.45, 0.0, 0.35);
//         if (ColorSafeMode == 1.0) {
//             mix_val *= clamp((depth - 0.6) * 3.0, 0.0, 1.0);
//         }
//         outcolor = mix(outcolor, WorldColorization.rgb, mix_val);
//     }
//     fragColor = vec4(outcolor, texel.a);
// }

// ---- Ported reference: 1.16.5 color_convolve.fsh (the saturation matrix that the vibrance curve replaces) (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// uniform sampler2D DiffuseSampler;
// varying vec2 texCoord;
// uniform vec3 Gray;
// uniform vec3 RedMatrix;
// uniform vec3 GreenMatrix;
// uniform vec3 BlueMatrix;
// uniform vec3 Offset;
// uniform vec3 ColorScale;
// uniform float Saturation;
// uniform float Brightness;
// void main() {
//     vec4 InTexel = texture2D(DiffuseSampler, texCoord);
//     // Color Matrix
//     float RedValue = dot(InTexel.rgb, RedMatrix);
//     float GreenValue = dot(InTexel.rgb, GreenMatrix);
//     float BlueValue = dot(InTexel.rgb, BlueMatrix);
//     vec3 OutColor = vec3(RedValue, GreenValue, BlueValue);
//     // Offset & Scale
//     OutColor = (OutColor * ColorScale) + Offset;
//     // Saturation
//     float Luma = dot(OutColor, Gray);
//     vec3 Chroma = OutColor - Luma;
//     OutColor = (Chroma * Saturation) + Luma + Brightness;
//     gl_FragColor = vec4(clamp(OutColor, 0.0, 1.0), 1.0);
// }

// ---- Ported reference: 1.16.5 depth.fsh (HUE_AMPLITUDE, the hue shift by depth that the world phase replaces) (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// uniform sampler2D DiffuseSampler;
// uniform sampler2D DiffuseDepthSampler;
// uniform float Amplitude;
// uniform float TimePassed;
// varying vec2 texCoord;
// #define PI 3.14159265358979323846
// // https://gist.github.com/ForeverZer0/f4f3ce84fe8a58d3ab8d16feb73b3509
// vec3 hueShift(vec3 color, float hue) {
//     const vec3 k = vec3(0.57735, 0.57735, 0.57735);
//     float cosAngle = cos(hue);
//     return vec3(color * cosAngle + cross(k, color) * sin(hue) + k * dot(k, color) * (1.0 - cosAngle));
// }
// float linearize(float depth) {
//     const float near = 0.1;
//     const float far = 1000.0;
//     float z = depth*2.0 - 1.0;
//     return (2.0 * near * far)/(far + near - z * (far - near));
// }
// void main() {
//     float depth = linearize(texture2D(DiffuseDepthSampler, texCoord).x);
//     vec3 color = texture2D(DiffuseSampler, texCoord).rgb;
//     vec3 shifted = hueShift(color, 2.0*PI*fract(TimePassed + depth));
//     gl_FragColor = vec4(mix(color, shifted, Amplitude), 1.0);
// }
