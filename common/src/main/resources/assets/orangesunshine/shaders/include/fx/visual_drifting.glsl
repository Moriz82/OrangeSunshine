// include/fx/visual_drifting.glsl: world-anchored drifting, the underwater flow term and the object-alteration bend (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// The drift field at a world position: per octave two periodic noise values set the phase of a displacement that
// turns once per drift cycle (`phase` in cycles), so the field belongs to the surface and wraps with CameraPosFrac.
// `size` is the octave in blocks (the cell count over the 60 block wrap is rounded, so 0.6 gives 100 and 4 gives 15).
// The vector is at most 1 long (ruling P4-R15, M4), so an octave never moves content beyond its amplitude.
vec2 fx_drift_octave(vec3 worldPos, float size, float phase, float seed) {
    float cells = floor(FX_WORLD_WRAP / size + 0.5);
    float a = fx_noise_periodic(worldPos, cells, seed);
    float b = fx_noise_periodic(worldPos, cells, seed + 17.0);
    float p = phase * FX_TAU;
    vec2 v = vec2(sin(p + a * FX_TAU), cos(p + b * FX_TAU));
    return v / max(1.0, length(v));
}

// The largest share of its projected cell an octave may move content (library 4.1, tuned in 0.16 to 0.30).
const float FX_DRIFT_CELL_SHARE = 0.18;

// visual_drifting, library 4.1 distance rule (ruling P4-R15, I3): the amplitude (h) one octave of `size` blocks may
// have at a pixel whose footprint is `footprint` blocks per pixel. The listed amplitude `amp` is the maximum near the
// camera. Farther out an octave moves content by at most 0.18 of its projected cell, so the field never folds, and it
// fades to 0 while its cell shrinks from 12 to 8 pixels, so far ground never aliases. invHeight is 1 / height in px.
float fx_drift_limit(float amp, float size, float footprint, float invHeight) {
    float cellPx = size / max(footprint, 1e-5);
    return min(amp, FX_DRIFT_CELL_SHARE * cellPx * invHeight) * smoothstep(8.0, 12.0, cellPx);
}

// visual_drifting: low-frequency local texture contrast (ruling P4-R15, I4), 0 on flat areas, 1 on textured ones. The
// spread of 8 taps on rings of 6 and 12 pixels changes slowly from pixel to pixel, so the mask never frays an edge.
float fx_drift_texture(vec2 uv, sampler2D tex, vec2 invSize) {
    float l[8];
    vec2 r1 = 6.0 * invSize;
    vec2 r2 = 8.5 * invSize;
    l[0] = fx_luma(textureLod(tex, uv + vec2(r1.x, 0.0), 0.0).rgb);
    l[1] = fx_luma(textureLod(tex, uv - vec2(r1.x, 0.0), 0.0).rgb);
    l[2] = fx_luma(textureLod(tex, uv + vec2(0.0, r1.y), 0.0).rgb);
    l[3] = fx_luma(textureLod(tex, uv - vec2(0.0, r1.y), 0.0).rgb);
    l[4] = fx_luma(textureLod(tex, uv + r2, 0.0).rgb);
    l[5] = fx_luma(textureLod(tex, uv - r2, 0.0).rgb);
    l[6] = fx_luma(textureLod(tex, uv + vec2(r2.x, -r2.y), 0.0).rgb);
    l[7] = fx_luma(textureLod(tex, uv + vec2(-r2.x, r2.y), 0.0).rgb);
    float mean = 0.0;
    for (int i = 0; i < 8; i++) {
        mean += l[i];
    }
    mean *= 0.125;
    float dev = 0.0;
    for (int i = 0; i < 8; i++) {
        dev += abs(l[i] - mean);
    }
    return smoothstep(0.01, 0.06, dev * 0.125);
}

