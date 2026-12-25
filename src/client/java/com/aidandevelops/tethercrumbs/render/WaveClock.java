package com.aidandevelops.tethercrumbs.render;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

/**
 * How far the waves have come: the bands of dimming and the wiggle each have a phase of their own, and both always move on,
 * so that neither jumps when a setting changes or when the animation is switched.
 */
final class WaveClock {
	private double dimmingPhase;
	private double wigglePhase;

	/** @param nanos the time since the last call */
	void advance(long nanos, TetherCrumbsConfig config) {
		dimmingPhase = RibbonWaves.advance(dimmingPhase, nanos, config.waveSpeed, config.waveSpacing);
		wigglePhase = RibbonWaves.advance(wigglePhase, nanos, config.waveSpeed, TetherLook.WIGGLE_ROUND);
	}

	/** As a fraction of the wave spacing. */
	double dimmingPhase() {
		return dimmingPhase;
	}

	/** As a fraction of a wave. */
	double wigglePhase() {
		return wigglePhase;
	}
}
