package com.aidandevelops.tethercrumbs.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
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

	private static void assertInCell(int x, int y, int z, PolePosition pole) {
		assertEquals(List.of(x, y, z), List.of(pole.cellX(), pole.cellY(), pole.cellZ()), pole.toString());
		assertTrue(pole.isInCell(x, y, z));
	}

	@Test
	void aPoleInACellStandsInTheMiddleOfItsSide() {
		assertEquals(PolePosition.onFloor(3, 64 * 16, -7), PolePosition.inCell(3, 64, -7, Mount.FLOOR));
		assertStands(new double[] {3.5, 65, -6.5}, new double[] {3.5, 64.14, -6.5}, PolePosition.inCell(3, 64, -7, Mount.CEILING));
		// The wall is on the other side of where the pole points.
		assertStands(new double[] {3.5, 64.5, -6}, new double[] {3.5, 64.5, -6.86}, PolePosition.inCell(3, 64, -7, Mount.NORTH));
		assertStands(new double[] {3.5, 64.5, -7}, new double[] {3.5, 64.5, -6.14}, PolePosition.inCell(3, 64, -7, Mount.SOUTH));
		assertStands(new double[] {4, 64.5, -6.5}, new double[] {3.14, 64.5, -6.5}, PolePosition.inCell(3, 64, -7, Mount.WEST));
		assertStands(new double[] {3, 64.5, -6.5}, new double[] {3.86, 64.5, -6.5}, PolePosition.inCell(3, 64, -7, Mount.EAST));
		assertEquals(4, PolePosition.inCell(3, 64, -7, Mount.WEST).blockX());
	}

	@Test
	void theCellOfAPoleOnTheGridIsTheOneItWasMadeFor() {
		for (Mount mount : Mount.values()) {
			for (int at : new int[] {-30_000_000, -64, -1, 0, 1, 319}) {
				PolePosition pole = PolePosition.inCell(at, at, -at, mount);
				assertInCell(at, at, -at, pole);
				assertTrue(pole.isOnGrid());
			}
		}
	}

	/** Worked out from the drawn base, for every mount, inset and height. */
	@Test
	void everyPoleIsInTheCellJustBeforeItsBase() {
		for (int value = 0; value <= Byte.MAX_VALUE; value++) {
			if (!PolePosition.isPackedMount((byte) value)) {
				continue;
			}
			for (int y = -17; y <= 17; y++) {
				PolePosition pole = PolePosition.of(-3, y, 5, (byte) value);
				Mount mount = pole.mount();
				assertInCell((int) Math.floor(pole.baseX() + mount.x / 32.0), (int) Math.floor(pole.baseY() + mount.y / 32.0),
						(int) Math.floor(pole.baseZ() + mount.z / 32.0), pole);
			}
		}
	}

	@Test
	void polesFromBeforeCanBeOffTheGrid() {
		assertTrue(PolePosition.onFloor(0, 32, 0).isOnGrid());
		assertFalse(PolePosition.onFloor(0, 40, 0).isOnGrid());
		assertFalse(new PolePosition(0, 33, 0, Mount.CEILING, 0).isOnGrid());
		assertTrue(new PolePosition(0, 40, 0, Mount.EAST, 0).isOnGrid());
		assertFalse(new PolePosition(0, 41, 0, Mount.EAST, 0).isOnGrid());
		assertFalse(new PolePosition(0, 40, 0, Mount.EAST, 7).isOnGrid());
	}
}
