package com.aidandevelops.tetherline.core;

import static com.aidandevelops.tetherline.core.TestSets.CLEAR;
import static com.aidandevelops.tetherline.core.TestSets.NO_SIGHT;
import static com.aidandevelops.tetherline.core.TestSets.anyPosition;
import static com.aidandevelops.tetherline.core.TestSets.place;
import static com.aidandevelops.tetherline.core.TestSets.pole;
import static com.aidandevelops.tetherline.core.TestSets.wallAt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.aidandevelops.tetherline.core.PlainRule.Link;

class LinkRuleTest {
	private final TetherSet set = new TetherSet();

	/** Pairs of ids. */
	private void assertLinks(int... pairs) {
		Set<Link> expected = new TreeSet<>();
		for (int i = 0; i < pairs.length; i += 2) {
			expected.add(new Link(pairs[i], pairs[i + 1]));
		}
		assertEquals(expected, PlainRule.linksOf(set));
	}

	private static LinkChanges changes(IntList removed, IntList added) {
		return new LinkChanges(removed, added);
	}

	// Shapes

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

	@ParameterizedTest
	@ValueSource(ints = {2, 3, 4})
	void aStraightRunIsALine(int apart) {
		for (int i = 0; i < 12; i++) {
			pole(set, i * apart, 0);
		}
		assertLinks(0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11);
	}

	@Test
	void twoTrailsSideBySideAreALadder() {
		for (int i = 0; i < 6; i++) {
			pole(set, 60 - i * 12, 0);
		}
		for (int i = 0; i < 6; i++) {
			pole(set, i * 12, 10);
		}
		assertLinks(0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 0, 11, 1, 10, 2, 9, 3, 8, 4, 7, 5, 6);
	}

	@Test
	void aGridHasNoDiagonals() {
		for (int i = 0; i < 16; i++) {
			pole(set, i % 4 * 7, i / 4 * 7);
		}
		assertEquals(24, set.linkCount());
		assertTrue(PlainRule.linksOf(set).stream().allMatch(link -> set.length(link.lower(), link.higher()) == 7));
	}

	/** The pole at the corner is between the two for everyone but one of them. */
	@Test
	void aWitnessBehindAWallDoesNotCount() {
		SightTest wall = (ax, ay, az, bx, by, bz) -> !(Math.min(ax, bx) == 0.5 && Math.max(ax, bx) == 5.5);
		int[][] poles = {{0, 0}, {8, 0}, {5, 3}};
		TetherSet clear = new TetherSet();
		for (int[] at : poles) {
			set.place(PolePosition.onFloor(at[0], 0, at[1]), false, TetherRules.DEFAULT, wall);
			pole(clear, at[0], at[1]);
		}
		assertLinks(0, 1, 1, 2);
		assertEquals(Set.of(new Link(0, 2), new Link(1, 2)), PlainRule.linksOf(clear));
	}

