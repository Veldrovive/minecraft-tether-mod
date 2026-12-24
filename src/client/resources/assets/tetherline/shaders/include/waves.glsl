#ifndef TETHERLINE_WAVES_GLSL
#define TETHERLINE_WAVES_GLSL

#include <tetherline:frame.glsl>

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

const float TAU = 6.2831853;
// In blocks. Behind it the line is at rest until the next bump, unless the waves are closer together than this.
const float BUMP_LENGTH = 6.0;
// Makes the top of the bump 1.
const float BUMP_SCALE = 7.0;

// How far the bumps that run toward the nearest anchor lift a line, in blocks: up at the front, then not quite half as
// far down, and smoothly out of and back to rest.
float wave_lift(float pathDistance) {
    if (pathDistance < 0.0) {
        return 0.0;
    }
    float place = min(wave_cycle(pathDistance) * WaveSpacing / min(BUMP_LENGTH, WaveSpacing), 1.0);
    float rest = 1.0 - place;
    return WiggleHeight * BUMP_SCALE * sin(TAU * place) * place * rest * rest;
}

#endif
