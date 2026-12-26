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
		assertEquals(PolePosition.onFloor(12, 64, 7), PoleFloor.under(12.9, 64, 7.1, floorAt(64)));
		assertEquals(PolePosition.onFloor(-1, 64, -8), PoleFloor.under(-0.1, 64, -7.5, floorAt(64)));
	}

	@Test
	void takesTheCellWhoseBottomIsNearestToTheFloor() {
		double[][] floorsAndCells = {{64, 64}, {64.5, 64}, {64.51, 65}, {64.9375, 65}, {64.0625, 64}, {63.5, 63}, {63.51, 64},
				{-59.0625, -59}, {-59.5, -60}, {-59.49, -59}, {0.5, 0}, {-0.5, -1}, {-0.49, 0},
				// A raycast ends a hair inside the floor.
				{63.996, 64}, {64.4999, 64}};
		for (double[] at : floorsAndCells) {
			assertEquals(PolePosition.onFloor(0, (int) at[1], 0), PoleFloor.under(0, at[0], 0, floorAt(at[0])),
					"a floor at " + at[0]);
		}
	}

	@Test
	void withoutAFloorTheFeetCount() {
		assertEquals(PolePosition.onFloor(0, 70, 0), PoleFloor.under(0, 70.5, 0, floorAt(0)));
		assertEquals(PolePosition.onFloor(0, 71, 0), PoleFloor.under(0, 70.6, 0, floorAt(0)));
	}

	@Test
	void dropsToAFloorWithinReachOnly() {
		assertEquals(64, PoleFloor.under(0, 65.2, 0, floorAt(64)).cellY());
		assertEquals(64, PoleFloor.under(0, 68, 0, floorAt(64)).cellY());
		assertEquals(69, PoleFloor.under(0, 69, 0, floorAt(64)).cellY());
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
