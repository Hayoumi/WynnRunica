#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 vColor;
out vec2 vLocalPos;
flat out vec2 vHalfSize;
flat out vec2 vParams;
flat out vec3 vMode;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vColor = Color;
    vLocalPos = UV0;
    vHalfSize = vec2(UV1) * 0.0625;
    vParams = vec2(UV2) * 0.0625;
    vMode = Normal;
}
