#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 tint;
out vec2 local;
flat out vec2 halfSize;
flat out float radius;
flat out float opacity;
flat out float margin;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    tint = Color;
    local = UV0;
    halfSize = vec2(UV1);
    radius = float(UV2.x);
    margin = float(UV2.y);
    opacity = Normal.x;
}
