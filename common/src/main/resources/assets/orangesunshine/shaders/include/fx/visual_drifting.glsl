// include/fx/visual_drifting.glsl: world-anchored drifting, the underwater flow term and the object-alteration bend (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// The drift field at a world position: per octave two periodic noise values set the phase of a displacement that
// turns once per drift cycle (`phase` in cycles), so the field belongs to the surface and wraps with CameraPosFrac.
// `size` is the octave in blocks (the cell count over the 60 block wrap is rounded, so 0.6 gives 100 and 4 gives 15).
vec2 fx_drift_octave(vec3 worldPos, float size, float phase, float seed) {
    float cells = floor(FX_WORLD_WRAP / size + 0.5);
    float a = fx_noise_periodic(worldPos, cells, seed);
    float b = fx_noise_periodic(worldPos, cells, seed + 17.0);
    float p = phase * FX_TAU;
    return vec2(sin(p + a * FX_TAU), cos(p + b * FX_TAU));
}

// visual_drifting: local texture contrast (4 taps at 2 pixels), 0 on flat areas, 1 on textured ones
float fx_drift_texture(vec2 uv, sampler2D tex, vec2 invSize) {
    float l = fx_luma(texture(tex, uv).rgb);
    vec2 dx = vec2(2.0 * invSize.x, 0.0);
    vec2 dy = vec2(0.0, 2.0 * invSize.y);
    float c = abs(l - fx_luma(texture(tex, uv + dx).rgb)) + abs(l - fx_luma(texture(tex, uv - dx).rgb))
            + abs(l - fx_luma(texture(tex, uv + dy).rgb)) + abs(l - fx_luma(texture(tex, uv - dy).rgb));
    return smoothstep(0.03, 0.16, c);
}

// visual_drifting, library visual/visual_drifting (F1): two octaves of flow noise at the world position. octaves = (DriftSmall, DriftLarge, DriftLargeMix, DriftPhase), flow = FlowAmount.
// amp and flow are in h. Coverage by wiki level: 1 periphery and texture, 2 and 3 texture, 4 the full field. level is the
// blended level row (P4-R13): the periphery mask fades out from level 1 to 2 and the full field fades in from 3 to 4. Flat areas
// keep 0.15 of the motion. keepMask is 1 on pixels the surface term leaves alone (hand and sky). The underwater flow
// map is a screen term (scroll rates are multiples of 1/64 Hz).
vec2 fx_visual_drifting(
    vec2 uv,
    vec3 worldPos,
    float t,
    float amp,
    float level,
    vec4 octaves,
    float flow,
    sampler2D flowTex,
    sampler2D tex,
    vec2 invSize,
    float aspect,
    float keepMask
) {
    vec2 d = vec2(0.0);
    if (amp > 0.0) {
        float weight = 0.5 + octaves.z;
        vec2 field = fx_drift_octave(worldPos, octaves.x, octaves.w, 11.0) * 0.5;
        if (octaves.z > 0.0) {
            field += fx_drift_octave(worldPos, octaves.y, octaves.w, 41.0) * octaves.z;
        }
        float coverage = mix(mix(0.15, 1.0, fx_drift_texture(uv, tex, invSize)), 1.0, clamp(level - 3.0, 0.0, 1.0));
        coverage *= mix(smoothstep(0.35, 0.7, length(uv - 0.5)), 1.0, clamp(level - 1.0, 0.0, 1.0));
        d += field / weight * amp * coverage * (1.0 - keepMask);
    }
    if (flow > 0.0) {
        vec2 f = texture(flowTex, uv * vec2(aspect, 1.0) * 0.75 + vec2(t * 0.03125, t * 0.046875)).rg * 2.0 - 1.0;
        d += f * flow;
    }
    return uv + d * vec2(1.0 / aspect, 1.0);
}

