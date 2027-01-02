#version 330

// Five skies made from maths alone, picked by Style.
layout(std140) uniform CustomSky {
    mat4 InverseView; // screen position back to a direction in the world
    float Time;       // seconds
    float Style;
};

in vec2 texCoord;

out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * 0.3183099 + vec3(0.1, 0.2, 0.3));
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x),
                   mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),
                   mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float clouds(vec3 p) {
    float sum = 0.0;
    float size = 0.5;
    for (int i = 0; i < 5; i++) {
        sum += size * noise(p);
        p = p * 2.03 + vec3(1.7);
        size *= 0.5;
    }
    return sum;
}

// Small round points, one at most in each little cube of the sky.
float stars(vec3 dir, float scale, float share) {
    vec3 p = dir * scale;
    vec3 cell = floor(p);
    float pick = hash(cell);
    if (pick > share) return 0.0;
    float twinkle = 0.7 + 0.3 * sin(Time * 2.0 + pick * 900.0);
    return smoothstep(0.32, 0.05, length(fract(p) - 0.5)) * twinkle;
}

vec3 galaxy(vec3 d) {
    vec3 col = mix(vec3(0.03, 0.02, 0.09), vec3(0.01, 0.01, 0.04), clamp(d.y, 0.0, 1.0));
    float cloud = clouds(d * 3.0 + vec3(Time * 0.004));
    col += vec3(0.38, 0.12, 0.55) * pow(cloud, 3.0) * 1.6;
    col += vec3(0.05, 0.30, 0.45) * pow(clouds(d * 4.5 + 7.0), 3.0) * 1.4;
    float band = exp(-pow(dot(d, normalize(vec3(0.5, 0.7, -0.3))) * 4.0, 2.0));
    col += vec3(0.45, 0.40, 0.60) * band * clouds(d * 9.0) * 0.6;
    col += vec3(stars(d, 90.0, 0.05) + stars(d, 200.0, 0.06 + band * 0.2) * 0.6);
    return col;
}

vec3 aurora(vec3 d) {
    vec3 col = mix(vec3(0.03, 0.10, 0.13), vec3(0.01, 0.02, 0.07), clamp(d.y * 1.5, 0.0, 1.0));
    col += vec3(stars(d, 110.0, 0.04)) * clamp(d.y * 3.0, 0.0, 1.0);
    if (d.y > 0.02) {
        vec2 roof = d.xz / (d.y + 0.25);
        for (int i = 0; i < 3; i++) {
            float k = float(i);
            float bend = noise(vec3(roof.x * 0.7 + k * 5.0, roof.y * 0.3, Time * 0.06)) * 3.0;
            float line = exp(-pow((roof.y - 1.6 + k * 1.3 - bend + 1.5) * 2.2, 2.0));
            float rays = 0.45 + 0.55 * noise(vec3(roof.x * 9.0, k, Time * 0.5));
            vec3 tint = mix(vec3(0.15, 0.95, 0.55), vec3(0.55, 0.30, 0.95), k / 2.0);
            col += tint * line * rays * smoothstep(0.02, 0.2, d.y) * 0.7;
        }
    }
    return col;
}

vec3 sunset(vec3 d) {
    float up = clamp(d.y, 0.0, 1.0);
    vec3 col = mix(vec3(1.00, 0.55, 0.28), vec3(0.86, 0.22, 0.52), smoothstep(0.0, 0.18, up));
    col = mix(col, vec3(0.16, 0.07, 0.34), smoothstep(0.12, 0.65, up));
    col += vec3(stars(d, 130.0, 0.035)) * smoothstep(0.45, 0.8, up);
    vec3 sun = normalize(vec3(0.0, 0.22, 1.0));
    float away = length(d - sun);
    col += vec3(1.0, 0.45, 0.25) * exp(-away * 5.0) * 0.5;
    float disc = smoothstep(0.205, 0.198, away);
    // Dark slits that widen towards the bottom of the sun.
    float low = clamp((sun.y - d.y) / 0.2 + 0.2, 0.0, 1.0);
    disc *= step(low * 0.6, fract(d.y * 42.0 - Time * 0.25));
    return mix(col, mix(vec3(1.0, 0.18, 0.45), vec3(1.0, 0.92, 0.40), clamp((d.y - sun.y) / 0.4 + 0.5, 0.0, 1.0)), disc);
}

vec3 candy(vec3 d) {
    float up = clamp(d.y, 0.0, 1.0);
    vec3 col = mix(vec3(1.00, 0.82, 0.90), vec3(0.55, 0.74, 1.00), smoothstep(0.0, 0.6, up));
    float puff = smoothstep(0.48, 0.72, clouds(vec3(d.x, d.y * 2.6, d.z) * 3.2 + vec3(Time * 0.012, 0.0, 0.0)));
    vec3 white = mix(vec3(1.00, 0.70, 0.84), vec3(1.0, 0.97, 0.99), smoothstep(0.05, 0.45, up));
    return mix(col, white, puff * smoothstep(-0.02, 0.1, d.y));
}

vec3 yinYang(vec3 d) {
    vec3 col = mix(vec3(0.16, 0.16, 0.19), vec3(0.02, 0.02, 0.03), clamp(d.y * 1.4, 0.0, 1.0));
    col += vec3(stars(d, 100.0, 0.05));
    vec3 middle = normalize(vec3(0.0, 0.42, 1.0));
    vec3 right = normalize(cross(middle, vec3(0.0, 1.0, 0.0)));
    vec3 top = cross(right, middle);
    if (dot(d, middle) <= 0.0) return col;

    float turn = Time * 0.08;
    vec2 p = vec2(dot(d, right), dot(d, top)) / 0.24;
    p = mat2(cos(turn), sin(turn), -sin(turn), cos(turn)) * p;
    float r = length(p);
    col += vec3(0.55, 0.55, 0.62) * exp(-max(r - 1.0, 0.0) * 5.0) * step(1.0, r) * 0.45;
    if (r >= 1.0) return col;

    float light = step(0.0, p.x);
    float upper = length(p - vec2(0.0, 0.5));
    float lower = length(p - vec2(0.0, -0.5));
    if (upper < 0.5) light = 1.0;
    if (lower < 0.5) light = 0.0;
    if (upper < 0.15) light = 0.0;
    if (lower < 0.15) light = 1.0;
    return mix(vec3(0.05, 0.05, 0.07), vec3(0.93, 0.93, 0.96), light);
}

void main() {
    vec2 screen = texCoord * 2.0 - 1.0;
    vec4 near = InverseView * vec4(screen, -1.0, 1.0);
    vec4 far = InverseView * vec4(screen, 1.0, 1.0);
    vec3 d = normalize(far.xyz / far.w - near.xyz / near.w);

    int style = int(Style + 0.5);
    vec3 col = style == 1 ? aurora(d) : style == 2 ? sunset(d) : style == 3 ? candy(d) : style == 4 ? yinYang(d) : galaxy(d);
    fragColor = vec4(col, 1.0);
}
