package com.aidandevelops.tetherline.core;

import static com.aidandevelops.tetherline.core.TestSets.anchor;
import static com.aidandevelops.tetherline.core.TestSets.pole;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PathDistancesTest {
	private final TetherSet set = new TetherSet();

	private void assertDistances(double... expected) {
		for (int id = 0; id < expected.length; id++) {
			assertEquals(expected[id], set.distance(id), "pole " + id);
		}
	}

	private void assertHops(int... expected) {
		for (int id = 0; id < expected.length; id++) {
			assertEquals(expected[id], set.hops(id), "pole " + id);
		}
	}

	@Test
	void aChainAddsUpItsLinks() {
		anchor(set, 0, 0);
		pole(set, 10, 0);
		pole(set, 20, 0);
		pole(set, 20, 14);
		assertDistances(0, 10, 20, 34);
		assertHops(0, 1, 2, 3);
		assertFalse(set.distancesStale());
	}

	@Test
	void branchesAreMeasuredAlongTheirOwnPath() {
		anchor(set, 0, 0);
		pole(set, 10, 0);
		pole(set, 20, 10);
		pole(set, 20, -10);
		double diagonal = Math.sqrt(200);
		assertDistances(0, 10, 10 + diagonal, 10 + diagonal);
		assertHops(0, 1, 2, 2);
	}

	@Test
	void eachPoleCountsToTheNearerOfTwoAnchors() {
		anchor(set, 0, 0);
		for (int x = 10; x <= 50; x += 10) {
			pole(set, x, 0);
		}
		anchor(set, 60, 0);
		assertDistances(0, 10, 20, 30, 20, 10, 0);
		assertHops(0, 1, 2, 3, 2, 1, 0);
	}

	@Test
	void linksAreCountedOnTheShortestWayNotOnThatWithTheFewest() {
		anchor(set, 0, 0);
		pole(set, 5, 0);
		TetherRules anyLoop = TetherRules.of(16, 4, 3);
		TestSets.place(set, 10, 0, 0, false, anyLoop);
		assertDistances(0, 5, 10);
		// Straight to the anchor is as long as by way of pole 1, and one link instead of two.
		assertHops(0, 1, 1);
		TestSets.place(set, 14, 0, 3, false, anyLoop);
		assertDistances(0, 5, 10, Math.sqrt(205));
		assertHops(0, 1, 1, 1);
	}

	@Test
	void aCrossLinkDoesNotChangeTheCountOfTheShorterWay() {
		anchor(set, 0, 0);
		add(1, 10, 0, 0);
		add(2, 20, 0, 1);
		add(3, 0, 15, 0);
		// From pole 2, which is two links and 20 blocks away, to pole 3, which is one link and 15 blocks away.
		add(4, 10, 15, 2, 3);
		assertDistances(0, 10, 20, 15, 25);
		assertHops(0, 1, 2, 1, 2);
	}

	/** Two ways of 20 blocks lead to pole 3; the one with fewer links comes second. */
	@Test
	void aWayAsLongWithFewerLinksIsCountedAndReported() {
		anchor(set, 0, 0);
		add(1, 8, 0, 0);
		add(2, 14, 0, 1);
		add(3, 20, 0, 2);
		add(4, 26, 0, 3);
		assertHops(0, 1, 2, 3, 4);
		IntOpenHashSet changed = new IntOpenHashSet();
		set.setListener(new TetherListener() {
			@Override
			public void distancesChanged(IntCollection ids) {
				changed.addAll(ids);
			}
		});
		add(5, 10, 0, 0, 3);
		assertDistances(0, 8, 14, 20, 26, 10);
		assertHops(0, 1, 2, 2, 3, 1);
		assertEquals(new IntOpenHashSet(IntList.of(3, 4)), changed);

		changed.clear();
		set.remove(5);
		assertTrue(set.distancesStale());
		set.recomputeDistances();
		assertDistances(0, 8, 14, 20, 26);
		assertHops(0, 1, 2, 3, 4);
		assertEquals(new IntOpenHashSet(IntList.of(3, 4)), changed);
	}

	private void add(int id, int x, int z, int... linkedTo) {
		set.add(id, PolePosition.onFloor(x, 0, z), false, null, IntList.of(linkedTo));
	}

	@Test
	void aShortcutLowersEverythingBehindIt() {
		// A U from the anchor: out, across and back, with its end 20 blocks from the anchor.
		int[][] trail = {{0, 0}, {12, 0}, {24, 0}, {24, 12}, {24, 24}, {12, 24}, {0, 24}, {-12, 24}};
		anchor(set, 0, 0);
		for (int i = 1; i < trail.length; i++) {
			pole(set, trail[i][0], trail[i][1]);
		}
		assertDistances(0, 12, 24, 36, 48, 60, 72, 84);
		IntOpenHashSet changed = new IntOpenHashSet();
		set.setListener(new TetherListener() {
			@Override
			public void distancesChanged(IntCollection ids) {
				changed.addAll(ids);
			}
		});
		pole(set, 0, 12);
		assertDistances(0, 12, 24, 36, 48, 36, 24, 36, 12);
		assertHops(0, 1, 2, 3, 4, 3, 2, 3, 1);
		assertEquals(new IntOpenHashSet(IntList.of(5, 6, 7)), changed);
	}

	@Test
	void groupsWithoutAnAnchorAreUnreachableUntilTheyGetOne() {
		anchor(set, 0, 0);
		pole(set, 100, 0);
		pole(set, 110, 0);
		assertDistances(0, TetherSet.UNREACHABLE, TetherSet.UNREACHABLE);
		set.setAnchor(2, true);
		assertDistances(0, 10, 0);
		assertHops(0, 1, 0);
		assertFalse(set.distancesStale());
	}

	@Test
	void removingTheEndOfATrailNeedsNoRecomputation() {
		anchor(set, 0, 0);
		pole(set, 10, 0);
		pole(set, 20, 0);
		set.remove(2);
		assertFalse(set.distancesStale());
		set.remove(0);
		assertTrue(set.distancesStale());
		set.recomputeDistances();
		assertFalse(set.distancesStale());
		assertEquals(TetherSet.UNREACHABLE, set.distance(1));
		assertEquals(0, set.hops(1));
	}

	@Test
	void takingAnAnchorAwayIsPutRightByARecomputation() {
		anchor(set, 0, 0);
		pole(set, 10, 0);
		anchor(set, 20, 0);
		set.setAnchor(0, false);
		assertTrue(set.distancesStale());
		set.recomputeDistances();
		assertDistances(20, 10, 0);
		assertHops(2, 1, 0);

		int alone = anchor(set, 500, 0);
		set.setAnchor(alone, false);
		assertFalse(set.distancesStale());
		assertEquals(TetherSet.UNREACHABLE, set.distance(alone));
	}

	@Test
	void aRecomputationAppliesOnlyToTheVersionItWasMadeFrom() {
		anchor(set, 0, 0);
		pole(set, 10, 0);
		anchor(set, 20, 0);
		set.remove(0);
		PathDistances outdated = PathDistances.compute(set.snapshot());
		set.remove(2);
		assertFalse(set.applyDistances(outdated));
		assertTrue(set.distancesStale());
		assertEquals(10, set.distance(1));

		PathDistances current = PathDistances.compute(set.snapshot());
		assertTrue(set.applyDistances(current));
		assertFalse(set.distancesStale());
		assertEquals(TetherSet.UNREACHABLE, set.distance(1));
	}

	@Test
	void aRestoredSetTakesDistancesComputedFromItsSnapshot() {
		anchor(set, 0, 0);
		pole(set, 10, 0);
		TetherSnapshot snapshot = set.snapshot();
		TetherSet restored = new TetherSet(snapshot);
		assertTrue(restored.distancesStale());
		assertTrue(restored.applyDistances(PathDistances.compute(snapshot)));
		assertEquals(10, restored.distance(1));
		assertEquals(1, restored.hops(1));
	}

	/**
	 * Long random histories. After every step whose distances are not marked stale they must equal a full
	 * recomputation to the last bit, and a copy of the set kept only from what the listener is told must agree. With odd
	 * seeds the poles stand on a grid, where many ways are equally long.
	 */
	@ParameterizedTest
	@ValueSource(longs = {1, 2, 3, 4, 5, 6})
	void incrementalDistancesEqualAFullRecomputation(long seed) {
		Random random = new Random(seed);
		int grid = seed % 2 == 0 ? 1 : 4;
		TetherRules rules = new TetherRules(8, 3, 5, 1, 8);
		Mirror mirror = new Mirror(set);
		set.setListener(mirror);
		int currentWithoutRecomputing = 0;
		for (int step = 0; step < 4000; step++) {
			IntList ids = TestSets.ids(set);
			int action = random.nextInt(100);
			// Phases of growing and of shrinking, so that emptied slots get cleared out too.
			int placeShare = step / 1000 % 2 == 0 ? 85 : 30;
			if (action < placeShare || ids.isEmpty()) {
				set.place(PolePosition.onFloor(random.nextInt(100) / grid * grid, grid == 1 ? random.nextInt(100) : 64 * random.nextInt(2),
						random.nextInt(100) / grid * grid), random.nextInt(40) == 0, rules,
						(ax, ay, az, bx, by, bz) -> random.nextInt(5) != 0);
			} else if (action < 97) {
				set.remove(ids.getInt(random.nextInt(ids.size())), rules, TestSets.CLEAR);
			} else {
				int id = ids.getInt(random.nextInt(ids.size()));
				set.setAnchor(id, !set.isAnchor(id));
			}

			PathDistances full = PathDistances.compute(set.snapshot());
			if (!set.distancesStale()) {
				currentWithoutRecomputing++;
				assertArrayMatches(full);
			} else if (random.nextInt(3) != 0) {
				set.recomputeDistances();
				assertArrayMatches(full);
			}
			for (int id : TestSets.ids(set)) {
				assertTrue(set.distance(id) >= 0);
			}
			if (step % 20 == 0) {
				mirror.assertAgrees();
			}
		}
		assertTrue(currentWithoutRecomputing > 1000);
		assertIsRight(set.snapshot());
	}

	/**
	 * 20 million blocks from the anchor, where the queue's float keys are 2 blocks apart and so order many poles
	 * wrongly. The distances must still be exact, both from scratch and kept current.
	 */
	@Test
	void distancesInTheMillionsAreExact() {
		int far = 20_000_000;
		TetherSnapshot longLink = TetherSnapshot.of(2, new int[] {0, 1}, new int[] {0, far}, new int[2], new int[2],
				new byte[2], new boolean[] {true, false}, new byte[2], new int[2], List.of(TestSets.ALEX), new int[] {0, 0, 1},
						new int[] {0});
		TetherSet farSet = new TetherSet(longLink);
		farSet.recomputeDistances();
		assertEquals(far, farSet.distance(1));

		int[] lowered = {0};
		farSet.setListener(new TetherListener() {
			@Override
			public void distancesChanged(IntCollection ids) {
				lowered[0] += ids.size();
			}
		});
		Random random = new Random(31);
		TetherRules rules = new TetherRules(5, 3, 5, 1, 8);
		for (int i = 0; i < 3000; i++) {
			farSet.place(PolePosition.onFloor(far + random.nextInt(50), random.nextInt(300), random.nextInt(50)),
					false, rules, TestSets.CLEAR);
			if (farSet.distancesStale()) {
				farSet.recomputeDistances();
			}
		}
		assertTrue(lowered[0] > 1000);

		TetherSnapshot snapshot = farSet.snapshot();
		assertIsRight(snapshot);
		double[] full = PathDistances.compute(snapshot).distance;
		Set<Double> exact = new HashSet<>();
		Set<Float> rounded = new HashSet<>();
		for (int pole = 0; pole < full.length; pole++) {
			assertEquals(full[pole], farSet.distance(snapshot.id(pole)));
			exact.add(full[pole]);
			rounded.add((float) full[pole]);
		}
		assertTrue(rounded.size() * 10 < exact.size());
	}

	private void assertArrayMatches(PathDistances full) {
		TetherSnapshot snapshot = set.snapshot();
		for (int pole = 0; pole < full.distance.length; pole++) {
			assertEquals(full.distance[pole], set.distance(snapshot.id(pole)));
			assertEquals(full.hops[pole], set.hops(snapshot.id(pole)));
		}
	}

	/** Checks the full computation itself against the definition of both, with no cleverness: Bellman and Ford's way. */
	private static void assertIsRight(TetherSnapshot snapshot) {
		int[] hops = new int[snapshot.poleCount()];
		double[] distance = new double[snapshot.poleCount()];
		Arrays.setAll(distance, pole -> snapshot.isAnchor(pole) ? 0 : TetherSet.UNREACHABLE);
		boolean changed = true;
		while (changed) {
			changed = false;
			for (int pole = 0; pole < distance.length; pole++) {
				for (int link = snapshot.linkStart(pole); link < snapshot.linkStart(pole + 1); link++) {
					int lower = snapshot.lowerPole(link);
					double length = PathDistances.length(snapshot.x, snapshot.y, snapshot.z, snapshot.mount, pole,
							lower);
					changed |= improve(distance, hops, lower, pole, length) | improve(distance, hops, pole, lower, length);
				}
			}
		}
		PathDistances full = PathDistances.compute(snapshot);
		assertArrayEquals(distance, full.distance);
		assertArrayEquals(hops, full.hops);
	}

	private static boolean improve(double[] distance, int[] hops, int from, int to, double length) {
		double through = distance[from] + length;
		if (through < distance[to] || through == distance[to] && through < TetherSet.UNREACHABLE
				&& hops[from] + 1 < hops[to]) {
			distance[to] = through;
			hops[to] = hops[from] + 1;
			return true;
		}
		return false;
	}

	/** What a renderer would know: only what it was told. */
	private static final class Mirror implements TetherListener {
		private final TetherSet set;
		private final Map<Integer, Way> distances = new HashMap<>();
		private final Set<Integer> anchors = new HashSet<>();
		private final Set<Long> links = new HashSet<>();

		private record Way(double distance, int hops) {
		}

		private Mirror(TetherSet set) {
			this.set = set;
		}

		private Way way(int id) {
			return new Way(set.distance(id), set.hops(id));
		}

		private static long link(int lowerId, int higherId) {
			assertTrue(lowerId < higherId);
			return (long) lowerId << 32 | higherId;
		}

		@Override
		public void poleAdded(int id) {
			distances.put(id, way(id));
			if (set.isAnchor(id)) {
				anchors.add(id);
			}
		}

		@Override
		public void poleRemoved(int id) {
			set.cellOf(id);
			distances.remove(id);
			anchors.remove(id);
		}

		@Override
		public void linkAdded(int lowerId, int higherId) {
			assertTrue(links.add(link(lowerId, higherId)));
		}

		@Override
		public void linkRemoved(int lowerId, int higherId) {
			set.cellOf(lowerId);
			assertTrue(links.remove(link(lowerId, higherId)));
		}

		@Override
		public void anchorChanged(int id, boolean anchor) {
			assertTrue(anchor ? anchors.add(id) : anchors.remove(id));
		}

		@Override
		public void distancesChanged(IntCollection ids) {
			ids.forEach((int id) -> assertNotEquals(distances.put(id, way(id)), way(id)));
		}

		private void assertAgrees() {
			Map<Integer, Way> actualDistances = new HashMap<>();
			Set<Integer> actualAnchors = new HashSet<>();
			Set<Long> actualLinks = new HashSet<>();
			for (int id : TestSets.ids(set)) {
				actualDistances.put(id, way(id));
				if (set.isAnchor(id)) {
					actualAnchors.add(id);
				}
			}
			set.forEachCell(cell -> set.forEachLinkIn(cell, (low, high) -> actualLinks.add(link(low, high))));
			assertEquals(actualDistances, distances);
			assertEquals(actualAnchors, anchors);
			assertEquals(actualLinks, links);
			assertEquals(set.poleCount(), distances.size());
			assertEquals(set.linkCount(), links.size());
		}
	}
}
