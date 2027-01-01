#version 330

// Zen's own menu background: a night sky with aurora (or a sunset), layered mountains and pines.
layout(std140) uniform ZenBackdrop {
    vec4 screen;   // width, height, time in seconds, style (0 aurora, 1 sunset, 3 colour, 4 none, 5 nebula, 6 waves, 7 synthwave, 8 sakura, 10 yin yang)
    vec4 look;     // mouse x, mouse y (-1..1), logo height from the bottom (0..1), logo radius in pixels
    vec4 accent;
    vec4 deep;
    vec4 flat_color; // used by the "Colour" and "None" styles
};

in vec2 uv;

out vec4 fragColor;

float hash(float n) {
    return fract(sin(n * 127.1) * 43758.5453);
}

float hash2(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(float x) {
    float i = floor(x);
    float f = fract(x);
    return mix(hash(i), hash(i + 1.0), f * f * (3.0 - 2.0 * f));
}

float ridge(float x) {
    return noise(x) * 0.62 + noise(x * 2.3 + 17.0) * 0.26 + noise(x * 5.9 + 41.0) * 0.12;
}

float pines(float x, float density, float height) {
    float cell = floor(x * density);
    float local = abs(fract(x * density) - 0.5) * 2.0;
    float tall = height * (0.35 + 0.65 * hash(cell + 3.0));
    float shape = max(0.0, 1.0 - local * 1.15);
    // Jagged edges, like branches.
    return tall * shape * (0.86 + 0.14 * step(0.5, fract(shape * 5.0)));
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1.0, 0.0)), f.x),
               mix(hash2(i + vec2(0.0, 1.0)), hash2(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float sum = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 5; i++) {
        sum += amp * vnoise(p);
        p = p * 2.03 + vec2(11.3, 7.9);
        amp *= 0.5;
    }
    return sum;
}

float starfield(vec2 p, float scale, float time) {
    vec2 space = p * scale;
    vec2 cell = floor(space);
    if (hash2(cell) < 0.92) return 0.0;
    vec2 centre = 0.2 + 0.6 * vec2(hash2(cell + 7.0), hash2(cell + 13.0));
    float away = length(fract(space) - centre);
    float twinkle = 0.6 + 0.4 * sin(time * (1.0 + 2.0 * hash2(cell + 31.0)) + hash2(cell + 5.0) * 60.0);
    return (smoothstep(0.09, 0.0, away) + 0.15 * smoothstep(0.3, 0.0, away)) * twinkle;
}

// One streak across the sky every few seconds.
float shootingStar(vec2 p, float time, float aspect) {
    float n = floor(time / 6.0);
    float t = mod(time, 6.0);
    if (t > 1.0) return 0.0;
    vec2 start = vec2((0.3 + 0.7 * hash(n)) * aspect, 0.72 + 0.25 * hash(n + 9.0));
    vec2 dir = normalize(vec2(-1.0, -0.42));
    vec2 d = p - (start + dir * t * 0.8);
    float along = dot(d, -dir);
    float across = length(d + dir * along);
    return smoothstep(0.004, 0.0, across) * step(0.0, along) * smoothstep(0.24, 0.0, along) * (1.0 - t);
}

// Small lights drifting upward.
float motes(vec2 p, float time) {
    float light = 0.0;
    for (int i = 0; i < 2; i++) {
        float n = float(i);
        vec2 space = p * (9.0 + 5.0 * n) + vec2(sin(time * 0.3 + p.y * 4.0 + n) * 0.5, -time * (0.22 + 0.1 * n));
        vec2 cell = floor(space);
        if (hash2(cell + n * 41.0) < 0.82) continue;
        vec2 centre = 0.3 + 0.4 * vec2(hash2(cell + 3.0), hash2(cell + 17.0));
        float away = length(fract(space) - centre);
        float pulse = 0.5 + 0.5 * sin(time * 1.7 + hash2(cell) * 40.0);
        light += (smoothstep(0.07, 0.0, away) + 0.25 * smoothstep(0.3, 0.0, away)) * pulse;
    }
    return light;
}

