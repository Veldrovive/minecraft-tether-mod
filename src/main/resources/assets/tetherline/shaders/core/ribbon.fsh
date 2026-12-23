#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <tetherline:frame.glsl>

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
// Fractions of the wave spacing. The rise is a tenth of the band: a soft edge that is still much steeper than the
// tail, which is what shows the direction.
const float WAVE_LENGTH = 0.8;
const float WAVE_RISE = 0.08;

// Zero is the band's leading edge, on the anchor side; the tail is at larger path distances.
float wave_pulse(float cycle) {
    float tail = 1.0 - smoothstep(WAVE_RISE, WAVE_LENGTH, cycle);
    return smoothstep(0.0, WAVE_RISE, cycle) * tail;
}

void main() {
    float fromCentre = abs(across);
    float alpha = 1.0 - smoothstep(EDGE_START, 1.0, fromCentre);
    if (alpha < MIN_ALPHA) {
        discard;
    }

    // Negative where no anchor can be reached: a steady ribbon.
    float dimming = pathDistance < 0.0 ? 0.0 : wave_pulse(fract(pathDistance / WaveSpacing + WavePhase));
    float brightness = 1.0 - WaveDepth * dimming;
    // The white core goes out faster than the colour: a dimmed white would turn grey instead of deep blue.
    float core = (1.0 - smoothstep(0.0, CORE_RADIUS, fromCentre)) * brightness * brightness;
    vec3 glow = mix(RibbonColor, vec3(1.0), core * CORE_WHITENESS);

    fragColor = apply_fog(vec4(glow * brightness, alpha), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
