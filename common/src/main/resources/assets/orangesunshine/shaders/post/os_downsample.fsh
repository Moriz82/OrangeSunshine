#version 330

// L1 (library section 2): bright pass into the quarter-resolution buffer QA. L is OsLowRes (library legend).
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
    vec4 texel = texture(InSampler, texCoord);
    fragColor = vec4(fx_bright_pass(texel.rgb, L.Threshold), texel.a);
}