// visual_drifting, library visual/object_alteration (F1): the large octave as a bend weighted toward the frame edges.
// amount is in h. keepMask is 1 on hand and sky pixels.
vec2 fx_object_bend(
    vec2 uv,
    vec3 worldPos,
    float aspect,
    float amount,
    float driftLarge,
    float driftPhase,
    float keepMask
) {
    if (amount <= 0.0 || driftLarge <= 0.0) {
        return uv;
    }
    vec2 field = fx_drift_octave(worldPos, driftLarge, driftPhase, 41.0);
    float edge = smoothstep(0.3, 1.0, length((uv - 0.5) * 2.0));
    return uv + field * amount * edge * (1.0 - keepMask) * vec2(1.0 / aspect, 1.0);
}

// ---- Ported reference: 1.16.5 distort_flow.fsh (water flow, FlowSampler) (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// uniform sampler2D DiffuseSampler;
// uniform sampler2D DistortSampler;
// varying vec2 texCoord;
// uniform float TimePassed;
// uniform float Influence;
// const vec2 jump = vec2(0.24, 0.2083333);
// // https://catlikecoding.com/unity/tutorials/flow/texture-distortion/
// vec3 flow(vec2 flowVector, float time, float phaseOffset) {
//     float progress = fract(time + phaseOffset);
//     vec3 uvw;
//     uvw.xy = mix(texCoord, fract(texCoord - flowVector*progress + phaseOffset + (time - progress)*jump), Influence);
//     uvw.z = 1.0 - abs(1.0 - 2.0*progress);
//     return uvw;
// }
// void main() {
//     vec3 flowMap = texture2D(DistortSampler, texCoord).rga;
//     flowMap.xy = (flowMap.xy * 2.0 - 1.0);
//     float time = TimePassed + flowMap.z;
//     vec3 uvwA = flow(flowMap.xy, time, 0.0);
//     vec3 uvwB = flow(flowMap.xy, time, 0.5);
//     vec3 texA = texture2D(DiffuseSampler, uvwA.xy).rgb * uvwA.z;
//     vec3 texB = texture2D(DiffuseSampler, uvwB.xy).rgb * uvwB.z;
//     gl_FragColor = vec4(texA + texB, 1.0);
// }

// ---- Ported reference: post/distortion_map.fsh (underwater overlay) (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 330
// uniform sampler2D InSampler;
// uniform sampler2D OverlaySampler1;
// uniform sampler2D OverlaySampler2;
// layout(std140) uniform DistortionMapConfig {
//     float TotalAlpha;
//     float Strength;
//     float _pad0;
//     float _pad1;
//     vec2 TexTranslation0;
//     vec2 TexTranslation1;
// };
// in vec2 texCoord;
// out vec4 fragColor;
// void main() {
//     vec4 noisePixel0 = texture(OverlaySampler1, texCoord + TexTranslation0);
//     vec4 noisePixel1 = texture(OverlaySampler2, texCoord + TexTranslation1);
//     vec2 joinedTranslation = clamp(noisePixel0.rg + noisePixel1.rg - 1.0, 0.0, 1.0);
//     vec2 water1 = abs(noisePixel0.rg - 0.5) * 2.0;
//     joinedTranslation *= mix(vec2(1.0), water1, noisePixel0.b);
//     vec2 water2 = abs(noisePixel1.rg - 0.5) * 2.0;
//     joinedTranslation *= mix(vec2(1.0), water2, noisePixel1.b);
//     vec4 newColor = texture(InSampler, texCoord + joinedTranslation * Strength);
//     if (TotalAlpha == 1.0) {
//         fragColor = newColor;
//     } else {
//         fragColor = mix(texture(InSampler, texCoord.st), newColor, TotalAlpha);
//     }
// }

