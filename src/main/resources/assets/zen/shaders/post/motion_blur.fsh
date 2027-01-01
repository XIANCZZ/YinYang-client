#version 330

// Mixes this frame with the previous result, which is what leaves the soft trail.
uniform sampler2D MainSampler;
uniform sampler2D PrevSampler;

layout(std140) uniform BlurConfig {
    float Blend; // how much of the previous picture stays
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 now = texture(MainSampler, texCoord).rgb;
    vec3 before = texture(PrevSampler, texCoord).rgb;
    fragColor = vec4(mix(now, before, Blend), 1.0);
}
