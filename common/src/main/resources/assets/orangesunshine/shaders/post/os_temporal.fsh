#version 330

// F3 temporal pass (library section 2): tracers, frame hold and scenery slicing. InSampler is the F2 output,
// HistorySampler is the persistent frame. Block instance name: T is OsTemporal (library legend).
// Every fx_ body is an identity in Plan 4 Task 5, so this pass copies InSampler until Tasks 8 to 11 fill them in.
#moj_import <orangesunshine:fx/common.glsl>
#moj_import <orangesunshine:fx/tracers.glsl>
#moj_import <orangesunshine:fx/slicing.glsl>

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform OsTemporal {
    float TracerWeight;
    float TracerHue;
    float HoldMix;
    float DitherSeed;
    float Time;
    float InvWidth;
    float InvHeight;
    float SliceAmount;
    float SliceCount;
    float SliceAngle;
    float SliceOffset;
    float SliceDelayed;
    float SliceStep;
    float SliceFringe;
    float Seed;
} T;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 uv = texCoord;
    float aspect = T.InvHeight / T.InvWidth;
    vec4 texel = texture(InSampler, uv);
    vec3 c = texel.rgb;
    c = fx_tracers(c, uv, HistorySampler, gl_FragCoord.xy, T.TracerWeight, T.TracerHue, T.HoldMix, T.DitherSeed);
    c = fx_slicing(c, uv, HistorySampler, aspect, T.Time, T.SliceAmount, T.SliceCount, T.SliceAngle, T.SliceOffset,
            T.SliceDelayed, T.SliceStep, T.SliceFringe, T.Seed);
    fragColor = vec4(c, texel.a);
}