// Drifting clouds in the accent colours, with stars.
vec3 nebula(vec2 p, float time, float aspect) {
    vec2 q = p * 2.2;
    vec2 warp = vec2(fbm(q + time * 0.02), fbm(q + vec2(5.2, 1.3) - time * 0.015));
    float cloud = fbm(q + 2.4 * warp);
    float other = fbm(q * 1.4 - 1.8 * warp + 9.0);
    vec3 color = vec3(0.010, 0.012, 0.035);
    color += deep.rgb * smoothstep(0.35, 0.85, cloud) * 0.75;
    color += accent.rgb * pow(smoothstep(0.42, 0.90, other), 2.0) * 0.70;
    color += vec3(1.0, 0.75, 0.9) * pow(smoothstep(0.55, 0.95, cloud * other * 2.0), 3.0) * 0.35;
    color += vec3(0.9, 0.93, 1.0) * (starfield(p, 34.0, time) + 0.6 * starfield(p + 3.0, 71.0, time));
    color += vec3(0.9) * shootingStar(p, time, aspect);
    return color;
}

// Layered rolling waves under a low moon.
vec3 waves(vec2 p, float time, float aspect) {
    vec3 color = mix(mix(deep.rgb, vec3(0.02, 0.03, 0.09), 0.75), vec3(0.006, 0.010, 0.030), smoothstep(0.4, 1.0, p.y));
    color += vec3(0.85, 0.9, 1.0) * starfield(p, 40.0, time) * smoothstep(0.6, 0.85, p.y);
    float away = length(p - vec2(aspect * 0.80, 0.77));
    color = mix(color, vec3(0.94, 0.96, 1.0), smoothstep(0.062, 0.058, away));
    color += accent.rgb * exp(-away * 7.0) * 0.30;
    for (int i = 0; i < 5; i++) {
        float n = float(i);
        float height = 0.55 - 0.11 * n + 0.045 * sin(p.x * (3.0 + n * 0.7) + time * (0.45 + 0.12 * n) + n * 2.0)
                + 0.018 * sin(p.x * (9.0 + n) - time * (0.7 + 0.1 * n));
        float cover = smoothstep(height + 0.003, height - 0.003, p.y);
        float shade = 1.0 - 2.2 * max(height - p.y, 0.0);
        color = mix(color, mix(deep.rgb, accent.rgb, n / 4.0) * (0.22 + 0.09 * n) * shade, cover);
        float crest = exp(-abs(p.y - height) * 190.0);
        float glint = step(0.6, vnoise(vec2(p.x * 60.0 + time * 2.0, n * 9.0)));
        color += mix(accent.rgb, vec3(1.0), 0.35) * crest * (0.22 + 0.35 * glint);
    }
    return color;
}

// A striped sun over a neon grid that rolls toward you.
vec3 synthwave(vec2 p, float time, float aspect) {
    float horizon = 0.36;
    float x = p.x - aspect * 0.5;
    vec3 color;
    if (p.y >= horizon) {
        float up = (p.y - horizon) / (1.0 - horizon);
        color = mix(vec3(0.55, 0.08, 0.42), vec3(0.09, 0.03, 0.20), smoothstep(0.0, 0.45, up));
        color = mix(color, vec3(0.015, 0.008, 0.055), smoothstep(0.4, 1.0, up));
        color += vec3(0.9, 0.85, 1.0) * starfield(p, 38.0, time) * smoothstep(0.35, 0.8, up);
        vec2 sun = vec2(x, p.y - (horizon + 0.045));
        float away = length(sun);
        float disc = smoothstep(0.163, 0.157, away);
        if (sun.y < 0.03) disc *= step(0.18 - sun.y * 1.4, fract(sun.y * 30.0 + time * 0.25));
        color = mix(color, mix(vec3(1.0, 0.16, 0.55), vec3(1.0, 0.86, 0.35), clamp(sun.y / 0.32 + 0.5, 0.0, 1.0)), disc);
        color += vec3(1.0, 0.25, 0.55) * exp(-away * 5.5) * 0.30;
        // Dark peaks to either side.
        float height = horizon + (0.02 + 0.17 * ridge(p.x * 5.0 + 3.0)) * smoothstep(0.12, 0.55, abs(x));
        float cover = smoothstep(height + 0.002, height - 0.002, p.y);
        color = mix(color, vec3(0.040, 0.010, 0.085), cover);
        color += accent.rgb * exp(-abs(p.y - height) * 230.0) * 0.45 * smoothstep(0.12, 0.3, abs(x));
    } else {
        float below = horizon - p.y;
        float depth = 0.22 / (below + 0.012);
        vec2 grid = vec2(x * depth * 3.4, depth + time * 0.7);
        vec2 width = vec2(x * 0.0 + depth * 0.011, depth * depth * 0.012) + 0.012;
        vec2 line = smoothstep(width, vec2(0.0), 0.5 - abs(fract(grid) - 0.5));
        color = vec3(0.030, 0.006, 0.065);
        color += mix(accent.rgb, vec3(1.0, 0.2, 0.7), 0.35) * max(line.x, line.y) * smoothstep(0.0, 0.14, below) * 0.85;
        color += vec3(0.9, 0.2, 0.55) * exp(-below * 14.0) * 0.55;
    }
    return color;
}

