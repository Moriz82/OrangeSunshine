#version 330

// Client test readback only (R2Debug): 1 where the main depth at post time is below the clear value 1, so where
// the first-person hand was drawn.

uniform sampler2D HandDepthSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    float hand = texture(HandDepthSampler, texCoord).r < 1.0 ? 1.0 : 0.0;
    fragColor = vec4(hand, hand, hand, 1.0);
}
