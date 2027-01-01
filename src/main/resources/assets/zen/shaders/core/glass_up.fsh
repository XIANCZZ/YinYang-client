#version 330

uniform sampler2D Sampler0;

in vec2 uv;

out vec4 fragColor;

void main() {
    vec2 o = 0.5 / vec2(textureSize(Sampler0, 0));
    vec3 sum = texture(Sampler0, uv + vec2(-2.0 * o.x, 0.0)).rgb;
    sum += texture(Sampler0, uv + vec2(2.0 * o.x, 0.0)).rgb;
    sum += texture(Sampler0, uv + vec2(0.0, -2.0 * o.y)).rgb;
    sum += texture(Sampler0, uv + vec2(0.0, 2.0 * o.y)).rgb;
    sum += texture(Sampler0, uv + vec2(o.x, o.y)).rgb * 2.0;
    sum += texture(Sampler0, uv + vec2(-o.x, o.y)).rgb * 2.0;
    sum += texture(Sampler0, uv + vec2(o.x, -o.y)).rgb * 2.0;
    sum += texture(Sampler0, uv + vec2(-o.x, -o.y)).rgb * 2.0;
    fragColor = vec4(sum / 12.0, 1.0);
}
