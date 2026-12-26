package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class PolePickerTest {
	private static final double EYE = 1.62;

	private final TetherSet set = new TetherSet();

	private int place(int x, int z, boolean anchor) {
		int pole = place(PolePosition.onFloor(x, 0, z));
		set.setAnchor(pole, anchor);
		return pole;
	}

	private int place(PolePosition position) {
		return ((Placement.Placed) set.place(position, false, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true)).id();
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
	void aTorchTetherCanBePickedByItsFlame() {
		int anchor = place(3, 0, true);
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, 0.5, 1.45, 0.5, 1, 0, 0, 6));
		set.remove(anchor);
		int torch = ((Placement.Placed) set.place(PolePosition.onFloor(3, 0, 0), PoleKinds.TORCH_TETHER, true, null,
				TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true)).id();
		assertEquals(torch, PolePicker.pick(set, 0.5, 1.45, 0.5, 1, 0, 0, 6));
	}

	@Test
	void worksStraightDown() {
		int pole = place(0, 0, false);
		assertEquals(pole, PolePicker.pick(set, 0.5, EYE, 0.5, 0, -1, 0, 6));
	}

	@Test
	void aPoleOnAWallOrACeilingIsPickedWhereItIs() {
		int wall = place(new PolePosition(4, 32, 0, Mount.WEST, 0));
		int ceiling = place(new PolePosition(-3, 48, 0, Mount.CEILING, 0));
		int inPane = place(new PolePosition(0, 16, 4, Mount.NORTH, 7));
		// From x = 3 to 4 at a height of 2; above it a pole on a floor would be.
		assertEquals(wall, PolePicker.pick(set, 3.5, 2.05, -2, 0, 0, 1, 6));
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, 3.5, 2.5, -2, 0, 0, 1, 6));
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, 2.9, 2, -2, 0, 0, 1, 6));
		set.setAnchor(wall, true);
		assertEquals(wall, PolePicker.pick(set, 2.9, 2, -2, 0, 0, 1, 6));
		// Down from 3 to 2.
		assertEquals(ceiling, PolePicker.pick(set, -2.5, 2.1, -2, 0, 0, 1, 6));
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, -2.5, 1.9, -2, 0, 0, 1, 6));
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, -2.5, 3.1, -2, 0, 0, 1, 6));
		// Its base is at z = 4 + 7/16, a sixteenth less than the middle of the block.
		assertEquals(inPane, PolePicker.pick(set, -2, 1, 4.43, 1, 0, 0, 6));
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, -2, 1, 4.45, 1, 0, 0, 6));
	}

	@Test
	void aPoleAroundTheEyeIsNotInFrontOfIt() {
		place(0, 0, false);
		int beyond = place(3, 0, false);
		assertEquals(TetherSet.NO_POLE, PolePicker.pick(set, 0.5, 0.5, 0.5, 0, 0, 1, 6));
		assertEquals(beyond, PolePicker.pick(set, 0.5, 0.5, 0.5, 1, 0, 0, 6));
	}
}
