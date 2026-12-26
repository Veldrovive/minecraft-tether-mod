package com.aidandevelops.tethercrumbs.core;

import static com.aidandevelops.tethercrumbs.core.TestSets.CLEAR;
import static com.aidandevelops.tethercrumbs.core.TestSets.wallAt;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Poles on walls and ceilings among those on floors. */
class MountedPolesTest {
	private final TetherSet set = new TetherSet();

	private int place(PolePosition position) {
		return assertInstanceOf(Placement.Placed.class, set.place(position, false, TetherRules.DEFAULT, CLEAR)).id();
	}

	private void assertTooClose(int to, PolePosition position) {
		assertEquals(new Placement.TooClose(to), set.place(position, false, TetherRules.DEFAULT, CLEAR));
	}

	@Test
	void oppositeWallsOfACorridorOneBlockWideTakeOnePoleInEachCell() {
		int one = place(new PolePosition(0, 1, 0, Mount.EAST));
		assertTooClose(one, new PolePosition(0, 1, 0, Mount.WEST));
		place(new PolePosition(0, 2, 0, Mount.WEST));
		place(new PolePosition(0, 1, 1, Mount.WEST));
	}

	@Test
	void aCellTakesOnePoleWhateverItsMount() {
		int floor = place(new PolePosition(0, 0, 0, Mount.FLOOR));
		for (Mount mount : Mount.values()) {
			assertTooClose(floor, new PolePosition(0, 0, 0, mount));
		}
		place(new PolePosition(0, 1, 0, Mount.CEILING));
	}

	/** Which is why poles need not be a whole block apart. */
	@Test
	void aFloorAndAWallInNeighbouringCellsTakeAPoleEach() {
		place(new PolePosition(0, 0, 0, Mount.FLOOR));
		place(new PolePosition(1, 0, 0, Mount.EAST));
		assertEquals(2, set.poleCount());
	}

	/** As above and under a slab. */
	@Test
	void theBasesOfPolesInDifferentCellsCannotBeInOnePlace() {
		int floor = place(new PolePosition(0, 1, 0, Mount.FLOOR));
		assertTooClose(floor, new PolePosition(0, 0, 0, Mount.CEILING));
	}

	@Test
	void aLinkFromAFloorToAWallGoesFromHeadToHead() {
		int floor = place(PolePosition.onFloor(0, 0, 0));
		List<double[]> lines = new ArrayList<>();
		// Its base is at 10, 2.5, 0.5 and its head at 9.265, 2.5, 0.5.
		Placement placed = set.place(new PolePosition(9, 2, 0, Mount.WEST), true, TetherRules.DEFAULT,
				(ax, ay, az, bx, by, bz) -> lines.add(new double[] {ax, ay, az, bx, by, bz}));
		int wall = assertInstanceOf(Placement.Placed.class, placed).id();
		assertEquals(1, lines.size());
		assertArrayEquals(new double[] {0.5, 0.735, 0.5, 9.265, 2.5, 0.5}, lines.getFirst(), 1e-9);
		double length = Math.hypot(9.265 - 0.5, 2.5 - 0.735);
		assertEquals(length, set.length(floor, wall), 1e-9);
		assertEquals(set.length(floor, wall), set.length(wall, floor));
		assertEquals(length, set.distance(floor), 1e-9);
		assertEquals(1, set.hops(floor));
	}