// ---- Ported reference: 1.16.5 world.vsh waves (the wave sums, now the world-anchored octaves) (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// varying vec2 texCoord;
// varying vec2 overlayCoord;
// varying vec2 lmCoord;
// varying vec3 normalVector;
// varying vec4 color;
// uniform mat4 modelViewMat;
// uniform mat4 modelViewInverseMat;
// uniform float smallWaves;
// uniform float bigWaves;
// uniform float wiggleWaves;
// uniform float distantWorldDeformation;
// uniform float timePassed;
// void main(){
//     normalVector = normalize(gl_NormalMatrix * gl_Normal);
//     texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).st;
//     overlayCoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).st;
//     lmCoord = (gl_TextureMatrix[2] * gl_MultiTexCoord2).st;
//     color = gl_Color;
//     float ticksPassed = timePassed*20.0;
//     vec4 position = gl_ModelViewMatrix * gl_Vertex;
//     //position = modelViewInverseMat * position;
//     float dist = length(position.xyz);
//     if (smallWaves > 0.0) {
//         position.y += sin((position.x + ticksPassed * 0.2) * 0.785398163) * sin((position.z + ticksPassed * 0.2) * 0.785398163) * smallWaves * 1.5;
//         position.y -= sin((ticksPassed * 0.2) * 0.785398163) * sin((ticksPassed * 0.2) * 0.785398163) * smallWaves * 1.5;
//         position.y += sin((position.x + ticksPassed * 0.125) * 0.392699082) * sin((position.z) * 0.392699082) * smallWaves * 3.0;
//         position.x = mix(position.x, position.x * (1.0 + dist * 0.05), smallWaves);
//         position.y = mix(position.y, position.y * (1.0 + dist * 0.05), smallWaves);
//     }
//     if (wiggleWaves > 0.0) {
//         position.x += sin((position.y + ticksPassed*0.125)*0.125 * 3.14159 * 2.0) * sin((position.z + ticksPassed*0.2) * 0.125 * 3.14159 * 2.0) * wiggleWaves;
//     }
//     if (distantWorldDeformation > 0.0 && dist > 5.0) {
//         position.y += (sin(dist*0.125*3.14159*2.0) + 1.0)*distantWorldDeformation * (dist - 5.0)*0.125;
//     }
//     if (bigWaves > 0.0) {
//         float dist2D = length(position.xz);
//         float f = 20.0 * bigWaves + (dist2D*bigWaves - 20.0) * bigWaves * 0.3;
//         f *= min(dist2D * 0.05, 1.0);
//         float inf1 = sin(ticksPassed * 0.0086465563) * f;
//         float inf2 = cos(ticksPassed * 0.0086465563) * f;
//         float inf3 = sin(ticksPassed * 0.0091033941) * f;
//         float inf4 = cos(ticksPassed * 0.0091033941) * f;
//         float inf5 = sin(ticksPassed * 0.0064566190) * f;
//         float inf6 = cos(ticksPassed * 0.0064566190) * f;
//         float pMul = 1.3;
//         position.x += sin(position.z * 0.1 * sin(ticksPassed * 0.001849328) + ticksPassed * 0.014123412) * 0.5 * inf1 * pMul;
//         position.y += cos(position.z * 0.1 * sin(ticksPassed * 0.001234728) + ticksPassed * 0.017481893) * 0.4 * inf1 * pMul;
//         position.x += sin(position.y * 0.1 * sin(ticksPassed * 0.001523784) + ticksPassed * 0.021823911) * 0.2 * inf2 * pMul;
//         position.y += sin(position.x * 0.1 * sin(ticksPassed * 0.001472387) + ticksPassed * 0.023193141) * 0.08 * inf2 * pMul;
//         position.x += sin(position.z * 0.15 * sin(ticksPassed * 0.001284923) + ticksPassed * 0.019404289) * 0.25 * inf3 * pMul;
//         position.y += cos(position.z * 0.15 * sin(ticksPassed * 0.001482938) + ticksPassed * 0.018491238) * 0.15 * inf3 * pMul;
//         position.x += sin(position.y * 0.05 * sin(ticksPassed * 0.001283942) + ticksPassed * 0.012942342) * 0.4 * inf4 * pMul;
//         position.y += sin(position.x * 0.05 * sin(ticksPassed * 0.001829482) + ticksPassed * 0.012981328) * 0.35 * inf4 * pMul;
//         position.z += sin(position.y * 0.13 * sin(ticksPassed * 0.02834472) + ticksPassed * 0.023482934) * 0.1 * inf5 * pMul;
//         position.z += sin(position.x * 0.124 * sin(ticksPassed * 0.00184298) + ticksPassed * 0.018394082) * 0.05 * inf6 * pMul;
//     }
//     //position = modelViewMat * position;
//     gl_Position = gl_ProjectionMatrix * position;
//     gl_FrontColor = gl_Color;
//     gl_FogFragCoord = length(position.xyz);
// }
