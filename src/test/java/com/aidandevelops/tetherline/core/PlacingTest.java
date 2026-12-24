package com.aidandevelops.tetherline.core;

import static com.aidandevelops.tetherline.core.TestSets.CLEAR;
import static com.aidandevelops.tetherline.core.TestSets.NO_SIGHT;
import static com.aidandevelops.tetherline.core.TestSets.anchor;
import static com.aidandevelops.tetherline.core.TestSets.place;
import static com.aidandevelops.tetherline.core.TestSets.pole;
import static com.aidandevelops.tetherline.core.TestSets.wallAt;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;

class PlacingTest {
	private final TetherSet set = new TetherSet();

	private IntList neighbours(int id) {
		IntArrayList neighbours = new IntArrayList();
		set.forEachNeighbour(id, neighbours::add);
		neighbours.sort(null);
		return neighbours;
	}

	@Test
	void linksToTheNearestAndToOneFarEnoughAlongTheLine() {
		// They are linked in a line, and the fourth of them from the new pole is the first to make a loop of five with it.
		TetherRules noLinksBetweenTargets = new TetherRules(1.5, 4, 5, 1, 8);
		int[] targets = new int[6];
		for (int i = 0; i < 6; i++) {
			// 12, 10, 8, 6, 4 and 2 blocks from the origin
			targets[i] = place(set, 12 - 2 * i, 0, 0, false, noLinksBetweenTargets).id();
		}
		Placement.Placed placed = place(set, 0, 0, 0, false, TetherRules.DEFAULT);
		assertEquals(IntList.of(targets[5], targets[2]), placed.linkedTo());
	}

	@Test
	void anExistingPoleMayExceedTheCap() {
		TetherRules oneLink = new TetherRules(5, 1, 5, 1, 8);
		int hub = place(set, 0, 0, 0, false, oneLink).id();
		int[][] around = {{4, 0}, {-4, 0}, {0, 4}, {0, -4}};
		for (int[] position : around) {
			place(set, position[0], 0, position[1], false, oneLink);
		}
		assertEquals(4, neighbours(hub).size());
	}

	@Test
	void theDistanceLimitIsInclusiveAndThreeDimensional() {
		int origin = pole(set, 0, 0);
		assertEquals(IntList.of(origin), place(set, 16, 0, 0, false, TetherRules.DEFAULT).linkedTo());

		TetherSet above = new TetherSet();
		TetherRules five = new TetherRules(5, 4, 5, 1, 8);
		above.place(PolePosition.onFloor(0, 0, 0), false, five, CLEAR);
		assertEquals(IntList.of(), linkedTo(above.place(PolePosition.onFloor(3, 4 * 16 + 1, 0), false, five, CLEAR)));
		assertEquals(1, linkedTo(above.place(PolePosition.onFloor(-3, 4 * 16, 0), false, five, CLEAR)).size());
	}

	private static IntList linkedTo(Placement placement) {
		return ((Placement.Placed) placement).linkedTo();
	}

	@Test
	void onlyLinksWhatIsInSightAndTestsFromHeadToHead() {
		pole(set, 4, 0);
		int farButVisible = pole(set, -10, 0);
		Placement placement = set.place(PolePosition.onFloor(0, 8, 0), false, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> {
			assertArrayEquals(new double[] {0.5, 0.5 + PolePosition.HEAD_HEIGHT, 0.5}, new double[] {ax, ay, az});
			assertEquals(PolePosition.HEAD_HEIGHT, by);
			return wallAt(3).clear(ax, ay, az, bx, by, bz);
		});
		assertEquals(IntList.of(farButVisible), linkedTo(placement));
		assertEquals(IntList.of(), linkedTo(set.place(PolePosition.onFloor(0, 80, 0), false, TetherRules.DEFAULT,
				NO_SIGHT)));
	}

	@Test
	void refusesOnlyNearerThanTheMinimumSpacing() {
		int first = pole(set, 0, 0);
		long version = set.version();
		assertEquals(new Placement.TooClose(first), set.place(PolePosition.onFloor(0, 0, 0), false,
				TetherRules.DEFAULT, CLEAR));
		assertEquals(new Placement.TooClose(first), set.place(PolePosition.onFloor(0, 15, 0), true,
				TetherRules.DEFAULT, CLEAR));
		assertEquals(new Placement.TooClose(first), set.place(PolePosition.onFloor(0, -15, 0), false,
				TetherRules.DEFAULT, CLEAR));
		assertEquals(1, set.poleCount());
		assertEquals(version, set.version());
		pole(set, 1, 0);
		place(set, 0, 1, 0, false, TetherRules.DEFAULT);
		assertEquals(3, set.poleCount());
	}

	@Test
	void testsNoMorePolesForSightThanTheRulesAllow() {
		for (int x = 2; x <= 14; x += 2) {
			pole(set, x, 0);
		}
		int[] tests = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			tests[0]++;
			return false;
		};
		set.place(PolePosition.onFloor(0, 0, 0), false, new TetherRules(16, 4, 5, 1, 5), counting);
		assertEquals(5, tests[0]);
	}

	@Test
	void linksAreStoredOnceEach() {
		for (int x = 0; x < 6; x++) {
			for (int z = 0; z < 6; z++) {
				pole(set, 3 * x, 3 * z);
			}
		}
		Set<String> seen = new HashSet<>();
		set.forEachCell(cell -> set.forEachLinkIn(cell, (low, high) -> {
			assertTrue(low < high);
			assertTrue(seen.add(low + "-" + high));
		}));
		assertEquals(set.linkCount(), seen.size());
	}

	@Test
	void removingAPoleTakesItsLinksWithIt() {
		int a = pole(set, 0, 0);
		int b = pole(set, 10, 0);
		int c = pole(set, 20, 0);
		assertTrue(set.remove(b));
		assertFalse(set.remove(b));
		assertFalse(set.contains(b));
		assertEquals(0, set.linkCount());
		assertEquals(IntList.of(), neighbours(a));
		assertEquals(IntList.of(), neighbours(c));
		assertThrows(IllegalArgumentException.class, () -> set.position(b));
	}

	@Test
	void idsAreNeverReused() {
		int last = -1;
		for (int i = 0; i < 2000; i++) {
			int id = pole(set, 0, 0);
			assertTrue(id > last);
			last = id;
			set.remove(id);
		}
		assertTrue(pole(new TetherSet(set.snapshot()), 0, 0) > last);
	}

	@Test
	void switchingToAnchorAndBackKeepsTheLinks() {
		int a = pole(set, 0, 0);
		int b = pole(set, 10, 0);
		assertTrue(set.setAnchor(b, true));
		assertFalse(set.setAnchor(b, true));
		assertTrue(set.isAnchor(b));
		assertEquals(IntList.of(b), neighbours(a));
		assertTrue(set.setAnchor(b, false));
		assertFalse(set.isAnchor(b));
		assertFalse(set.setAnchor(99, true));
		assertEquals(IntList.of(b), neighbours(a));
	}

	@Test
	void anAnchorPlacedIsAnAnchor() {
		assertTrue(set.isAnchor(anchor(set, 0, 0)));
	}

	@Test
	void rulesRejectNonsense() {
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(Double.NaN, 4, 5, 1, 8));
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(1000, 4, 5, 1, 8));
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(16, 0, 5, 1, 8));
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(16, 4, 5, -1, 8));
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(16, 4, 5, 1, 0));
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(16, 4, 5, 1, 65));
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(16, 4, 2, 1, 8));
		assertThrows(IllegalArgumentException.class, () -> new TetherRules(16, 4, 9, 1, 8));
	}
}
