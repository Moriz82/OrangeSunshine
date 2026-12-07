#version 330

// L2 and L3 (library section 2): separable 9-tap blur between QA and QB. BlurDirX and BlurDirY select the axis,
// the per-tap UV step is the direction times the texel size. L is OsLowRes (library legend).
// The fx_ body is an identity in Plan 4 Task 5.
#moj_import <orangesunshine:fx/common.glsl>
#moj_import <orangesunshine:fx/blur_mix.glsl>

uniform sampler2D InSampler;

layout(std140) uniform OsLowRes {
    float InvWidth;
    float InvHeight;
    float BlurDirX;
    float BlurDirY;
    float Threshold;
    float AfterDecay;
    float AfterInject;
    float AfterMotion;
} L;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 tapStep = vec2(L.BlurDirX, L.BlurDirY) * vec2(L.InvWidth, L.InvHeight);
    fragColor = vec4(fx_blur9(InSampler, texCoord, tapStep), 1.0);
}
