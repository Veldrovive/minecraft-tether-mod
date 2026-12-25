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

const float TEXELS_ACROSS = 3.0;
// A link seen from its flat side, a ring, and then what shows between two of them of the link seen from its edge.
const float RING_TEXELS = 6.0;
const float PERIOD_TEXELS = 8.0;
const vec3 DARK_IRON = vec3(0.23, 0.26, 0.32);
const vec3 IRON = vec3(0.42, 0.45, 0.51);
const vec3 LIGHT_IRON = vec3(0.62, 0.65, 0.71);
// Of the 18 texels in a period that are not holes.
const vec3 AVERAGE = (4.0 * DARK_IRON + 8.0 * IRON + 6.0 * LIGHT_IRON) / 18.0;

void main() {
    vec2 texels = line_texels(across, along, TEXELS_ACROSS);
    float detail = texel_detail(texels);
    float place = mod(floor(texels.y), PERIOD_TEXELS);
    // Counted from the nearer end of the ring: 0 at the end, 2 in the middle. Negative between rings.
    float inRing = min(place, RING_TEXELS - 1.0 - place);
    bool inCentre = abs(across) < 1.0 / TEXELS_ACROSS;

    bool isHole = inCentre ? inRing > 1.5 : inRing < 0.0;
    if (isHole && detail > 0.5) {
        discard;
    }
    vec3 pattern;
    if (inCentre) {
        // The end of the ring, and the link that passes through it.
        pattern = inRing > -0.5 && inRing < 0.5 ? LIGHT_IRON : DARK_IRON;
    } else {
        pattern = inRing > 1.5 ? LIGHT_IRON : IRON;
    }
    vec3 color = mix(AVERAGE, pattern, detail);

    vec4 lit = vec4(color * wave_brightness(pathDistance), 1.0) * lightColor;
    fragColor = apply_fog(lit, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
