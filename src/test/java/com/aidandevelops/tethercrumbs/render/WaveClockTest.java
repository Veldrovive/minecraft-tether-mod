package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

class WaveClockTest {
	private static final long FRAME = 10_000_000L;

	private final WaveClock clock = new WaveClock();
	private final TetherCrumbsConfig config = new TetherCrumbsConfig();

	@Test
	void eachAnimationKeepsItsOwnTempo() {
		config.waveSpeed = 3;
		config.waveSpacing = 10;
		clock.advance(1_000_000_000L, config);
		assertEquals(0.3, clock.dimmingPhase(), 1e-9);
		assertEquals(3 / 16.8, clock.wigglePhase(), 1e-9);
	}

	/** In frames, over changes of every setting that has to do with waves. */
	@Test
	void neitherJumpsWhenSettingsOrTheAnimationChange() {
		double wiggled = 0;
		double dimmed = 0;
		for (int frame = 0; frame < 4_000; frame++) {
			config.waveAnimation = WaveAnimation.values()[frame / 100 % WaveAnimation.values().length];
			config.style = TetherStyle.values()[frame / 70 % TetherStyle.values().length];
			config.waves = frame / 300 % 2 == 0;
			config.waveSpacing = frame < 1_500 ? 10 : 4;
			config.wiggleLength = frame < 2_000 ? 2 : 0.5F;
			config.waveSpeed = frame < 3_000 ? 3 : 8;
			clock.advance(FRAME, config);
			wiggled += 0.01 * config.waveSpeed / 16.8;
			dimmed += 0.01 * config.waveSpeed / config.waveSpacing;
			assertEquals(0, distance(wiggled, clock.wigglePhase()), 1e-9);
			assertEquals(0, distance(dimmed, clock.dimmingPhase()), 1e-9);
		}
	}

	/** Between two phases, the short way round. */
	private static double distance(double a, double b) {
		return Math.IEEEremainder(a - b, 1.0);
	}
}
