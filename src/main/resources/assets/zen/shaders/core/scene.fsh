#version 330

// Zen's scenery background: a picture fitted to the screen, drifting slowly and fading into the next.
uniform sampler2D SceneA;
uniform sampler2D SceneB;

layout(std140) uniform ZenScene {
    vec4 screen; // width, height, fade from A to B
    vec4 view;   // mouse x, mouse y (-1..1), zoom of A, zoom of B
    vec4 shape;  // width over height of A and of B
};

in vec2 uv;

out vec4 fragColor;

vec3 pick(sampler2D picture, float aspect, float zoom) {
    float own = screen.x / screen.y;
    // Fill the whole screen and cut off what does not fit.
    vec2 cover = own > aspect ? vec2(1.0, aspect / own) : vec2(own / aspect, 1.0);
    vec2 p = (uv - 0.5) * cover / zoom + 0.5 + view.xy * 0.006;
    return texture(picture, vec2(p.x, 1.0 - p.y)).rgb;
}

void main() {
    vec3 color = pick(SceneA, shape.x, view.z);
    if (screen.z > 0.0) color = mix(color, pick(SceneB, shape.y, view.w), screen.z);
    // Slightly darker at the edges, so the menu stands out.
    vec2 d = uv - 0.5;
    color *= 1.0 - 0.28 * dot(d, d);
    fragColor = vec4(color, 1.0);
}
