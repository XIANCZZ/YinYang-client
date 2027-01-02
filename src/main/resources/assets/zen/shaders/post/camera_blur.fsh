#version 330

// Blurs each pixel along the way it travelled on screen since the last frame.
uniform sampler2D MainSampler;
uniform sampler2D MainDepthSampler;

layout(std140) uniform CameraBlur {
    mat4 Reproject; // screen position now to screen position last frame
    float Strength; // share of the frame's movement that gets smeared
};

in vec2 texCoord;

out vec4 fragColor;

const int SAMPLES = 16;

void main() {
    float depth = texture(MainDepthSampler, texCoord).r;
    vec4 before = Reproject * vec4(vec3(texCoord, depth) * 2.0 - 1.0, 1.0);

    vec2 move = vec2(0.0);
    if (before.w > 0.0) {
        move = (texCoord - (before.xy / before.w * 0.5 + 0.5)) * Strength;
    }
    float length2 = length(move);
    if (length2 < 0.0005) {
        fragColor = vec4(texture(MainSampler, texCoord).rgb, 1.0);
        return;
    }
    if (length2 > 0.08) move *= 0.08 / length2;

    // Shifting the samples by a different amount on each pixel hides the steps between them.
    float shift = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 sum = vec3(0.0);
    for (int i = 0; i < SAMPLES; i++) {
        sum += texture(MainSampler, texCoord + move * ((float(i) + shift) / float(SAMPLES) - 0.5)).rgb;
    }
    fragColor = vec4(sum / float(SAMPLES), 1.0);
}
