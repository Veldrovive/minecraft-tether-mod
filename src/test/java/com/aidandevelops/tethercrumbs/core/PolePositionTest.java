package com.aidandevelops.tethercrumbs.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class PolePositionTest {
	private static final int Y = 64 * 16 + 4;

	private static void assertStands(double[] base, double[] head, PolePosition pole) {
		assertArrayEquals(base, new double[] {pole.baseX(), pole.baseY(), pole.baseZ()}, pole.toString());
		assertArrayEquals(head, new double[] {pole.headX(), pole.headY(), pole.headZ()}, 1e-9, pole.toString());
	}

	@Test
	void theHeadIsStraightOutFromTheBase() {
		assertStands(new double[] {3.5, 64.25, -6.5}, new double[] {3.5, 65.11, -6.5},
				new PolePosition(3, Y, -7, Mount.FLOOR, 0));
		assertStands(new double[] {3.5, 64.25, -6.5}, new double[] {3.5, 63.39, -6.5},
				new PolePosition(3, Y, -7, Mount.CEILING, 0));
		assertStands(new double[] {3.5, 64.25, -7}, new double[] {3.5, 64.25, -7.86},
				new PolePosition(3, Y, -7, Mount.NORTH, 0));
		assertStands(new double[] {3.5, 64.25, -6}, new double[] {3.5, 64.25, -5.14},
				new PolePosition(3, Y, -7, Mount.SOUTH, 0));
		assertStands(new double[] {3, 64.25, -6.5}, new double[] {2.14, 64.25, -6.5},
				new PolePosition(3, Y, -7, Mount.WEST, 0));
		assertStands(new double[] {4, 64.25, -6.5}, new double[] {4.86, 64.25, -6.5},
				new PolePosition(3, Y, -7, Mount.EAST, 0));
	}

	@Test
	void theInsetGoesIntoTheBlock() {
		assertStands(new double[] {3.5, 64.25, -7 + 7 / 16.0}, new double[] {3.5, 64.25, -7.86 + 7 / 16.0},
				new PolePosition(3, Y, -7, Mount.NORTH, 7));
		assertStands(new double[] {3.5, 64.25, -6 - 15 / 16.0}, new double[] {3.5, 64.25, -5.14 - 15 / 16.0},
				new PolePosition(3, Y, -7, Mount.SOUTH, 15));
		assertStands(new double[] {3 + 15 / 16.0, 64.25, -6.5}, new double[] {2.14 + 15 / 16.0, 64.25, -6.5},
				new PolePosition(3, Y, -7, Mount.WEST, 15));
		assertStands(new double[] {4 - 1 / 16.0, 64.25, -6.5}, new double[] {4.86 - 1 / 16.0, 64.25, -6.5},
				new PolePosition(3, Y, -7, Mount.EAST, 1));
	}

	/** Every byte is either one mount with one inset, the same one both ways, or refused. */
	@Test
	void mountAndInsetFitInOneByte() {
		assertEquals(0, PolePosition.onFloor(1, 2, 3).packedMount());
		Set<PolePosition> seen = new HashSet<>();
		for (int value = Byte.MIN_VALUE; value <= Byte.MAX_VALUE; value++) {
			byte packed = (byte) value;
			if (PolePosition.isPackedMount(packed)) {
				PolePosition pole = PolePosition.of(1, 2, 3, packed);
				assertEquals(packed, pole.packedMount());
				seen.add(pole);
			} else {
				assertThrows(IllegalArgumentException.class, () -> PolePosition.of(1, 2, 3, packed));
			}
		}
		assertEquals(2 + 4 * 16, seen.size());
	}

	@Test
	void onlyAWallHasAnInset() {
		assertThrows(IllegalArgumentException.class, () -> new PolePosition(0, 0, 0, Mount.FLOOR, 1));
		assertThrows(IllegalArgumentException.class, () -> new PolePosition(0, 0, 0, Mount.CEILING, 1));
		assertThrows(IllegalArgumentException.class, () -> new PolePosition(0, 0, 0, Mount.EAST, 16));
		assertThrows(IllegalArgumentException.class, () -> new PolePosition(0, 0, 0, Mount.EAST, -1));
	}
}
