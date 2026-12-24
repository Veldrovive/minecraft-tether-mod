package com.aidandevelops.tetherline.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.core.TetherSet;

class RibbonWavesTest {
	private static final double UNREACHABLE = TetherSet.UNREACHABLE;
	private static final long SECOND = 1_000_000_000L;
	private static final long FRAME = 16_000_000L;

	@Test
	void distanceRunsFromEndToEndOnAShortestPath() {
		for (double along = 0; along <= 12; along += 1.5) {
			assertEquals(20 + along, RibbonWaves.pathDistance(20, 32, 12, along));
			assertEquals(32 - along, RibbonWaves.pathDistance(32, 20, 12, along));
		}
	}

	@Test
	void distancePeaksWhereTheTwoWaysAreEquallyLong() {
		// From the first end 10 blocks to an anchor, from the second 14, over a link of 12: equal 8 blocks along.
		assertEquals(10, RibbonWaves.pathDistance(10, 14, 12, 0));
		assertEquals(17, RibbonWaves.pathDistance(10, 14, 12, 7));
		assertEquals(18, RibbonWaves.pathDistance(10, 14, 12, 8));
		assertEquals(17, RibbonWaves.pathDistance(10, 14, 12, 9));
		assertEquals(14, RibbonWaves.pathDistance(10, 14, 12, 12));
		// Between two anchors the bands part in the middle.
		assertEquals(6, RibbonWaves.pathDistance(0, 0, 12, 6));
	}

	@Test
	void oneReachableEndIsEnough() {
		assertEquals(9, RibbonWaves.pathDistance(5, UNREACHABLE, 12, 4));
		assertEquals(13, RibbonWaves.pathDistance(UNREACHABLE, 5, 12, 4));
	}

	@Test
	void noAnchorMeansSteadyAndNeverInfinite() {
		assertEquals(RibbonWaves.STEADY, RibbonWaves.pathDistance(UNREACHABLE, UNREACHABLE, 12, 4));
		assertTrue(RibbonWaves.STEADY < 0);
	}

	@Test
	void theDirectionTurnsWhereTheDistancePeaks() {
		assertEquals(1, RibbonWaves.pathDirection(10, 14, 12, 7));
		assertEquals(0, RibbonWaves.pathDirection(10, 14, 12, 8));
		assertEquals(-1, RibbonWaves.pathDirection(10, 14, 12, 9));
		assertEquals(1, RibbonWaves.pathDirection(5, UNREACHABLE, 12, 4));
		assertEquals(-1, RibbonWaves.pathDirection(UNREACHABLE, 5, 12, 4));
		assertEquals(0, RibbonWaves.pathDirection(UNREACHABLE, UNREACHABLE, 12, 4));
	}

	@Test
	void theLineIsHeldAtBothPolesAndFreeBetweenThem() {
		for (double length : new double[] {1, 3, 8, 16, 48}) {
			assertEquals(0, RibbonWaves.freedom(length, 0));
			assertEquals(1, RibbonWaves.freedom(length, length / 2), 1e-9);
			assertEquals(0, RibbonWaves.freedom(length, length));
		}
		assertEquals(1, RibbonWaves.freedom(16, TetherLook.WIGGLE_FADE), 1e-9);
	}

	@Test
	void slopeIsTheDerivativeOfTheFreedom() {
		double step = 1e-6;
		for (double length : new double[] {1, 3, 8, 16}) {
			for (double t = 0.05; t < 1; t += 0.1) {
				double along = length * t;
				double measured = (RibbonWaves.freedom(length, along + step) - RibbonWaves.freedom(length, along - step))
						/ (2 * step);
				assertEquals(measured, RibbonWaves.freedomSlope(length, along), 1e-4);
			}
		}
	}

	@Test
	void phaseIsAFractionThatMovesAtTheGivenSpeed() {
		assertEquals(0.3, RibbonWaves.advance(0, SECOND, 3, 10), 1e-9);
		assertEquals(0.2, RibbonWaves.advance(0, 4 * SECOND, 3, 10), 1e-9);
		assertEquals(0.1, RibbonWaves.advance(0.8, SECOND, 3, 10), 1e-9);
	}

	@Test
	void changingSpeedOrSpacingDoesNotMakeThePatternJump() {
		double phase = 0;
		double moved = 0;
		for (int frame = 0; frame < 3_000; frame++) {
			double speed = frame < 1_000 ? 3 : 16;
			double spacing = frame < 2_000 ? 10 : 4;
			double next = RibbonWaves.advance(phase, FRAME, speed, spacing);
			double step = (next - phase + 1) % 1;
			assertEquals(FRAME / 1.0e9 * speed / spacing, step, 1e-9);
			moved += step;
			phase = next;
		}
		assertEquals(16 * (0.3 + 1.6 + 4), moved, 1e-6);
	}

	@Test
	void phaseStaysSmoothForDays() {
		double phase = 0;
		int frames = 20_000_100;
		for (int frame = 0; frame < frames; frame++) {
			phase = RibbonWaves.advance(phase, FRAME, 3, 10);
		}
		assertTrue(phase >= 0 && phase < 1);
		assertEquals(frames * 0.0048 % 1, phase, 1e-6);
	}
}