// Dusk, a pale moon and falling blossom.
vec3 sakura(vec2 p, float time, float aspect) {
    vec3 color = mix(vec3(0.98, 0.56, 0.55), vec3(0.40, 0.20, 0.45), smoothstep(0.10, 0.55, p.y));
    color = mix(color, vec3(0.07, 0.05, 0.18), smoothstep(0.45, 1.0, p.y));
    color += vec3(1.0, 0.9, 0.95) * starfield(p, 36.0, time) * smoothstep(0.65, 0.95, p.y);
    float away = length(p - vec2(aspect * 0.78, 0.72));
    color = mix(color, vec3(1.0, 0.93, 0.92), smoothstep(0.101, 0.097, away) * (0.92 + 0.08 * fbm(p * 22.0)));
    color += vec3(1.0, 0.65, 0.75) * exp(-away * 6.0) * 0.28;
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float height = 0.27 - 0.085 * n + (0.20 - 0.04 * n) * ridge(p.x * (1.7 + 0.8 * n) + 23.0 * n);
        vec3 land = mix(vec3(0.42, 0.20, 0.38), vec3(0.070, 0.030, 0.100), n / 2.0);
        color = mix(color, land, smoothstep(height + 0.002, height - 0.002, p.y));
    }
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        vec2 space = p * (13.0 - 3.0 * n);
        space += vec2(time * (0.55 + 0.15 * n) + sin(time * 0.8 + p.y * 7.0 + n * 2.0) * 0.4, time * (0.75 + 0.2 * n));
        vec2 cell = floor(space);
        if (hash2(cell + n * 19.0) < 0.80) continue;
        vec2 d = fract(space) - (0.3 + 0.4 * vec2(hash2(cell + 2.0), hash2(cell + 8.0)));
        float turn = hash2(cell + 4.0) * 6.28 + time * (0.6 + hash2(cell + 6.0));
        d = mat2(cos(turn), -sin(turn), sin(turn), cos(turn)) * d;
        float petal = smoothstep(1.0, 0.75, length(d / vec2(0.15 + 0.02 * n, 0.085 + 0.012 * n)));
        color = mix(color, mix(vec3(1.0, 0.68, 0.80), vec3(1.0, 0.88, 0.92), hash2(cell + 12.0)), petal * (0.65 + 0.15 * n));
    }
    return color;
}

// A large, quiet yin yang turning slowly in the dark.
vec3 yinYang(vec2 pixel, vec2 res, float time, vec2 mouse) {
    vec2 p = (pixel - res * 0.5 + mouse * res.y * 0.012) / (res.y * 0.46);
    float soft = 2.0 / (res.y * 0.46);
    float turn = time * 0.06;
    p = mat2(cos(turn), -sin(turn), sin(turn), cos(turn)) * p;
    float r = length(p);
    float white = smoothstep(-soft, soft, p.x);
    white = mix(white, 1.0, smoothstep(0.5 + soft, 0.5 - soft, length(p - vec2(0.0, 0.5))));
    white = mix(white, 0.0, smoothstep(0.5 + soft, 0.5 - soft, length(p + vec2(0.0, 0.5))));
    white = mix(white, 0.0, smoothstep(0.13 + soft, 0.13 - soft, length(p - vec2(0.0, 0.5))));
    white = mix(white, 1.0, smoothstep(0.13 + soft, 0.13 - soft, length(p + vec2(0.0, 0.5))));
    vec3 color = vec3(0.028) + vec3(0.030) * exp(-r * r * 0.7);
    // Kept faint, so the buttons on top stay easy to read.
    color = mix(color, mix(vec3(0.012), vec3(0.15), white), smoothstep(1.0 + soft, 1.0 - soft, r));
    color += vec3(0.22) * smoothstep(soft * 1.5, 0.0, abs(r - 1.0));
    return color;
}

