package com.aidandevelops.tetherline.core;

import static com.aidandevelops.tetherline.core.TestSets.CLEAR;
import static com.aidandevelops.tetherline.core.TestSets.NO_SIGHT;
import static com.aidandevelops.tetherline.core.TestSets.anyPosition;
import static com.aidandevelops.tetherline.core.TestSets.place;
import static com.aidandevelops.tetherline.core.TestSets.pole;
import static com.aidandevelops.tetherline.core.TestSets.wallAt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.aidandevelops.tetherline.core.PlainSolver.Link;

class LinkSolverTest {
	/** No link but those a test asks for. */
	private static final TetherRules ALONE = TetherRules.of(1, 1, 5);

	private final TetherSet set = new TetherSet();

	private static TetherRules smallestLoop(int poles) {
		return TetherRules.of(16, 4, poles);
	}

	/** Pairs of ids. */
	private void assertLinks(int... pairs) {
		Set<Link> expected = new TreeSet<>();
		for (int i = 0; i < pairs.length; i += 2) {
			expected.add(new Link(pairs[i], pairs[i + 1]));
		}
		assertEquals(expected, PlainSolver.linksOf(set));
	}

	private static LinkChanges changes(IntList removed, IntList added) {
		return new LinkChanges(removed, added);
	}

	@Test
	void threePolesCloseTogetherFormALine() {
		// The one in the middle last.
		pole(set, 0, 0);
		pole(set, 6, 0);
		Placement.Placed middle = place(set, 3, 0, 1, false, TetherRules.DEFAULT);
		assertEquals(IntList.of(0, 1), middle.linkedTo());
		assertEquals(changes(IntList.of(0, 1), IntList.of()), middle.others());
		assertLinks(0, 2, 1, 2);
	}

	@Test
	void aPoleBetweenTwoTakesOverTheirLink() {
		pole(set, 0, 0);
		pole(set, 15, 0);
		pole(set, 30, 0);
		assertLinks(0, 1, 1, 2);
		assertEquals(changes(IntList.of(1, 2), IntList.of()), place(set, 22, 0, 0, false, TetherRules.DEFAULT).others());
		assertLinks(0, 1, 1, 3, 2, 3);
	}

	@Test
	void fiveInARingCloseAndFourOnlyIfAllowed() {
		int[][] five = {{10, 0}, {3, 10}, {-8, 6}, {-8, -6}, {3, -10}};
		for (int[] at : five) {
			pole(set, at[0], at[1]);
		}
		assertLinks(0, 1, 1, 2, 2, 3, 3, 4, 0, 4);
		int[][] four = {{0, 0}, {12, 0}, {12, 12}, {0, 12}};
		for (int smallestLoop = 3; smallestLoop <= 8; smallestLoop++) {
			TetherSet square = new TetherSet();
			for (int[] at : four) {
				place(square, at[0], 0, at[1], false, smallestLoop(smallestLoop));
			}
			assertEquals(smallestLoop <= 4 ? 4 : 3, square.linkCount());
		}
	}

	@Test
	void threeAllowsTheTriangle() {
		for (int smallestLoop = 3; smallestLoop <= 4; smallestLoop++) {
			TetherSet triangle = new TetherSet();
			place(triangle, 0, 0, 0, false, smallestLoop(smallestLoop));
			place(triangle, 5, 0, 0, false, smallestLoop(smallestLoop));
			place(triangle, 3, 0, 4, false, smallestLoop(smallestLoop));
			assertEquals(smallestLoop == 3 ? 3 : 2, triangle.linkCount());
		}
	}

	@Test
	void separateNetworksAreJoinedEvenByPolesWithEnoughLinks() {
		TetherRules oneLink = TetherRules.of(16, 1, 5);
		for (int x : new int[] {-30, -20, -10, 10, 20, 30}) {
			place(set, x, 0, 0, false, oneLink);
		}
		assertLinks(0, 1, 1, 2, 3, 4, 4, 5);
		assertEquals(IntList.of(2, 3), place(set, 0, 0, 1, false, oneLink).linkedTo());
	}

	/** Then a loop closes only if all its poles may have two links; else its longest link is left out. */
	@Test
	void aLargeLoopStaysOpenWherePolesHaveEnoughLinks() {
		int[][] horseshoe = {{0, 0}, {8, 0}, {16, 8}, {16, 20}, {8, 28}, {-4, 26}, {-8, 14}};
		for (int maxLinks = 1; maxLinks <= 2; maxLinks++) {
			TetherSet open = new TetherSet();
			TetherRules rules = TetherRules.of(16, maxLinks, 5);
			for (int[] at : horseshoe) {
				place(open, at[0], 0, at[1], false, rules);
			}
			assertEquals(6, open.linkCount());
			Placement.Placed last = place(open, -4, 0, 6, false, rules);
			assertEquals(IntList.of(0, 6), last.linkedTo());
			assertEquals(maxLinks == 1 ? IntList.of(5, 6) : IntList.of(), last.others().removed());
		}
	}

