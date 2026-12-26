package com.aidandevelops.tethercrumbs.render;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

/**
 * How far the waves have come: the bands of dimming and the wiggle each have a phase of their own, and both always move on,
 * so that neither jumps when a setting changes or when the animation is switched.
 */
final class WaveClock {
	private double dimmingPhase;
	private double wigglePhase;

	/** @param seconds the time since the last call */
	void advance(double seconds, TetherCrumbsConfig config) {
		dimmingPhase = RibbonWaves.advance(dimmingPhase, seconds, config.waveSpeed, config.waveSpacing);
		wigglePhase = RibbonWaves.advance(wigglePhase, seconds, config.waveSpeed, TetherLook.WIGGLE_ROUND);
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
