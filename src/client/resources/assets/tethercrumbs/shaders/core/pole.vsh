#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <tethercrumbs:frame.glsl>
#ifdef LIT
#include <minecraft:sample_lightmap.glsl>
#endif

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in ivec3 CellOrigin;
layout(location = 3) in vec2 TexturePlace;
#ifdef LIT
layout(location = 4) in ivec2 Light;

uniform sampler2D Sampler2;
#endif

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texturePlace;

void main() {
    vec3 pos = Position + vec3(CellOrigin - CameraBlockPos) + CameraOffset;
    gl_Position = ProjMat * ViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = Color;
    texturePlace = TexturePlace;
#ifdef LIT
    vertexColor *= sample_lightmap(Sampler2, Light);
#endif
}