	@Test
	void theLinkDistanceIsThatBetweenTheHeads() {
		place(PolePosition.onFloor(0, 0, 0));
		// Too high for another floor pole, but from there a head hangs down.
		assertEquals(ConnectionProbe.State.NONE,
				set.probe(PolePosition.onFloor(0, 17, 0), TetherRules.DEFAULT, CLEAR).state());
		ConnectionProbe fromCeiling = set.probe(new PolePosition(0, 16, 0, Mount.CEILING), TetherRules.DEFAULT, CLEAR);
		assertEquals(ConnectionProbe.State.CONNECTED, fromCeiling.state());
		assertEquals(17 - 2 * 0.735, fromCeiling.distance(), 1e-9);

		// 15 blocks from base to base, but the poles point away from each other.
		TetherSet apart = new TetherSet();
		apart.place(new PolePosition(16, 0, 0, Mount.EAST), false, TetherRules.DEFAULT, CLEAR);
		assertEquals(ConnectionProbe.State.NONE,
				apart.probe(new PolePosition(0, 0, 0, Mount.WEST), TetherRules.DEFAULT, CLEAR).state());
	}

	@Test
	void aWallHidesAPoleOnItsOtherSide() {
		int near = place(new PolePosition(4, 1, 0, Mount.WEST));
		place(new PolePosition(6, 1, 0, Mount.EAST));
		ConnectionProbe probe = set.probe(PolePosition.onFloor(8, 0, 0), TetherRules.DEFAULT, wallAt(5.5));
		assertEquals(near + 1, probe.poleId());
		assertEquals(ConnectionProbe.State.CONNECTED, probe.state());
		assertEquals(near, set.probe(PolePosition.onFloor(2, 0, 0), TetherRules.DEFAULT, wallAt(5.5)).poleId());
	}

	/** The search by cells must miss no pole whose head is near though its base is in a cell farther away. */
	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void theNearestHeadIsFoundWhereverTheBasesAre(boolean onlyFloors) {
		Random random = new Random(41);
		TetherRules rules = new TetherRules(3.1, 0, 64);
		int found = 0;
		for (int i = 0; i < 4000; i++) {
			// More poles than the search looks at cells, so that it goes by the cells.
			PolePosition any = TestSets.anyPosition(random, 96);
			set.place(onlyFloors ? PolePosition.onFloor(any.cellX(), any.cellY(), any.cellZ()) : any, false, rules,
					CLEAR);
		}
		for (int i = 0; i < 4000; i++) {
			PolePosition from = TestSets.anyPosition(random, 96);
			double nearest = Double.POSITIVE_INFINITY;
			IntList ids = TestSets.ids(set);
			for (int k = 0; k < ids.size(); k++) {
				nearest = Math.min(nearest, headDistance(from, set.position(ids.getInt(k))));
			}
			ConnectionProbe probe = set.probe(from, rules, CLEAR);
			if (nearest > rules.linkDistance()) {
				assertEquals(ConnectionProbe.State.NONE, probe.state());
			} else {
				found++;
				// The order is by a float.
				assertEquals(nearest, probe.distance(), 1e-3);
			}
		}
		assertTrue(found > 500, found + " found");
	}

	private static double headDistance(PolePosition a, PolePosition b) {
		return Math.hypot(Math.hypot(a.headX() - b.headX(), a.headY() - b.headY()), a.headZ() - b.headZ());
	}

	/** Lengths are sums of what is not exact in binary, and distances kept current must still equal recomputed ones. */
	@Test
	void distancesKeptCurrentAreThoseOfARecomputation() {
		Random random = new Random(42);
		for (int i = 0; i < 2000; i++) {
			set.place(TestSets.anyPosition(random, 64), random.nextInt(40) == 0, TetherRules.DEFAULT, CLEAR);
			int id = random.nextInt(set.nextId());
			if (random.nextInt(4) == 0 && set.contains(id)) {
				set.remove(id);
			}
			if (set.distancesStale()) {
				set.recomputeDistances();
			}
		}
		TetherSet restored = new TetherSet(set.snapshot());
		restored.recomputeDistances();
		IntArrayList ids = new IntArrayList(TestSets.ids(set));
		assertTrue(ids.size() > 500);
		ids.forEach(id -> {
			assertEquals(restored.distance(id), set.distance(id));
			assertEquals(restored.hops(id), set.hops(id));
			assertEquals(restored.position(id), set.position(id));
		});
	}
}
