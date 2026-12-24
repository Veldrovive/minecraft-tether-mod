package com.aidandevelops.tetherline.core;

import static com.aidandevelops.tetherline.core.TestSets.anchor;
import static com.aidandevelops.tetherline.core.TestSets.pole;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

	@Test
	void aChainAddsUpItsLinks() {
		anchor(set, 0, 0);
		pole(set, 10, 0);
		pole(set, 20, 0);
		pole(set, 20, 14);
		assertDistances(0, 10, 20, 34);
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
	}

	@Test
	void eachPoleCountsToTheNearerOfTwoAnchors() {
		anchor(set, 0, 0);
		for (int x = 10; x <= 50; x += 10) {
			pole(set, x, 0);
		}
		anchor(set, 60, 0);
		assertDistances(0, 10, 20, 30, 20, 10, 0);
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
	}

	/**
	 * Long random histories. After every step whose distances are not marked stale they must equal a full
	 * recomputation to the last bit, and a copy of the set kept only from what the listener is told must agree.
	 */
	@ParameterizedTest
	@ValueSource(longs = {1, 2, 3, 4, 5, 6})
	void incrementalDistancesEqualAFullRecomputation(long seed) {
		Random random = new Random(seed);
		TetherRules rules = new TetherRules(8, 3, 1, 8);
		Mirror mirror = new Mirror(set);
		set.setListener(mirror);
		int currentWithoutRecomputing = 0;
		for (int step = 0; step < 4000; step++) {
			IntList ids = TestSets.ids(set);
			int action = random.nextInt(100);
			// Phases of growing and of shrinking, so that emptied slots get cleared out too.
			int placeShare = step / 1000 % 2 == 0 ? 85 : 30;
			if (action < placeShare || ids.isEmpty()) {
				set.place(random.nextInt(100), random.nextInt(100), random.nextInt(100), random.nextInt(40) == 0, rules,
						(ax, ay, az, bx, by, bz) -> random.nextInt(5) != 0);
			} else if (action < 97) {
				set.remove(ids.getInt(random.nextInt(ids.size())));
			} else {
				int id = ids.getInt(random.nextInt(ids.size()));
				set.setAnchor(id, !set.isAnchor(id));
			}

			double[] full = PathDistances.compute(set.snapshot()).distance;
			if (!set.distancesStale()) {
				currentWithoutRecomputing++;
				assertArrayMatches(full);
			} else if (random.nextInt(3) == 0) {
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
		assertArrayEquals(bellmanFord(set.snapshot()),
				PathDistances.compute(set.snapshot()).distance);
	}

	/**
	 * 20 million blocks from the anchor, where the queue's float keys are 2 blocks apart and so order many poles
	 * wrongly. The distances must still be exact, both from scratch and kept current.
	 */
	@Test
	void distancesInTheMillionsAreExact() {
		int far = 20_000_000;
		TetherSnapshot longLink = TetherSnapshot.of(2, new int[] {0, 1}, new int[] {0, far}, new int[2], new int[2],
				new boolean[] {true, false}, new int[2], List.of(TestSets.ALEX), new int[] {0, 0, 1}, new int[] {0});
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
		TetherRules rules = new TetherRules(5, 3, 1, 8);
		for (int i = 0; i < 3000; i++) {
			farSet.place(far + random.nextInt(50), random.nextInt(300), random.nextInt(50), false, rules, TestSets.CLEAR);
		}
		assertTrue(lowered[0] > 1000);

		TetherSnapshot snapshot = farSet.snapshot();
		double[] full = PathDistances.compute(snapshot).distance;
		assertArrayEquals(bellmanFord(snapshot), full);
		Set<Double> exact = new HashSet<>();
		Set<Float> rounded = new HashSet<>();
		for (int pole = 0; pole < full.length; pole++) {
			assertEquals(full[pole], farSet.distance(snapshot.id(pole)));
			exact.add(full[pole]);
			rounded.add((float) full[pole]);
		}
		assertTrue(rounded.size() * 10 < exact.size());
	}

	private void assertArrayMatches(double[] full) {
		TetherSnapshot snapshot = set.snapshot();
		for (int pole = 0; pole < full.length; pole++) {
			assertEquals(full[pole], set.distance(snapshot.id(pole)));
		}
	}

	/** The definition of the distances, with no cleverness, to check the full computation itself. */
	private static double[] bellmanFord(TetherSnapshot snapshot) {
		double[] distance = new double[snapshot.poleCount()];
		Arrays.setAll(distance, pole -> snapshot.isAnchor(pole) ? 0 : TetherSet.UNREACHABLE);
		boolean changed = true;
		while (changed) {
			changed = false;
			for (int pole = 0; pole < distance.length; pole++) {
				for (int link = snapshot.linkStart(pole); link < snapshot.linkStart(pole + 1); link++) {
					int lower = snapshot.lowerPole(link);
					double length = PathDistances.length(snapshot.x, snapshot.y, snapshot.z, pole, lower);
					if (distance[lower] + length < distance[pole]) {
						distance[pole] = distance[lower] + length;
						changed = true;
					}
					if (distance[pole] + length < distance[lower]) {
						distance[lower] = distance[pole] + length;
						changed = true;
					}
				}
			}
		}
		return distance;
	}

	/** What a renderer would know: only what it was told. */
	private static final class Mirror implements TetherListener {
		private final TetherSet set;
		private final Map<Integer, Double> distances = new HashMap<>();
		private final Set<Integer> anchors = new HashSet<>();
		private final Set<Long> links = new HashSet<>();

		private Mirror(TetherSet set) {
			this.set = set;
		}

		private static long link(int lowerId, int higherId) {
			assertTrue(lowerId < higherId);
			return (long) lowerId << 32 | higherId;
		}

		@Override
		public void poleAdded(int id) {
			distances.put(id, set.distance(id));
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
			ids.forEach((int id) -> assertTrue(distances.put(id, set.distance(id)) != set.distance(id)));
		}

		private void assertAgrees() {
			Map<Integer, Double> actualDistances = new HashMap<>();
			Set<Integer> actualAnchors = new HashSet<>();
			Set<Long> actualLinks = new HashSet<>();
			for (int id : TestSets.ids(set)) {
				actualDistances.put(id, set.distance(id));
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