// visual_drifting, library visual/visual_drifting (F1): two octaves of flow noise at the world position, returned as an
// offset in uv. octaves = (DriftSmall, DriftLarge, DriftLargeMix, DriftPhase). amp is in h. Coverage by wiki level:
// 1 periphery and texture, 2 and 3 texture, 4 the full field. level is the blended level row (P4-R13): the periphery
// mask fades out from level 1 to 2 and the full field fades in from 3 to 4. Flat areas keep 0.6 of the motion (I4).
// The large octave weighs DriftLargeMix against 0.5 of the small one. Above 1 the mix raises the amplitude of the large
// octave instead, inside its distance rule, so the field still never folds (ruling P4-R21).
// footprint is the pixel footprint in blocks (fx_footprint): each octave keeps the distance rule of fx_drift_limit.
// keepMask is 1 on pixels the surface term leaves alone (hand and sky).
vec2 fx_visual_drifting(
    vec2 uv,
    vec3 worldPos,
    float footprint,
    float amp,
    float level,
    vec4 octaves,
    sampler2D tex,
    vec2 invSize,
    float aspect,
    float keepMask
) {
    if (amp <= 0.0 || keepMask > 0.5) {
        return vec2(0.0);
    }
    float aSmall = fx_drift_limit(amp, octaves.x, footprint, invSize.y);
    vec2 field = fx_drift_octave(worldPos, octaves.x, octaves.w, 11.0) * 0.5 * aSmall;
    if (octaves.z > 0.0) {
        float aLarge = fx_drift_limit(amp * max(octaves.z, 1.0), octaves.y, footprint, invSize.y);
        field += fx_drift_octave(worldPos, octaves.y, octaves.w, 41.0) * min(octaves.z, 1.0) * aLarge;
    }
    field /= 0.5 + min(octaves.z, 1.0);
    float coverage = mix(mix(0.6, 1.0, fx_drift_texture(uv, tex, invSize)), 1.0, clamp(level - 3.0, 0.0, 1.0));
    coverage *= mix(smoothstep(0.35, 0.7, length(uv - 0.5)), 1.0, clamp(level - 1.0, 0.0, 1.0));
    return field * coverage * vec2(1.0 / aspect, 1.0);
}

// visual_drifting, library visual/object_alteration (F1): the large octave as a bend weighted toward the frame edges,
// returned as an offset in uv. amount is in h and keeps the distance rule of fx_drift_limit (ruling P4-R15, I3). The
// edge weight rises from 0.1 to 0.7 of the half diagonal (M16). keepMask is 1 on hand and sky pixels.
vec2 fx_object_bend(
    vec2 uv,
    vec3 worldPos,
    float footprint,
    float aspect,
    float amount,
    float driftLarge,
    float driftPhase,
    float invHeight,
    float keepMask
) {
    if (amount <= 0.0 || driftLarge <= 0.0 || keepMask > 0.5) {
        return vec2(0.0);
    }
    vec2 field = fx_drift_octave(worldPos, driftLarge, driftPhase, 41.0);
    float edge = smoothstep(0.1, 0.7, length((uv - 0.5) * 2.0));
    return field * fx_drift_limit(amount, driftLarge, footprint, invHeight) * edge * vec2(1.0 / aspect, 1.0);
}

// visual_drifting, 1.16.5 distort_flow (ruling P4-R15, I15): the two-phase cross-faded water flow. The flow map
// (flow.png rg = direction, a = phase offset) is read at the screen position. Each phase slides the image by up to
// `flow` (h) along the flow direction over one 4 s cycle (16/64 Hz), and the two phases half a cycle apart cross-fade,
// so the slide never jumps back. Returns the two source uvs. weightA is the weight of the first, the second has
// 1 - weightA. The 1.16.5 jump vector is left out: it offset a tiling texture and would shift the whole frame here.
vec4 fx_flow_uv(
    vec2 uv,
    float t,
    float flow,
    sampler2D flowTex,
    float aspect,
    out float weightA
) {
    vec3 map = texture(flowTex, uv * vec2(aspect, 1.0) * 0.75).rga;
    vec2 dir = (map.xy * 2.0 - 1.0) * flow * vec2(1.0 / aspect, 1.0);
    float time = t * 0.25 + map.z;
    float pa = fract(time);
    float pb = fract(time + 0.5);
    weightA = 1.0 - abs(1.0 - 2.0 * pa);
    return vec4(uv - dir * pa, uv - dir * pb);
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
