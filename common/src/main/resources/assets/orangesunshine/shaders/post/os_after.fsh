#version 330

// L4 (library section 2): motion-weighted colour plus bright injection, decay, ping-pong between AfterA and AfterB.
// InSampler is the frame (4-tap box at quarter resolution), BlurSampler is QA (the bright pass), AfterSampler is the
// previous buffer. L is OsLowRes (library legend). The fx_ body is an identity in Plan 4 Task 5.
#moj_import <orangesunshine:fx/common.glsl>
#moj_import <orangesunshine:fx/after.glsl>

uniform sampler2D InSampler;
uniform sampler2D BlurSampler;
uniform sampler2D AfterSampler;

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
    vec2 o = vec2(L.InvWidth, L.InvHeight) * 0.5;
    vec3 cur = 0.25 * (texture(InSampler, texCoord + vec2(-o.x, -o.y)).rgb
            + texture(InSampler, texCoord + vec2(o.x, -o.y)).rgb
            + texture(InSampler, texCoord + vec2(-o.x, o.y)).rgb
            + texture(InSampler, texCoord + vec2(o.x, o.y)).rgb);
    vec3 bright = texture(BlurSampler, texCoord).rgb;
    vec4 prev = texture(AfterSampler, texCoord);
    fragColor = fx_after_update(prev, cur, bright, L.AfterDecay, L.AfterInject, L.AfterMotion);
}
