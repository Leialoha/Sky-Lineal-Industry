#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec3 Normal;

layout(location = 0) out vec3 worldPos;
layout(location = 1) flat out vec3 fieldOrigin;
layout(location = 2) flat out float brightness;
layout(location = 3) flat out float storm;
layout(location = 4) flat out float motion;
layout(location = 5) flat out float formation;
layout(location = 6) flat out vec3 eye;

const float ORIGIN_SCALE = 16384.0;
const float ORIGIN_RANGE = 512.0;

void main() {
    worldPos = Position;
    vec3 bytes = floor(Color.rgb * 255.0 + 0.5);
    float packedY = bytes.r * 65536.0 + bytes.g * 256.0 + bytes.b;
    fieldOrigin = vec3(UV0.x, packedY / ORIGIN_SCALE - ORIGIN_RANGE, UV0.y);
    brightness = clamp(Normal.x, 0.0, 1.0);
    storm = clamp(Normal.y, 0.0, 1.0);
    motion = Color.a > 0.5 ? 1.0 : 0.0;
    formation = clamp(Normal.z, 0.0, 1.0);
    mat4 toClip = ProjMat * ModelViewMat;
    vec4 center = inverse(toClip) * vec4(0.0, 0.0, 1.0, 0.0);
    eye = abs(center.w) > 1.0e-6 ? center.xyz / center.w : vec3(0.0);
    gl_Position = toClip * vec4(Position, 1.0);
}
