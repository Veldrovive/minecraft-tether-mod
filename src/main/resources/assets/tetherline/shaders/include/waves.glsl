#ifndef TETHERLINE_WAVES_GLSL
#define TETHERLINE_WAVES_GLSL

#include <tetherline:frame.glsl>

// Fractions of the wave spacing. The rise is a tenth of the band: a soft edge that is still much steeper than the
// tail, which is what shows the direction.
const float WAVE_LENGTH = 0.8;
const float WAVE_RISE = 0.08;

// Zero is the band's leading edge, on the anchor side; the tail is at larger path distances.
float wave_pulse(float cycle) {
    float tail = 1.0 - smoothstep(WAVE_RISE, WAVE_LENGTH, cycle);
    return smoothstep(0.0, WAVE_RISE, cycle) * tail;
}

// What the bands of dimming that run toward the nearest anchor leave of the brightness of a line.
float wave_brightness(float pathDistance) {
    // Negative where no anchor can be reached: a steady line.
    float dimming = pathDistance < 0.0 ? 0.0 : wave_pulse(fract(pathDistance / WaveSpacing + WavePhase));
    return 1.0 - WaveDepth * dimming;
}

#endif
