package com.aidandevelops.tetherline.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.core.Placement;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;

class PolePickerTest {
	private static final double EYE = 1.62;

	private final TetherSet set = new TetherSet();

	private int place(int x, int z, boolean anchor) {
		return ((Placement.Placed) set.place(x, 0, z, anchor, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true)).id();
	}

	/** From an eye at the centre of block 0, 0 toward a point. */
	private int lookAt(double x, double y, double z, double reach) {
		double dx = x - 0.5;
		double dy = y - EYE;
		double dz = z - 0.5;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		return PolePicker.pick(set, 0.5, EYE, 0.5, dx / length, dy / length, dz / length, reach);
	}

	@Test
	void findsThePoleLookedAt() {
		int pole = place(4, 0, false);
		int beside = place(4, 2, false);
		assertEquals(pole, lookAt(4.5, 0.5, 0.5, 6));
		assertEquals(beside, lookAt(4.5, 0.9, 2.5, 6));
		assertEquals(TetherSet.NO_POLE, lookAt(4.5, 0.5, 1.5, 6));
		assertEquals(TetherSet.NO_POLE, lookAt(-3.5, 0.5, 0.5, 6));
	}

	@Test
	void theNearerOfTwoInLineWins() {
		place(5, 0, false);
		int nearer = place(3, 0, false);
		assertEquals(nearer, lookAt(5.5, 0.4, 0.5, 6));
	}

	@Test
	void reachIsMeasuredToThePole() {
		int pole = place(6, 0, false);
		// The near side of the pole is 5.7 blocks away.
		assertEquals(pole, PolePicker.pick(set, 0.5, 0.5, 0.5, 1, 0, 0, 5.71));
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, 0.5, 0.5, 0.5, 1, 0, 0, 5.69));
	}

	@Test
	void anAnchorCanBePickedByItsMast() {
		int pole = place(3, 0, false);
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, 0.5, 1.2, 0.5, 1, 0, 0, 6));
		set.setAnchor(pole, true);
		assertEquals(pole, PolePicker.pick(set, 0.5, 1.2, 0.5, 1, 0, 0, 6));
	}

	@Test
	void worksStraightDown() {
		int pole = place(0, 0, false);
		assertEquals(pole, PolePicker.pick(set, 0.5, EYE, 0.5, 0, -1, 0, 6));
	}

	@Test
	void aPoleAroundTheEyeIsNotInFrontOfIt() {
		place(0, 0, false);
		int beyond = place(3, 0, false);
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, 0.5, 0.5, 0.5, 0, 0, 1, 6));
		assertEquals(beyond, PolePicker.pick(set, 0.5, 0.5, 0.5, 1, 0, 0, 6));
	}
}
