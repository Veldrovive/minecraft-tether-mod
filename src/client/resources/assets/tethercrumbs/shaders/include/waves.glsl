#ifndef TETHERCRUMBS_WAVES_GLSL
#define TETHERCRUMBS_WAVES_GLSL

#include <tethercrumbs:frame.glsl>

// How far a point of a line is behind the front of the wave that is passing it, as a fraction of the wave spacing. Zero
// is the front, on the anchor side; what follows it is at larger path distances.
float wave_cycle(float pathDistance) {
    return fract(pathDistance / WaveSpacing + WavePhase);
}

// Fractions of the wave spacing. The rise is a tenth of the band: a soft edge that is still much steeper than the
// tail, which is what shows the direction.
const float WAVE_LENGTH = 0.8;
const float WAVE_RISE = 0.08;

float wave_pulse(float cycle) {
    float tail = 1.0 - smoothstep(WAVE_RISE, WAVE_LENGTH, cycle);
    return smoothstep(0.0, WAVE_RISE, cycle) * tail;
}

// What the bands of dimming that run toward the nearest anchor leave of the brightness of a line.
float wave_brightness(float pathDistance) {
    // Negative where no anchor can be reached: a steady line.
    float dimming = pathDistance < 0.0 ? 0.0 : wave_pulse(wave_cycle(pathDistance));
    return 1.0 - WaveDepth * dimming;
}

#endif
