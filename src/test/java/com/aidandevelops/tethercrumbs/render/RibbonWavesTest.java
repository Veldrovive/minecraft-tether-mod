package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.TetherSet;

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
	void theFoldIsWhereTheDistancePeaks() {
		assertEquals(1, RibbonWaves.fold(20, 32, 12));
		assertEquals(0, RibbonWaves.fold(32, 20, 12));
		assertEquals(8 / 12.0, RibbonWaves.fold(10, 14, 12), 1e-9);
		assertEquals(0.5, RibbonWaves.fold(0, 0, 12));
	}

	@Test
	void oneReachableEndMeansNoFold() {
		assertEquals(1, RibbonWaves.fold(5, UNREACHABLE, 12));
		assertEquals(0, RibbonWaves.fold(UNREACHABLE, 5, 12));
		assertEquals(0, RibbonWaves.fold(UNREACHABLE, UNREACHABLE, 12));
	}

	@Test
	void hopsCountEveryLinkForOneWhateverItsLength() {
		for (double place = 0; place <= 1; place += 0.125) {
			assertEquals(3 + place, RibbonWaves.hopDistance(3, 4, RibbonWaves.fold(20, 32, 12), place));
			assertEquals(4 - place, RibbonWaves.hopDistance(4, 3, RibbonWaves.fold(32, 20, 12), place));
		}
		assertEquals(1, RibbonWaves.hopDirection(1, 0.5));
		assertEquals(-1, RibbonWaves.hopDirection(0, 0.5));
	}

	@Test
	void hopsGoOnFromTheEndThatReachesAnAnchor() {
		assertEquals(5.25, RibbonWaves.hopDistance(5, 0, RibbonWaves.fold(40, UNREACHABLE, 12), 0.25));
		assertEquals(5.75, RibbonWaves.hopDistance(0, 5, RibbonWaves.fold(UNREACHABLE, 40, 12), 0.25));
	}

	@Test
	void hopsPeakWhereThePathDistanceDoesAndFallToBothEnds() {
		// Between two anchors.
		assertEquals(0, RibbonWaves.hopDistance(0, 0, 0.5, 0));
		assertEquals(0.2, RibbonWaves.hopDistance(0, 0, 0.5, 0.2), 1e-9);
		assertEquals(0.5 - 0.125, RibbonWaves.hopDistance(0, 0, 0.5, 0.5), 1e-9);
		assertEquals(0.2, RibbonWaves.hopDistance(0, 0, 0.5, 0.8), 1e-9);
		assertEquals(0, RibbonWaves.hopDistance(0, 0, 0.5, 1));
		// The end with more links behind it sets the peak: 5 + 1/4.
		assertEquals(5, RibbonWaves.hopDistance(2, 5, 0.75, 1), 1e-9);
		assertEquals(4.5, RibbonWaves.hopDistance(2, 5, 0.75, 0), 1e-9);
	}

	@Test
	void theHopDirectionIsTheDerivativeOfTheHopDistance() {
		double step = 1e-6;
		for (double fold : new double[] {0, 0.02, 0.1, 0.5, 0.8, 1}) {
			double previous = 1;
			for (double place = 0.005; place < 1; place += 0.01) {
				double measured = (RibbonWaves.hopDistance(2, 5, fold, place + step)
						- RibbonWaves.hopDistance(2, 5, fold, place - step)) / (2 * step);
				double direction = RibbonWaves.hopDirection(fold, place);
				assertEquals(measured, direction, 1e-3);
				assertTrue(fold == 0 || direction <= previous);
				previous = direction;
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
