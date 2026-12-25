package com.aidandevelops.tethercrumbs.core;

import static com.aidandevelops.tethercrumbs.core.TestSets.CLEAR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.junit.jupiter.api.Test;

class SpatialQueryTest {
	/** Around the origin, so that negative coordinates and cell borders are covered. */
	private static TetherSet scattered(Random random) {
		TetherSet set = new TetherSet();
		for (int i = 0; i < 3000; i++) {
			set.place(PolePosition.onFloor(random.nextInt(400) - 200, random.nextInt(3200) - 1600, random.nextInt(400) - 200), false,
					TetherRules.DEFAULT, CLEAR);
		}
		for (int id = 0; id < 3000; id += 3) {
			set.remove(id);
		}
		return set;
	}

	@Test
	void nearestPolesMatchAScanOfEverything() {
		Random random = new Random(7);
		TetherSet set = scattered(random);
		IntList all = TestSets.ids(set);
		assertEquals(set.poleCount(), all.size());
		// The small radii go through the grid, the large ones look at every pole.
		double[] radii = {0, 3, 16, 48, 90, 1000, Double.POSITIVE_INFINITY};
		for (int i = 0; i < 700; i++) {
			double x = random.nextDouble() * 440 - 220;
			double y = random.nextDouble() * 240 - 120;
			double z = random.nextDouble() * 440 - 220;
			double radius = radii[i % radii.length];

			IntArrayList expected = new IntArrayList();
			for (int id : all) {
				if (distance(set, id, x, y, z) <= radius) {
					expected.add(id);
				}
			}
			expected.sort((a, b) -> Double.compare(distance(set, a, x, y, z), distance(set, b, x, y, z)));

			IntList found = set.nearestPoles(x, y, z, radius, Integer.MAX_VALUE);
			assertEquals(new IntOpenHashSet(expected), new IntOpenHashSet(found));
			assertEquals(expected.size(), found.size());
			for (int k = 0; k < found.size(); k++) {
				// Order is by a float, so near ties may swap.
				assertEquals(distance(set, expected.getInt(k), x, y, z), distance(set, found.getInt(k), x, y, z), 1e-3);
			}
			assertEquals(found.subList(0, Math.min(5, found.size())), set.nearestPoles(x, y, z, radius, 5));
		}
	}

	private static double distance(TetherSet set, int id, double x, double y, double z) {
		double dx = set.position(id).baseX() - x;
		double dy = set.position(id).baseY() - y;
		double dz = set.position(id).baseZ() - z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	@Test
	void everyPoleIsInTheCellAroundIt() {
		TetherSet set = scattered(new Random(8));
		set.forEachCell(cell -> set.forEachPoleIn(cell, id -> {
			assertEquals(cell, set.cellOf(id));
			assertEquals(Math.floorDiv(set.position(id).blockX(), TetherCell.SIZE), TetherCell.x(cell));
			assertEquals(Math.floorDiv(set.position(id).ySixteenths(), 16 * TetherCell.SIZE), TetherCell.y(cell));
			assertEquals(Math.floorDiv(set.position(id).blockZ(), TetherCell.SIZE), TetherCell.z(cell));
		}));
	}

	@Test
	void everyLinkIsInTheCellOfItsLowerPole() {
		TetherSet set = scattered(new Random(9));
		int[] links = {0};
		set.forEachCell(cell -> set.forEachLinkIn(cell, (low, high) -> {
			assertEquals(cell, set.cellOf(low));
			links[0]++;
		}));
		assertTrue(links[0] > 100);
		assertEquals(set.linkCount(), links[0]);
	}

	@Test
	void cellKeysHoldTheWholeWorld() {
		int[] sideways = {-30_000_000, -33, -32, -1, 0, 31, 32, 30_000_000};
		int[] heights = {-10_000_000, -64, -1, 0, 319, 10_000_000};
		for (int x : sideways) {
			for (int z : sideways) {
				for (int y : heights) {
					long cell = TetherCell.containing(x, y * 16, z);
					assertEquals(Math.floorDiv(x, 32), TetherCell.x(cell));
					assertEquals(Math.floorDiv(y, 32), TetherCell.y(cell));
					assertEquals(Math.floorDiv(z, 32), TetherCell.z(cell));
				}
			}
		}
	}
}
