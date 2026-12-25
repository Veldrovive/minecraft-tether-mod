#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <tethercrumbs:frame.glsl>
#include <tethercrumbs:waves.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in float across;
layout(location = 3) in float pathDistance;

layout(location = 0) out vec4 fragColor;

const float CORE_WHITENESS = 0.75;
const float CORE_RADIUS = 0.6;
const float EDGE_START = 0.7;
// The ribbon writes depth, so its faintest fringe must not hide what is drawn after it.
const float MIN_ALPHA = 0.1;

void main() {
    float fromCentre = abs(across);
    float alpha = 1.0 - smoothstep(EDGE_START, 1.0, fromCentre);
    if (alpha < MIN_ALPHA) {
        discard;
    }

    float brightness = wave_brightness(pathDistance);
    // The white core goes out faster than the colour: a dimmed white would turn grey instead of deep blue.
    float core = (1.0 - smoothstep(0.0, CORE_RADIUS, fromCentre)) * brightness * brightness;
    vec3 glow = mix(RibbonColor, vec3(1.0), core * CORE_WHITENESS);

    fragColor = apply_fog(vec4(glow * brightness, alpha), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