	@Test
	void removingAPoleLinksItsNeighboursAndPuttingItBackRestoresTheLinks() {
		pole(set, 0, 0);
		pole(set, 7, 0);
		pole(set, 14, 0);
		pole(set, 40, 0);
		assertEquals(changes(IntList.of(), IntList.of(0, 2)), set.remove(1, TetherRules.DEFAULT, CLEAR));
		assertLinks(0, 2);
		pole(set, 7, 0);
		assertLinks(0, 4, 2, 4);
		assertNull(set.remove(1, TetherRules.DEFAULT, CLEAR));
		// Out of each other's sight they stay apart.
		assertEquals(LinkChanges.NONE, set.remove(4, TetherRules.DEFAULT, NO_SIGHT));
		assertLinks();
	}

	@Test
	void nothingIsAskedAboutPairsThatAreLinkedOrNotNeeded() {
		int[] rays = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			rays[0]++;
			return true;
		};
		for (int[] at : new int[][] {{0, 0}, {5, 0}, {10, 1}, {4, 4}, {8, 5}, {1, 8}}) {
			int before = rays[0];
			Placement.Placed placed = assertInstanceOf(Placement.Placed.class,
					set.place(PolePosition.onFloor(at[0], 0, at[1]), false, TetherRules.DEFAULT, counting));
			assertEquals(placed.linkedTo().size() + placed.others().addedCount(), rays[0] - before);
		}
		rays[0] = 0;
		set.relink(0, 0, 0, 100, TetherRules.DEFAULT, counting);
		assertEquals(0, rays[0]);
	}

	/** They are where the game knows nothing about the blocks. */
	@Test
	void linksOfPolesWhereNothingIsKnownStayAsTheyAre() {
		TetherRules web = TetherRules.of(16, 8, 3);
		for (int x = 0; x < 6; x++) {
			place(set, x * 2, 0, x % 2 * 2, false, web);
		}
		Set<Link> before = PlainSolver.linksOf(set);
		SightTest halfKnown = new SightTest() {
			@Override
			public boolean clear(double ax, double ay, double az, double bx, double by, double bz) {
				return true;
			}

			@Override
			public boolean isKnown(double x, double z) {
				return x < 6;
			}
		};
		LinkChanges changes = set.relink(0, 0, 0, 100, TetherRules.DEFAULT, halfKnown);
		assertTrue(changes.removedCount() > 0);
		for (int i = 0; i < changes.removed().size(); i++) {
			assertTrue(changes.removed().getInt(i) < 3);
		}
		Set<Link> after = PlainSolver.linksOf(set);
		before.stream().filter(link -> link.higher() >= 3).forEach(link -> assertTrue(after.contains(link)));
	}

	/** Two walls with an opening each, the same for a line in both directions. */
	private static SightTest walls(Random random, int size) {
		double wallX = random.nextInt(size) - size / 2;
		double wallZ = random.nextInt(size) - size / 2;
		double opening = random.nextInt(size) - size / 2;
		return (ax, ay, az, bx, by, bz) -> crosses(ax, az, bx, bz, wallX, opening) && crosses(az, ax, bz, bx, wallZ, opening);
	}

	private static boolean crosses(double a, double aside, double b, double bside, double wall, double opening) {
		if (a < wall == b < wall) {
			return true;
		}
		double at = a < b ? aside + (bside - aside) * (wall - a) / (b - a) : bside + (aside - bside) * (wall - b) / (a - b);
		return Math.abs(at - opening) < 6;
	}

	/** Poles without links, on any mount or in a grid on the floor, where many are equally far apart. */
	private static TetherSet field(Random random, int poles, int size, boolean grid) {
		TetherSet field = new TetherSet();
		for (int i = 0; i < poles; i++) {
			PolePosition any = anyPosition(random, size);
			field.place(grid ? PolePosition.onFloor(any.blockX() / 4 * 4, 0, any.blockZ() / 4 * 4)
					: new PolePosition(any.blockX(), any.ySixteenths() / 8, any.blockZ(), any.mount(), any.inset()), false,
					ALONE, NO_SIGHT);
		}
		assertEquals(0, field.linkCount());
		return field;
	}

	private static TetherRules anyRules(Random random) {
		return new TetherRules(6 + random.nextInt(11), 1 + random.nextInt(6), 3 + random.nextInt(6), 1, 8);
	}

	/** All at once the result is that of the reference, and choosing again anywhere changes nothing. */
	@ParameterizedTest
	@ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
	void wholeFieldsAreSolvedAsTheRulesSayAndStaySo(long seed) {
		Random random = new Random(seed);
		int links = 0;
		for (int world = 0; world < 40; world++) {
			TetherSet field = field(random, 120, 60, world % 2 == 0);
			TetherRules rules = anyRules(random);
			SightTest sight = walls(random, 60);
			Set<Link> expected = PlainSolver.solve(field, rules, sight);
			field.relink(0, 0, 0, 1000, rules, sight);
			assertEquals(expected, PlainSolver.linksOf(field));
			links += expected.size();

			for (int again = 0; again < 40; again++) {
				IntArrayList region = new IntArrayList(TestSets.ids(field));
				PolePosition around = anyPosition(random, 60);
				double radius = random.nextInt(40);
				boolean scattered = random.nextInt(4) == 0;
				region.removeIf((int id) -> scattered ? random.nextInt(3) == 0
						: Math.hypot(field.position(id).baseX() - around.baseX(), field.position(id).baseZ() - around.baseZ()) > radius);
				assertEquals(LinkChanges.NONE, field.relink(region, rules, sight));
			}
		}
		assertTrue(links > 1000, "links: " + links);
	}

	/** Removing a pole of a solved field and placing it again gives the links it had, though it has a new id. */
	@Test
	void aPolePutBackRestoresASolvedField() {
		Random random = new Random(9);
		int restored = 0;
		for (int world = 0; world < 200; world++) {
			TetherSet field = field(random, 60, 70, false);
			TetherRules rules = new TetherRules(12, 4, 5, 1, 48);
			SightTest sight = walls(random, 70);
			field.relink(0, 0, 0, 1000, rules, sight);
			Set<Link> before = PlainSolver.linksOf(field);
			IntList ids = TestSets.ids(field);
			int id = ids.getInt(random.nextInt(ids.size()));
			PolePosition position = field.position(id);
			field.remove(id, rules, sight);
			if (field.place(position, false, rules, sight) instanceof Placement.Placed placed) {
				Set<Link> after = new TreeSet<>();
				for (Link link : PlainSolver.linksOf(field)) {
					after.add(link.higher() == placed.id() ? new Link(Math.min(link.lower(), id), Math.max(link.lower(), id)) : link);
				}
				assertEquals(before, after);
				restored++;
			}
		}
		assertTrue(restored > 150, "restored: " + restored);
	}

	/**
	 * With nothing in the way, or if a new pole could be linked to every pole in reach, whatever could be joined is. With the
	 * limit on what a new pole is tested against, one that sees only a pole beyond that limit stays apart from it.
	 */
	@ParameterizedTest
	@ValueSource(ints = {3, 4, 5, 6, 7, 8})
	void placingAndRemovingNeverClosesASmallLoop(int smallestLoop) {
		int apart = 0;
		int worlds = 60;
		for (int world = 0; world < 2 * worlds; world++) {
			Random random = new Random(world / 2 * 10 + smallestLoop);
			boolean limited = world % 2 == 0;
			boolean clear = world % 3 == 0;
			TetherSet field = new TetherSet();
			TetherRules rules = new TetherRules(8 + random.nextInt(9), 1 + random.nextInt(6), smallestLoop, 1, limited ? 8 : 64);
			SightTest walls = walls(random, 60);
			SightTest sight = clear ? CLEAR : walls;
			for (int i = 0; i < 100; i++) {
				PolePosition any = anyPosition(random, 60);
				PolePosition position = PolePosition.onFloor(any.blockX(), any.ySixteenths() / 8, any.blockZ());
				ConnectionProbe probe = field.probe(position, rules, sight);
				if (field.place(position, false, rules, sight) instanceof Placement.Placed placed) {
					assertEquals(probe.state() == ConnectionProbe.State.CONNECTED, !placed.linkedTo().isEmpty());
				}
				if (random.nextInt(10) == 0) {
					field.remove(random.nextInt(field.nextId()), rules, sight);
				}
			}
			assertTrue(PlainSolver.smallestLoop(field) >= smallestLoop);
			int parts = PlainSolver.parts(field, PlainSolver.linksOf(field));
			int reference = PlainSolver.parts(field, PlainSolver.solve(field, rules, sight));
			assertTrue(parts >= reference);
			if (parts > reference) {
				assertTrue(limited && !clear, "world " + world);
				apart++;
			}
		}
		System.out.printf("Built one at a time, smallest loop %d: %d of %d fields in more parts than need be%n", smallestLoop,
				apart, worlds);
	}

	/** Where only the farther of two poles can be seen, that one. */
	@Test
	void theNearestInSightIsLinkedAndWithNoneThePoleStandsAlone() {
		int far = pole(set, -9, 0);
		pole(set, 5, 0);
		PolePosition position = PolePosition.onFloor(0, 0, 0);
		assertEquals(far, set.probe(position, TetherRules.DEFAULT, wallAt(3)).poleId());
		TetherSet hidden = new TetherSet(set.snapshot());
		assertEquals(IntList.of(far), ((Placement.Placed) set.place(position, false, TetherRules.DEFAULT, wallAt(3))).linkedTo());
		assertEquals(ConnectionProbe.State.BLOCKED, hidden.probe(position, TetherRules.DEFAULT, NO_SIGHT).state());
		assertEquals(IntList.of(), ((Placement.Placed) hidden.place(position, false, TetherRules.DEFAULT, NO_SIGHT)).linkedTo());
	}

	/** Whoever listens hears of each link that comes or goes, once, while both poles can be read. */
	@Test
	void theListenerHearsOfEveryLink() {
		Set<Link> heard = new TreeSet<>();
		set.setListener(new TetherListener() {
			@Override
			public void linkAdded(int lowerId, int higherId) {
				assertTrue(set.contains(lowerId) && set.contains(higherId) && heard.add(new Link(lowerId, higherId)));
			}

			@Override
			public void linkRemoved(int lowerId, int higherId) {
				assertTrue(set.contains(lowerId) && set.contains(higherId) && heard.remove(new Link(lowerId, higherId)));
			}
		});
		Random random = new Random(3);
		for (int i = 0; i < 1500; i++) {
			if (random.nextInt(3) == 0 && set.poleCount() > 0) {
				IntList ids = TestSets.ids(set);
				set.remove(ids.getInt(random.nextInt(ids.size())), TetherRules.DEFAULT, wallAt(3));
			} else {
				set.place(anyPosition(random, 40), false, TetherRules.DEFAULT, wallAt(3));
			}
			if (i % 100 == 99) {
				set.relink(0, 0, 0, 30, anyRules(random), CLEAR);
			}
			assertEquals(PlainSolver.linksOf(set), heard);
		}
	}

	@Test
	void changesByOthersAreCarriedOutWholeOrNotAtAll() {
		pole(set, 0, 0);
		pole(set, 8, 0);
		pole(set, 16, 0);
		pole(set, 100, 0);
		assertLinks(0, 1, 1, 2);
		PolePosition position = PolePosition.onFloor(8, 0, 4);
		LinkChanges[] wrong = {
				changes(IntList.of(0, 1, 0, 2), IntList.of()), // not linked
				changes(IntList.of(0, 1), IntList.of(1, 2)), // linked already
				changes(IntList.of(0, 1, 1, 9), IntList.of()), // no such pole
				changes(IntList.of(0, 1), IntList.of(2, 4)), // the new pole, or none
		};
		long version = set.version();
		for (LinkChanges others : wrong) {
			assertThrows(IllegalArgumentException.class, () -> set.add(4, position, false, null, IntList.of(1), others));
			assertThrows(IllegalArgumentException.class, () -> set.remove(3, others));
		}
		// A link of the pole that goes is none of the others.
		assertThrows(IllegalArgumentException.class, () -> set.remove(1, changes(IntList.of(0, 1), IntList.of())));
		assertThrows(IllegalArgumentException.class, () -> set.remove(1, changes(IntList.of(), IntList.of(1, 3))));
		assertEquals(version, set.version());
		assertEquals(4, set.poleCount());
		assertLinks(0, 1, 1, 2);

		set.add(4, position, false, null, IntList.of(1), changes(IntList.of(0, 1), IntList.of(0, 2)));
		assertLinks(0, 2, 1, 2, 1, 4);
		assertTrue(set.remove(1, changes(IntList.of(0, 2), IntList.of(2, 4))));
		assertLinks(2, 4);
	}

	@Test
	void pairsThatAreNoneAreNotTaken() {
		for (IntList pairs : new IntList[] {IntList.of(1), IntList.of(1, 1), IntList.of(2, 1), IntList.of(-1, 1),
				IntList.of(1, 2, 1, 2)}) {
			assertThrows(IllegalArgumentException.class, () -> changes(pairs, IntList.of()));
			assertThrows(IllegalArgumentException.class, () -> changes(IntList.of(), pairs));
		}
		assertThrows(IllegalArgumentException.class, () -> changes(IntList.of(1, 2), IntList.of(1, 2)));
	}

	/** Whether they are connected already takes going through a whole one of them. */
	@Test
	void largeNetworksAreJoined() {
		TetherRules rules = TetherRules.of(16, 1, 5);
		for (int side = 0; side < 2; side++) {
			for (int i = 0; i < 12_000; i++) {
				place(set, (side == 0 ? -1 : 1) * (10 + i * 10), 0, 0, false, rules);
			}
		}
		assertEquals(2, place(set, 0, 0, 0, false, rules).linkedTo().size());
		assertEquals(set.poleCount() - 1, set.linkCount());
	}
}