	/** All three sides the same: one must go. Then a cube full of such triangles and of isosceles ones. */
	@Test
	void thereIsNeverATriangle() {
		for (int[] at : new int[][] {{0, 0, 0}, {4, 4, 0}, {4, 0, 4}}) {
			place(set, at[0], at[1], at[2], false, TetherRules.DEFAULT);
		}
		assertLinks(0, 1, 0, 2);
		TetherRules rules = new TetherRules(8, 1, 8);
		List<int[]> cube = new ArrayList<>();
		for (int i = 0; i < 125; i++) {
			// Every other corner of a grid, whose neighbours are at the corners of tetrahedra.
			if ((i % 5 + i / 5 % 5 + i / 25) % 2 == 0) {
				cube.add(new int[] {i % 5 * 4, i / 5 % 5 * 4, i / 25 * 4});
			}
		}
		for (int seed = 0; seed < 5; seed++) {
			Collections.shuffle(cube, new Random(seed));
			TetherSet crowded = new TetherSet();
			cube.forEach(at -> place(crowded, at[0], at[1], at[2], false, rules));
			assertFalse(PlainRule.hasTriangle(crowded));
			assertEquals(PlainRule.links(crowded, rules, CLEAR), PlainRule.linksOf(crowded));
			assertEquals(1, PlainRule.parts(crowded, PlainRule.linksOf(crowded)));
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

	// Against the reference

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

	/** On any mount, or in a grid on the floor, where many are equally far apart. */
	private static PolePosition anyPlace(Random random, int size, boolean grid) {
		PolePosition any = anyPosition(random, size);
		return grid ? PolePosition.onFloor(any.blockX() / 4 * 4, any.ySixteenths() / 256 * 64, any.blockZ() / 4 * 4)
				: new PolePosition(any.blockX(), any.ySixteenths() / 8, any.blockZ(), any.mount(), any.inset());
	}

	/** Under both bounds of {@link LinkRule}. Placed one at a time with some removed on the way, and then relinked from the first rule's links. */
	@ParameterizedTest
	@ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
	void linksAreAlwaysThoseOfTheRule(long seed) {
		Random random = new Random(seed);
		int links = 0;
		int changed = 0;
		for (int world = 0; world < 25; world++) {
			boolean grid = world % 2 == 0;
			TetherRules rules = new TetherRules(6 + random.nextInt(11), 1, 8);
			SightTest sight = world % 5 == 0 ? CLEAR : walls(random, 60);
			int[] rays = {0};
			SightTest counting = (ax, ay, az, bx, by, bz) -> {
				rays[0]++;
				return sight.clear(ax, ay, az, bx, by, bz);
			};
			TetherSet field = new TetherSet();
			for (int i = 0; i < 130; i++) {
				rays[0] = 0;
				field.place(anyPlace(random, 60, grid), false, rules, counting);
				assertTrue(rays[0] < LinkRule.MAX_RAYS);
				if (i % 10 == 9) {
					assertEquals(PlainRule.links(field, rules, sight), PlainRule.linksOf(field));
				}
				if (random.nextInt(6) == 0) {
					assertTrue(PlainRule.mostInReach(field, rules) < 48);
					rays[0] = 0;
					field.remove(random.nextInt(field.nextId()), rules, counting);
					assertTrue(rays[0] < LinkRule.MAX_RAYS);
					assertEquals(PlainRule.links(field, rules, sight), PlainRule.linksOf(field));
				}
			}
			assertTrue(PlainRule.mostInReach(field, rules) < 48);
			assertFalse(PlainRule.hasTriangle(field));
			links += field.linkCount();
			// What could be connected is.
			assertEquals(PlainRule.parts(field, PlainRule.possible(field, rules, sight)),
					PlainRule.parts(field, PlainRule.linksOf(field)));

			TetherSet old = PlainRule.linkedToFourNearest(field, rules, sight);
			changed += old.relink(0, 0, 0, 1000, rules, sight).removedCount();
			assertEquals(PlainRule.linksOf(field), PlainRule.linksOf(old));
			assertEquals(LinkChanges.NONE, old.relink(0, 0, 0, 1000, rules, sight));

			// With a shorter distance the long ones go.
			TetherRules shorter = new TetherRules(5, 1, 8);
			old.relink(0, 0, 0, 1000, shorter, sight);
			assertEquals(PlainRule.links(old, shorter, sight), PlainRule.linksOf(old));
		}
		assertTrue(links > 1000 && changed > 1000, links + " links, " + changed + " changed");
	}

	/** Also in grids, full of triangles with equal sides, and where a line is clear in one direction only. */
	@Test
	void theOrderOfPlacingDoesNotMatter() {
		Random random = new Random(12);
		for (int world = 0; world < 90; world++) {
			boolean grid = world % 2 == 0;
			SightTest walls = walls(random, 50);
			SightTest sight = world % 3 != 0 ? walls : (ax, ay, az, bx, by, bz) -> walls.clear(ax, ay, az, bx, by, bz)
					&& (ax + 2 * az - bx - 2 * bz) % 3 != 1;
			// Each once, as two poles never stand at the same place.
			Set<PolePosition> distinct = new LinkedHashSet<>();
			while (distinct.size() < 80) {
				distinct.add(anyPlace(random, 50, grid));
			}
			List<PolePosition> places = new ArrayList<>(distinct);
			// However near, so that all are placed whatever the order.
			TetherRules rules = new TetherRules(16, 0, 8);
			Set<Set<PolePosition>> first = linkedPlaces(places, rules, sight);
			for (int order = 0; order < 4; order++) {
				Collections.shuffle(places, random);
				assertEquals(first, linkedPlaces(places, rules, sight));
			}
		}
	}

	/** Two sides of a triangle equally long and the longest, all three so, and a pole in the middle of two others. */
	@Test
	void threePolesAreLinkedTheSameInEachOrder() {
		assertLinksInEachOrder(at(0, 0, 0), at(6, 0, 1), at(6, 0, -1));
		assertLinksInEachOrder(at(1, 0, 6), at(0, 0, 0), at(-1, 0, 6));
		assertLinksInEachOrder(at(0, 0, 0), at(4, 0, 4), at(4, 4, 0));
		Set<PolePosition> middle = Set.of(at(0, 0, 0), at(5, 0, 0));
		assertTrue(assertLinksInEachOrder(at(0, 0, 0), at(5, 0, 0), at(10, 0, 0)).contains(middle));
		assertFalse(assertLinksInEachOrder(at(0, 0, 0), at(5, 0, 0), at(10, 0, 0)).contains(Set.of(at(0, 0, 0), at(10, 0, 0))));
	}

	private static PolePosition at(int x, int y, int z) {
		return PolePosition.onFloor(x, y * 16, z);
	}

	private static Set<Set<PolePosition>> assertLinksInEachOrder(PolePosition a, PolePosition b, PolePosition c) {
		Set<Set<PolePosition>> links = linkedPlaces(List.of(a, b, c), TetherRules.DEFAULT, CLEAR);
		assertEquals(2, links.size());
		for (List<PolePosition> order : List.of(List.of(a, c, b), List.of(b, a, c), List.of(b, c, a), List.of(c, a, b),
				List.of(c, b, a))) {
			assertEquals(links, linkedPlaces(order, TetherRules.DEFAULT, CLEAR));
		}
		return links;
	}

	private static Set<Set<PolePosition>> linkedPlaces(List<PolePosition> places, TetherRules rules, SightTest sight) {
		TetherSet field = new TetherSet();
		int[] rays = {0};
		for (PolePosition position : places) {
			rays[0] = 0;
			field.place(position, false, rules, (ax, ay, az, bx, by, bz) -> {
				rays[0]++;
				return sight.clear(ax, ay, az, bx, by, bz);
			});
			assertTrue(rays[0] < LinkRule.MAX_RAYS);
		}
		assertTrue(PlainRule.mostInReach(field, rules) < 48);
		Set<Set<PolePosition>> linked = new HashSet<>();
		for (Link link : PlainRule.linksOf(field)) {
			linked.add(Set.of(field.position(link.lower()), field.position(link.higher())));
		}
		return linked;
	}

	// Clearing

	@Test
	void clearingAPoleBetweenTwoLinksThem() {
		pole(set, 0, 0);
		pole(set, 7, 0);
		pole(set, 14, 0);
		assertEquals(0, set.clear(7.5, 50, 0.5, 3, TetherRules.DEFAULT, CLEAR));
		assertLinks(0, 1, 1, 2);
		assertEquals(1, set.clear(7.5, 0, 0.5, 3, TetherRules.DEFAULT, CLEAR));
		assertLinks(0, 2);
	}

	/** One with a side branch that comes near it again, so that there are other ways round the gap. */
	@Test
	void aTrailCutInTheMiddleIsLinkedAsIfTheOthersHadNeverStood() {
		SightTest wall = wallAt(95);
		for (int i = 0; i < 30; i++) {
			set.place(PolePosition.onFloor(i * 6, 0, i % 3), false, TetherRules.DEFAULT, wall);
		}
		for (int i = 0; i < 12; i++) {
			set.place(PolePosition.onFloor(60 + i * 5, 0, 8 + i % 2), false, TetherRules.DEFAULT, wall);
		}
		int before = set.poleCount();
		int cleared = set.clear(90, 0, 0, 5, TetherRules.DEFAULT, wall);
		assertTrue(cleared > 0);
		assertEquals(before - cleared, set.poleCount());
		assertEquals(PlainRule.links(set, TetherRules.DEFAULT, wall), PlainRule.linksOf(set));
	}

	/** On all mounts and among walls; and it asks for sight no more often than relinking the same region does. */
	@Test
	void clearingLeavesTheLinksOfTheRule() {
		Random random = new Random(14);
		int cleared = 0;
		int linked = 0;
		for (int world = 0; world < 60; world++) {
			SightTest walls = world % 5 == 0 ? CLEAR : walls(random, 60);
			boolean grid = world % 2 == 0;
			TetherSet field = new TetherSet();
			// Made the same way, because the order in which links came decides which ray is asked for first.
			TetherSet other = new TetherSet();
			for (int i = 0; i < 130; i++) {
				PolePosition position = anyPlace(random, 60, grid);
				field.place(position, false, TetherRules.DEFAULT, walls);
				other.place(position, false, TetherRules.DEFAULT, walls);
			}
			double radius = 2 + random.nextInt(14);
			IntList inside = other.nearestPoles(0, 0, 0, radius, Integer.MAX_VALUE);
			inside.forEach((int id) -> other.remove(id));
			int[] rays = {0};
			SightTest counting = (ax, ay, az, bx, by, bz) -> {
				rays[0]++;
				return walls.clear(ax, ay, az, bx, by, bz);
			};
			// Farther by twice the height of a head, for poles on walls and ceilings.
			linked += other.relink(0, 0, 0, radius + 16 + 2 * PolePosition.HEAD_HEIGHT, TetherRules.DEFAULT, counting).addedCount();
			int allowed = rays[0];
			rays[0] = 0;
			assertEquals(inside.size(), field.clear(0, 0, 0, radius, TetherRules.DEFAULT, counting));
			assertTrue(rays[0] <= allowed, rays[0] + " rays instead of " + allowed);
			assertEquals(PlainRule.links(field, TetherRules.DEFAULT, walls), PlainRule.linksOf(field));
			cleared += inside.size();
		}
		assertTrue(cleared > 100 && linked > 100, cleared + " cleared, " + linked + " linked");
	}

	/** Links of the first rule show where a decision was made and where not. */
	@Test
	void clearingRelinksOnlyWithinTheLinkDistanceAround() {
		Random random = new Random(6);
		TetherSet field = new TetherSet();
		for (int i = 0; i < 300; i++) {
			field.place(anyPlace(random, 90, true), false, TetherRules.DEFAULT, CLEAR);
		}
		TetherSet old = PlainRule.linkedToFourNearest(field, TetherRules.DEFAULT, CLEAR);
		Set<Link> before = PlainRule.linksOf(old);
		IntList gone = old.nearestPoles(0, 0, 0, 8, 1000);
		IntList around = old.nearestPoles(0, 0, 0, 8 + 16, 1000);
		old.clear(0, 0, 0, 8, TetherRules.DEFAULT, CLEAR);
		Set<Link> after = PlainRule.linksOf(old);
		Set<Link> rule = PlainRule.links(old, TetherRules.DEFAULT, CLEAR);
		int outside = 0;
		for (Link link : PlainRule.possible(field, TetherRules.DEFAULT, CLEAR)) {
			if (gone.contains(link.lower()) || gone.contains(link.higher())) {
				assertFalse(after.contains(link));
				continue;
			}
			boolean touched = around.contains(link.lower()) || around.contains(link.higher());
			assertEquals((touched ? rule : before).contains(link), after.contains(link));
			outside += !touched && before.contains(link) != rule.contains(link) ? 1 : 0;
		}
		assertTrue(outside > 0);
	}

	@Test
	void clearingLeavesLinksWhereNothingIsKnown() {
		SightTest nothingKnown = new SightTest() {
			@Override
			public boolean clear(double ax, double ay, double az, double bx, double by, double bz) {
				throw new AssertionError();
			}

			@Override
			public boolean isKnown(double x, double z) {
				return false;
			}
		};
		pole(set, 0, 0);
		pole(set, 7, 0);
		pole(set, 14, 0);
		pole(set, 21, 0);
		assertEquals(1, set.clear(7.5, 0, 0.5, 3, TetherRules.DEFAULT, nothingKnown));
		assertLinks(2, 3);
	}

	// Radius, and places where nothing is known

	@Test
	void relinkingTouchesOnlyLinksWithAnEndWithinTheRadius() {
		Random random = new Random(5);
		TetherSet field = new TetherSet();
		for (int i = 0; i < 100; i++) {
			field.place(anyPlace(random, 50, false), false, TetherRules.DEFAULT, CLEAR);
		}
		TetherSet old = PlainRule.linkedToFourNearest(field, TetherRules.DEFAULT, CLEAR);
		Set<Link> before = PlainRule.linksOf(old);
		IntList inside = old.nearestPoles(0, 0, 0, 12, 100);
		old.relink(0, 0, 0, 12, TetherRules.DEFAULT, CLEAR);
		Set<Link> rule = PlainRule.linksOf(field);
		Set<Link> after = PlainRule.linksOf(old);
		int outside = 0;
		for (Link link : PlainRule.possible(field, TetherRules.DEFAULT, CLEAR)) {
			boolean touched = inside.contains(link.lower()) || inside.contains(link.higher());
			assertEquals((touched ? rule : before).contains(link), after.contains(link));
			outside += !touched && before.contains(link) != rule.contains(link) ? 1 : 0;
		}
		assertTrue(outside > 0);
	}

	/** They are where the game knows nothing about the blocks. */
	@Test
	void polesWhereNothingIsKnownKeepTheirLinksAndAreNoWitnesses() {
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
		set.add(0, PolePosition.onFloor(0, 0, 0), false, null, IntList.of());
		set.add(1, PolePosition.onFloor(3, 0, 0), false, null, IntList.of(0));
		set.add(2, PolePosition.onFloor(5, 0, 6), false, null, IntList.of(0, 1));
		// Between 1 and 2, but beyond what is known.
		set.add(3, PolePosition.onFloor(6, 0, 3), false, null, IntList.of(0, 1, 2));
		LinkChanges changes = set.relink(0, 0, 0, 100, TetherRules.DEFAULT, halfKnown);
		assertEquals(changes(IntList.of(0, 2), IntList.of()), changes);
		assertLinks(0, 1, 1, 2, 0, 3, 1, 3, 2, 3);
		assertEquals(LinkChanges.NONE, set.remove(1, TetherRules.DEFAULT, new SightTest() {
			@Override
			public boolean clear(double ax, double ay, double az, double bx, double by, double bz) {
				throw new AssertionError();
			}

			@Override
			public boolean isKnown(double x, double z) {
				return x < 1;
			}
		}));
	}

	// Rays

	/** Never for two poles that are linked, and never twice within a change. */
	@Test
	void sightIsAskedForOnceAtMostAndNotAlongLinks() {
		Random random = new Random(8);
		for (int world = 0; world < 10; world++) {
			SightTest walls = walls(random, 40);
			TetherSet field = new TetherSet();
			Set<Set<List<Double>>> known = new HashSet<>();
			SightTest asking = (ax, ay, az, bx, by, bz) -> {
				assertTrue(known.add(Set.of(List.of(ax, ay, az), List.of(bx, by, bz))));
				return walls.clear(ax, ay, az, bx, by, bz);
			};
			for (int i = 0; i < 150; i++) {
				known.clear();
				for (Link link : PlainRule.linksOf(field)) {
					known.add(Set.of(head(field.position(link.lower())), head(field.position(link.higher()))));
				}
				if (i % 50 == 49) {
					field.relink(0, 0, 0, 20, TetherRules.of(12), asking);
				} else if (random.nextInt(4) == 0 && field.nextId() > 0) {
					field.remove(random.nextInt(field.nextId()), TetherRules.DEFAULT, asking);
				} else {
					field.place(anyPlace(random, 40, false), false, TetherRules.DEFAULT, asking);
				}
			}
		}
	}

	private static List<Double> head(PolePosition position) {
		return List.of(position.headX(), position.headY(), position.headZ());
	}

	/** One for each link that a pole gets, and one for each other pole in reach, to a witness or from it. */
	@Test
	void aPoleBesideASettledLineCostsFewRays() {
		for (int x = 0; x <= 64; x += 8) {
			pole(set, x, 0);
		}
		int[] rays = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			rays[0]++;
			return true;
		};
		// In reach: those at 24, 32 and 40, linked to the one at 32 only.
		Placement.Placed beside = assertInstanceOf(Placement.Placed.class,
				set.place(PolePosition.onFloor(32, 0, 10), false, TetherRules.DEFAULT, counting));
		assertEquals(IntList.of(4), beside.linkedTo());
		assertEquals(LinkChanges.NONE, beside.others());
		// The others are left out for the one at 32, which is linked to them and was seen already.
		assertEquals(1, rays[0]);
		// At the end of the line, with the last two in reach.
		assertEquals(IntList.of(8), ((Placement.Placed) set.place(PolePosition.onFloor(72, 0, 0), false, TetherRules.DEFAULT,
				counting)).linkedTo());
		assertEquals(2, rays[0]);
	}

	// Limits

	/** 196 poles 2 apart, of which most are in reach of each other. What a removal leaves undone, relinking does. */
	@Test
	void inACrowdNoChangeAsksForSightTooOften() {
		TetherSet crowd = new TetherSet();
		int[] rays = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			rays[0]++;
			return true;
		};
		for (int i = 0; i < 196; i++) {
			rays[0] = 0;
			crowd.place(PolePosition.onFloor(i % 14 * 2, 0, i / 14 * 2), false, TetherRules.DEFAULT, counting);
			assertTrue(rays[0] <= LinkRule.MAX_RAYS);
		}
		int most = 0;
		for (int id = 0; id < 196; id += 5) {
			rays[0] = 0;
			crowd.remove(id, TetherRules.DEFAULT, counting);
			assertTrue(rays[0] <= LinkRule.MAX_RAYS);
			most = Math.max(most, rays[0]);
		}
		assertEquals(LinkRule.MAX_RAYS, most);
		assertFalse(PlainRule.hasTriangle(crowd));
		crowd.relink(0, 0, 0, 1000, TetherRules.DEFAULT, CLEAR);
		assertEquals(PlainRule.links(crowd, TetherRules.DEFAULT, CLEAR), PlainRule.linksOf(crowd));
	}

	/** In sight of the last pole only, so nothing but the limit stands against a link of each with it. */
	@Test
	void aPoleGetsNoMoreLinksToLowerIdsThanTheFileCanCount() {
		SightTest onlyToHub = (ax, ay, az, bx, by, bz) -> ay > 5 || by > 5;
		for (int i = 0; i < 225; i++) {
			set.place(PolePosition.onFloor(i % 15, 0, i / 15), false, TetherRules.DEFAULT, onlyToHub);
		}
		set.place(PolePosition.onFloor(7, 5 * 16, 7), false, TetherRules.DEFAULT, onlyToHub);
		set.relink(7, 5, 7, 1, TetherRules.DEFAULT, onlyToHub);
		assertEquals(127, set.linkCount());
		assertEquals(LinkChanges.NONE, set.relink(7, 5, 7, 1, TetherRules.DEFAULT, onlyToHub));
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

	// What others decided, and who listens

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
				set.relink(0, 0, 0, 30, TetherRules.of(8 + random.nextInt(9)), CLEAR);
			}
			assertEquals(PlainRule.linksOf(set), heard);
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
}
