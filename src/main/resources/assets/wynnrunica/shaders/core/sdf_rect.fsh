#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 vColor;
layout(location = 1) in vec2 vLocalPos;
layout(location = 2) flat in vec2 vHalfSize;
layout(location = 3) flat in vec2 vParams;
layout(location = 4) flat in vec3 vMode;

layout(location = 0) out vec4 fragColor;

float roundedBox(vec2 p, vec2 halfSize, float r) {
    vec2 q = abs(p) - halfSize + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float coverage(float d) {
    return clamp(0.5 - d / max(fwidth(d), 0.001), 0.0, 1.0);
}

void main() {
    int mode = int(vMode.x * 8.0 + 0.5);
    float d = roundedBox(vLocalPos, vHalfSize, vParams.x);
    float alpha;
    if (mode == 4) {
        float spread = max(vParams.y, 1.0);
        float t = max(d / spread, 0.0);
        alpha = exp(-4.5 * t * t) * (1.0 - smoothstep(0.85, 1.0, t));
    } else if (mode == 6) {
        vec2 center = vMode.yz * vHalfSize;
        vec2 offset = (vLocalPos - center) * vec2(1.0, 2.0);
        float t = length(offset) / max(vParams.y, 1.0);
        float fall = t < 0.55 ? mix(1.0, 0.25, t / 0.55) : mix(0.25, 0.0, clamp((t - 0.55) / 0.25, 0.0, 1.0));
        alpha = coverage(d) * fall;
    } else if (mode == 2) {
        alpha = coverage(d) - coverage(d + vParams.y);
    } else {
        alpha = coverage(d);
    }
    float grain = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    fragColor = vec4(vColor.rgb + grain / 255.0, vColor.a * alpha) * ColorModulator;
    if (fragColor.a < 0.002) discard;
}
