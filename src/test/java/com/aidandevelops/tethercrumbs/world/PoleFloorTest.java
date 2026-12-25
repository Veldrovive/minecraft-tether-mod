package com.aidandevelops.tethercrumbs.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.PolePosition;

class PoleFloorTest {
	/** A floor at one height everywhere, found only from above and within reach. */
	private static PoleFloor.FloorFinder floorAt(double height) {
		return (x, y, z, maxDrop) -> y >= height && y - height <= maxDrop ? height : Double.NaN;
	}

	@Test
	void standsInTheColumnAtTheFeet() {
		assertEquals(PolePosition.onFloor(12, 64 * 16, 7), PoleFloor.under(12.9, 64, 7.1, floorAt(64)));
		assertEquals(PolePosition.onFloor(-1, 64 * 16, -8), PoleFloor.under(-0.1, 64, -7.5, floorAt(64)));
	}

	@Test
	void keepsHeightsOfPartialBlocks() {
		assertEquals(64 * 16 + 8, PoleFloor.under(0, 64.5, 0, floorAt(64.5)).ySixteenths());
		assertEquals(-60 * 16 + 15, PoleFloor.under(0, -59.0625, 0, floorAt(-59.0625)).ySixteenths());
		// A raycast ends a hair inside the floor.
		assertEquals(64 * 16, PoleFloor.under(0, 64, 0, floorAt(63.996)).ySixteenths());
	}

	@Test
	void dropsToAFloorWithinReachOnly() {
		assertEquals(64 * 16, PoleFloor.under(0, 65.2, 0, floorAt(64)).ySixteenths());
		assertEquals(64 * 16, PoleFloor.under(0, 68, 0, floorAt(64)).ySixteenths());
		assertEquals(69 * 16, PoleFloor.under(0, 69, 0, floorAt(64)).ySixteenths());
	}

	@Test
	void looksForTheFloorInTheMiddleOfTheColumn() {
		PoleFloor.under(3.1, 64, -2.9, (x, y, z, maxDrop) -> {
			assertEquals(3.5, x);
			assertEquals(64, y);
			assertEquals(-2.5, z);
			assertEquals(PoleFloor.MAX_DROP, maxDrop);
			return y;
		});
	}
}
