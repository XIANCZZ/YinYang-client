#version 330

uniform sampler2D Sampler0;

in vec2 uv;

out vec4 fragColor;

void main() {
    vec2 o = 1.0 / vec2(textureSize(Sampler0, 0));
    vec3 sum = texture(Sampler0, uv).rgb * 4.0;
    sum += texture(Sampler0, uv + vec2(o.x, o.y)).rgb;
    sum += texture(Sampler0, uv + vec2(-o.x, o.y)).rgb;
    sum += texture(Sampler0, uv + vec2(o.x, -o.y)).rgb;
    sum += texture(Sampler0, uv + vec2(-o.x, -o.y)).rgb;
    fragColor = vec4(sum / 8.0, 1.0);
}
