#version 330

// F1 warp pass, vertex stage: the full-screen triangle of core/screenquad, and the outline of the hand for the depth
// warps (ruling P4-R21, N3). The outline is the same at the three vertices, so it is found three times per frame and
// not once per pixel.
#moj_import <orangesunshine:fx/common.glsl>
#moj_import <orangesunshine:fx/world.glsl>

uniform sampler2D HandDepthSampler;

out vec2 texCoord;
flat out vec4 handLeft;
flat out vec4 handLeftDiagonal;
flat out vec4 handRight;
flat out vec4 handRightDiagonal;

void main() {
    vec2 uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
    texCoord = uv;
    handLeft = fx_hand_reach(0.0, 1.0, HandDepthSampler);
    handLeftDiagonal = fx_hand_reach(0.0, 0.0, HandDepthSampler);
    handRight = fx_hand_reach(0.5, 1.0, HandDepthSampler);
    handRightDiagonal = fx_hand_reach(0.5, 0.0, HandDepthSampler);
}
