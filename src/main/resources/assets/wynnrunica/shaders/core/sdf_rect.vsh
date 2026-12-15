#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec4 vColor;
layout(location = 1) out vec2 vLocalPos;
layout(location = 2) flat out vec2 vHalfSize;
layout(location = 3) flat out vec2 vParams;
layout(location = 4) flat out vec3 vMode;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vLocalPos = UV0;
    vHalfSize = vec2(UV1) * 0.0625;
    vParams = vec2(UV2) * 0.0625;
    vMode = Normal;
}
