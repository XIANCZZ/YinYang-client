#version 330

// Liquid glass: frosted backdrop, lensing at the edges, a little colour fringing and a lit rim.
uniform sampler2D Sampler0; // blurred backdrop
uniform sampler2D Sampler1; // sharp backdrop

in vec4 tint;
in vec2 local;
flat in vec2 halfSize;
flat in float radius;
flat in float opacity;
flat in float margin;

out vec4 fragColor;

// Distance to the edge of the rounded rectangle, in screen pixels. Negative inside.
float shape(vec2 p) {
    vec2 q = abs(p) - halfSize + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
    float d = shape(local);
    float cover = clamp(0.5 - d, 0.0, 1.0);

    // A soft shadow around the pane, falling slightly downwards.
    float fall = clamp(1.0 - shape(local - vec2(0.0, margin * 0.3)) / (margin * 0.9), 0.0, 1.0);
    float shade = 0.34 * fall * fall * (1.0 - cover);
    if (cover <= 0.0) {
        if (shade <= 0.004) {
            discard;
        }
        fragColor = vec4(0.0, 0.0, 0.0, shade * opacity);
        return;
    }

    vec2 slope = vec2(shape(local + vec2(1.0, 0.0)) - shape(local - vec2(1.0, 0.0)),
                      shape(local + vec2(0.0, 1.0)) - shape(local - vec2(0.0, 1.0)));
    vec2 normal = length(slope) > 0.0001 ? normalize(slope) : vec2(0.0);

    // 0 in the middle, rising to 1 at the rim, like the curved side of a drop.
    float bevel = min(max(radius * 1.25, 10.0), min(halfSize.x, halfSize.y));
    float rim = clamp(1.0 + d / bevel, 0.0, 1.0);
    float bend = rim * rim * rim;

    vec2 texel = 1.0 / vec2(textureSize(Sampler1, 0));
    vec2 uv = gl_FragCoord.xy * texel;
    // Screen space counts down, texture space counts up.
    vec2 shift = vec2(-normal.x, normal.y) * bend * bevel * 1.15 * texel;
    float clarity = 0.06 + 0.62 * rim * rim;

    vec2 red = uv + shift * 1.14;
    vec2 green = uv + shift;
    vec2 blue = uv + shift * 0.86;
    vec3 color;
    color.r = mix(texture(Sampler0, red).r, texture(Sampler1, red).r, clarity);
    color.g = mix(texture(Sampler0, green).g, texture(Sampler1, green).g, clarity);
    color.b = mix(texture(Sampler0, blue).b, texture(Sampler1, blue).b, clarity);

    float luma = dot(color, vec3(0.299, 0.587, 0.114));
    color = mix(vec3(luma), color, 1.35);
    color = mix(color, tint.rgb, tint.a);

    // Sheen across the top half.
    float height = local.y / halfSize.y;
    color += 0.075 * clamp((0.1 - height) / 1.1, 0.0, 1.0);

    // A thin bright rim, strongest where the light comes from (top left) and leaves (bottom right).
    float edge = clamp(1.0 + d / 2.2, 0.0, 1.0);
    float lit = dot(normal, normalize(vec2(-0.55, -1.0)));
    float spark = pow(max(lit, 0.0), 2.0) + 0.55 * pow(max(-lit, 0.0), 3.0);
    color += edge * (0.10 + 0.50 * spark);
    color += rim * rim * 0.035;

    float alpha = cover + shade;
    fragColor = vec4(color * (cover / alpha), alpha * opacity);
}