void main() {
    if (screen.w > 9.5) {
        vec3 scene = yinYang(uv * screen.xy, screen.xy, screen.z, look.xy);
        fragColor = vec4(scene + (hash2(uv * screen.xy) - 0.5) / 255.0, 1.0);
        return;
    }
    if (screen.w > 4.5) {
        float wide = screen.x / screen.y;
        vec2 p = vec2(uv.x * wide, uv.y);
        vec3 scene = screen.w > 7.5 ? sakura(p, screen.z, wide)
                : screen.w > 6.5 ? synthwave(p, screen.z, wide)
                : screen.w > 5.5 ? waves(p, screen.z, wide)
                : nebula(p + look.xy * 0.01, screen.z, wide);
        vec2 edge = uv - 0.5;
        scene *= 1.0 - 0.38 * dot(edge, edge);
        fragColor = vec4(scene + (hash2(uv * screen.xy) - 0.5) / 255.0, 1.0);
        return;
    }
    if (screen.w > 2.5) {
        // One colour, a little lighter at the top. "None" stays perfectly flat.
        float shade = screen.w > 3.5 ? 1.0 : 0.7 + 0.5 * uv.y;
        float grain = (hash2(uv * screen.xy) - 0.5) / 255.0;
        fragColor = vec4(flat_color.rgb * shade + grain, 1.0);
        return;
    }
    vec2 res = screen.xy;
    float time = screen.z;
    bool sunset = screen.w > 0.5;
    float aspect = res.x / res.y;
    vec2 pixel = uv * res;
    float px = 1.5 / res.y;
    vec2 mouse = look.xy;

    vec3 high = sunset ? vec3(0.070, 0.045, 0.170) : vec3(0.012, 0.022, 0.070);
    vec3 mid = sunset ? vec3(0.400, 0.150, 0.390) : vec3(0.045, 0.085, 0.205);
    vec3 low = sunset ? vec3(1.000, 0.520, 0.350) : vec3(0.095, 0.205, 0.330);
    vec3 color = mix(low, mid, smoothstep(0.18, 0.52, uv.y));
    color = mix(color, high, smoothstep(0.48, 0.95, uv.y));

    // Stars.
    vec2 starSpace = vec2(uv.x * aspect, uv.y) * 46.0 + mouse * 0.25;
    vec2 cell = floor(starSpace);
    float chance = hash2(cell);
    if (chance > 0.90) {
        vec2 centre = 0.2 + 0.6 * vec2(hash2(cell + 7.0), hash2(cell + 13.0));
        float away = length(fract(starSpace) - centre);
        float size = 0.03 + 0.06 * hash2(cell + 23.0);
        float twinkle = 0.65 + 0.35 * sin(time * (0.7 + 2.0 * hash2(cell + 31.0)) + chance * 60.0);
        float star = smoothstep(size, 0.0, away) + 0.18 * smoothstep(size * 4.0, 0.0, away);
        color += vec3(0.85, 0.90, 1.0) * star * twinkle * smoothstep(0.34, 0.75, uv.y) * (sunset ? 0.5 : 1.0);
    }

    if (sunset) {
        // A low sun with stripes cut out of its lower half.
        vec2 sun = vec2(0.82, 0.42) + mouse * 0.006;
        float away = length((uv - sun) * vec2(aspect, 1.0));
        float disc = smoothstep(0.16 + px, 0.16 - px, away);
        float below = sun.y - uv.y;
        if (below > 0.0) disc *= step(0.30 + below * 2.2, fract(below * 34.0));
        color = mix(color, mix(vec3(1.0, 0.36, 0.46), vec3(1.0, 0.85, 0.52), clamp((uv.y - sun.y) / 0.16 + 0.5, 0.0, 1.0)), disc);
        color += vec3(1.0, 0.50, 0.35) * exp(-away * 5.0) * 0.22;
    } else {
        // Aurora ribbons in the accent colour.
        for (int i = 0; i < 3; i++) {
            float n = float(i);
            float x = uv.x * aspect * (1.1 + 0.45 * n) + time * 0.025 * (n + 1.0) + n * 7.3 + mouse.x * 0.02;
            float base = 0.60 + 0.085 * n + 0.17 * (noise(x * 1.6) - 0.5) + 0.05 * sin(x * 2.4 + time * 0.12);
            float rise = uv.y - base;
            float glow = rise > 0.0 ? exp(-rise * (7.5 - n)) : exp(rise * 55.0);
            float streak = 0.45 + 0.55 * noise(x * 17.0 + time * 0.22) * (0.6 + 0.4 * noise(x * 5.0 - time * 0.15));
            vec3 ribbon = i == 1 ? deep.rgb : mix(accent.rgb, vec3(0.20, 0.95, 0.70), i == 0 ? 0.55 : 0.12);
            color += ribbon * glow * streak * (0.48 - 0.08 * n);
        }
        // Moon.
        vec2 moon = vec2(0.84, 0.80) + mouse * 0.008;
        float away = length((uv - moon) * vec2(aspect, 1.0));
        float body = smoothstep(0.038 + px, 0.038 - px, away);
        float shadow = smoothstep(0.036 - px, 0.036 + px, length((uv - moon - vec2(0.012, 0.010)) * vec2(aspect, 1.0)));
        color = mix(color, vec3(0.93, 0.95, 1.0), body * shadow);
        color += vec3(0.55, 0.65, 1.0) * exp(-away * 11.0) * 0.20;
    }

    vec2 sky = vec2(uv.x * aspect, uv.y);
    if (sunset) {
        float cloud = fbm(vec2(sky.x * 2.2 + time * 0.018, sky.y * 9.0));
        float band = smoothstep(0.34, 0.50, uv.y) * smoothstep(0.90, 0.62, uv.y);
        color = mix(color, mix(vec3(1.0, 0.55, 0.45), vec3(0.55, 0.22, 0.45), smoothstep(0.4, 0.75, uv.y)),
                smoothstep(0.50, 0.80, cloud) * band * 0.75);
    } else {
        color += vec3(0.9, 0.95, 1.0) * shootingStar(sky, time, aspect);
    }

    // Mountains from far to near, each drifting a little more with the mouse.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float x = uv.x * aspect + mouse.x * (0.008 + 0.012 * n);
        float base = 0.25 - 0.085 * n;
        float amp = 0.23 - 0.055 * n;
        float height = base + amp * ridge(x * (2.1 + 0.9 * n) + 11.0 * n) - mouse.y * 0.004 * (n + 1.0);
        if (i == 2) height += pines(x, 46.0, 0.070) + pines(x + 0.37, 71.0, 0.045);
        float cover = smoothstep(height + px, height - px, uv.y);
        vec3 far = sunset ? vec3(0.370, 0.120, 0.320) : vec3(0.085, 0.165, 0.305);
        vec3 near = sunset ? vec3(0.045, 0.020, 0.075) : vec3(0.008, 0.016, 0.038);
        vec3 land = mix(far, near, n / 2.0);
        // Mist gathering in the valleys.
        land = mix(land, low, clamp(1.0 - uv.y / max(height, 0.001), 0.0, 1.0) * (0.34 - 0.15 * n));
        // A faint lit edge along each ridge.
        land += (sunset ? vec3(1.0, 0.45, 0.35) : accent.rgb) * exp(-max(height - uv.y, 0.0) * 190.0) * (i == 2 ? 0.03 : 0.22);
        color = mix(color, land, cover);
    }

    if (uv.y < 0.45) {
        vec3 glowColour = sunset ? vec3(1.0, 0.75, 0.40) : mix(accent.rgb, vec3(0.75, 1.0, 0.55), 0.6);
        color += glowColour * motes(sky, time) * smoothstep(0.45, 0.20, uv.y) * 0.65;
    }

    // The logo: an enso, a circle painted in one brush stroke, left a little open.
    float radius = look.w;
    if (radius > 1.0) {
        vec2 offset = pixel - vec2(res.x * 0.5, look.z * res.y);
        float away = length(offset);
        float angle = atan(offset.y, offset.x);
        // 0 where the brush first touches, 1 where it lifts off.
        float sweep = fract((1.05 - angle) / 6.2831853);
        float pressure = smoothstep(0.0, 0.05, sweep) * (1.0 - 0.72 * smoothstep(0.45, 0.93, sweep));
        float thick = radius * 0.105 * pressure * (0.9 + 0.2 * noise(sweep * 19.0));
        float wobble = radius * 0.018 * (noise(sweep * 9.0) - 0.5);
        float line = abs(away - radius - wobble) - thick;
        float ink = smoothstep(0.9, -0.9, line) * step(sweep, 0.93) * step(0.001, thick);
        vec3 paint = mix(accent.rgb, deep.rgb, sweep);
        color = mix(color, mix(paint, vec3(1.0), 0.18), ink);
        color += paint * exp(-abs(away - radius) / (radius * 0.16)) * 0.16;
    }

    // Vignette, and a touch of grain to stop the gradients banding.
    vec2 centred = uv - 0.5;
    color *= 1.0 - 0.42 * dot(centred, centred);
    color += (hash2(pixel) - 0.5) / 255.0;
    fragColor = vec4(color, 1.0);
}
