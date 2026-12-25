#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <tethercrumbs:texels.glsl>
#include <tethercrumbs:waves.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in float across;
layout(location = 3) in float pathDistance;
layout(location = 4) in vec4 lightColor;
layout(location = 5) in float along;

layout(location = 0) out vec4 fragColor;

const float TEXELS_ACROSS = 4.0;
// One strand and the groove beside it, along the rope.
const float STRAND_TEXELS = 5.0;
const vec3 GROOVE = vec3(0.43, 0.32, 0.20);
const vec3 HEMP = vec3(0.61, 0.49, 0.31);
const vec3 RIDGE = vec3(0.76, 0.64, 0.42);
// The outer texels are turned away from the viewer, which makes the flat strip look round.
const float EDGE_BRIGHTNESS = 0.72;
const vec3 AVERAGE = (GROOVE + 3.0 * HEMP + RIDGE) / STRAND_TEXELS * (1.0 + EDGE_BRIGHTNESS) / 2.0;

void main() {
    vec2 texels = line_texels(across, along, TEXELS_ACROSS);
    vec2 texel = floor(texels);

    // Each row across is one texel farther along, so the strands run diagonally around the rope.
    float strand = mod(texel.x + texel.y, STRAND_TEXELS);
    vec3 pattern = strand < 0.5 ? GROOVE : strand > 1.5 && strand < 2.5 ? RIDGE : HEMP;
    if (abs(across) > 1.0 - 2.0 / TEXELS_ACROSS) {
        pattern *= EDGE_BRIGHTNESS;
    }
    vec3 color = mix(AVERAGE, pattern, texel_detail(texels));

    vec4 lit = vec4(color * wave_brightness(pathDistance), 1.0) * lightColor;
    fragColor = apply_fog(lit, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
