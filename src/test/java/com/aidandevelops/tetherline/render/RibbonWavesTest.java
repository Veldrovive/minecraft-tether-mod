package com.aidandevelops.tetherline.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.core.TetherSet;

class RibbonWavesTest {
	private static final double UNREACHABLE = TetherSet.UNREACHABLE;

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
	void phaseIsAFractionThatMovesAtTheGivenSpeed() {
		assertEquals(0.0F, RibbonWaves.phase(0, 3, 10));
		assertEquals(0.3F, RibbonWaves.phase(1_000_000_000L, 3, 10), 1e-6F);
		assertEquals(0.2F, RibbonWaves.phase(4_000_000_000L, 3, 10), 1e-6F);
	}

	@Test
	void phaseStaysSmoothAfterMonths() {
		long months = 10_000_000L * 1_000_000_000L;
		float before = RibbonWaves.phase(months, 3, 10);
		float after = RibbonWaves.phase(months + 16_000_000L, 3, 10);
		assertTrue(before >= 0 && before < 1);
		assertEquals(0.0048, (after - before + 1) % 1, 1e-5);
		// The nanosecond clock may be negative.
		float negative = RibbonWaves.phase(-1_000_000_000L, 3, 10);
		assertEquals(0.7F, negative, 1e-6F);
	}
}
