package com.aidandevelops.tethercrumbs.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class PolePositionTest {
	private static void assertStands(double[] base, double[] head, PolePosition pole) {
		assertArrayEquals(base, new double[] {pole.baseX(), pole.baseY(), pole.baseZ()}, pole.toString());
		assertArrayEquals(head, new double[] {pole.headX(), pole.headY(), pole.headZ()}, 1e-9, pole.toString());
	}

	@Test
	void aPoleStandsInTheMiddleOfTheSideItIsFixedTo() {
		assertStands(new double[] {3.5, 64, -6.5}, new double[] {3.5, 64.735, -6.5}, PolePosition.onFloor(3, 64, -7));
		assertStands(new double[] {3.5, 65, -6.5}, new double[] {3.5, 64.265, -6.5}, new PolePosition(3, 64, -7, Mount.CEILING));
		// The wall is on the other side of where the pole points.
		assertStands(new double[] {3.5, 64.5, -6}, new double[] {3.5, 64.5, -6.735}, new PolePosition(3, 64, -7, Mount.NORTH));
		assertStands(new double[] {3.5, 64.5, -7}, new double[] {3.5, 64.5, -6.265}, new PolePosition(3, 64, -7, Mount.SOUTH));
		assertStands(new double[] {4, 64.5, -6.5}, new double[] {3.265, 64.5, -6.5}, new PolePosition(3, 64, -7, Mount.WEST));
		assertStands(new double[] {3, 64.5, -6.5}, new double[] {3.735, 64.5, -6.5}, new PolePosition(3, 64, -7, Mount.EAST));
	}
}
