package com.aidandevelops.tetherline.core;

import static com.aidandevelops.tetherline.core.ConnectionProbe.State.BLOCKED;
import static com.aidandevelops.tetherline.core.ConnectionProbe.State.CONNECTED;
import static com.aidandevelops.tetherline.core.TestSets.CLEAR;
import static com.aidandevelops.tetherline.core.TestSets.NO_SIGHT;
import static com.aidandevelops.tetherline.core.TestSets.pole;
import static com.aidandevelops.tetherline.core.TestSets.wallAt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class ConnectionProbeTest {
	/** A new pole is linked to the nearest so many at most. */
	private static final int MOST_LINKS = 48;

	private final TetherSet set = new TetherSet();

	private ConnectionProbe probe(SightTest sight) {
		return set.probe(PolePosition.onFloor(0, 0, 0), TetherRules.DEFAULT, sight);
	}

	private ConnectionProbe probe(SightTest sight, int sightTests) {
		return set.probe(PolePosition.onFloor(0, 0, 0), new TetherRules(16, 1, sightTests), sight);
	}

	@Test
	void connectsToTheNearestPoleInSight() {
		int near = pole(set, 5, 0);
		int far = pole(set, -9, 0);
		assertEquals(new ConnectionProbe(CONNECTED, near, 5), probe(CLEAR));
		assertEquals(new ConnectionProbe(CONNECTED, far, 9), probe(wallAt(3)));
	}

	@Test
	void isBlockedWhenNothingInRangeIsInSight() {
		pole(set, -9, 0);
		int near = pole(set, 5, 0);
		assertEquals(new ConnectionProbe(BLOCKED, near, 5), probe(NO_SIGHT));
	}

	@Test
	void findsNothingOutOfRange() {
		assertEquals(ConnectionProbe.NONE, probe(CLEAR));
		pole(set, 17, 0);
		assertEquals(ConnectionProbe.NONE, probe(CLEAR));
		int atTheLimit = pole(set, 16, 2);
		set.remove(atTheLimit);
		atTheLimit = pole(set, 0, 16);
		assertEquals(new ConnectionProbe(CONNECTED, atTheLimit, 16), probe(CLEAR));
	}

	@Test
	void stopsAtTheAllowedNumberOfSightTests() {
		for (int x = 2; x <= 14; x += 2) {
			pole(set, x, 0);
		}
		int visible = pole(set, -15, 0);
		int[] rays = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			rays[0]++;
			return wallAt(1).clear(ax, ay, az, bx, by, bz);
		};
		assertEquals(BLOCKED, probe(counting, 7).state());
		assertEquals(7, rays[0]);
		assertEquals(new ConnectionProbe(CONNECTED, visible, 15), probe(counting, 8));
		assertEquals(15, rays[0]);
	}

	/** A wall over the plane at this x, with one opening in z. */
	private static SightTest wallWithOpening(double wallX, double openFrom, double openTo) {
		return (ax, ay, az, bx, by, bz) -> {
			if (ax < wallX == bx < wallX) {
				return true;
			}
			double crossingZ = az + (bz - az) * (wallX - ax) / (bx - ax);
			return crossingZ > openFrom && crossingZ < openTo;
		};
	}

	/**
	 * What the spool promises: connected means that a pole placed now will link, and to which pole first. Not connected
	 * means that it will not, unless the first pole in sight comes after those that were tested.
	 */
	@Test
	void agreesWithPlacing() {
		Random random = new Random(21);
		int connected = 0;
		int blocked = 0;
		int none = 0;
		int cutShort = 0;
		for (int world = 0; world < 300; world++) {
			TetherSet randomSet = new TetherSet();
			TetherRules rules = new TetherRules(4 + random.nextInt(13), 1, 1 + random.nextInt(10));
			SightTest first = wallWithOpening(random.nextInt(40), random.nextInt(40), random.nextInt(40));
			SightTest second = wallWithOpening(random.nextInt(40), random.nextInt(40), random.nextInt(40));
			SightTest sight = (ax, ay, az, bx, by, bz) ->
					first.clear(ax, ay, az, bx, by, bz) && second.clear(ax, ay, az, bx, by, bz);
			for (int i = 0; i < 100; i++) {
				int x = random.nextInt(40);
				int y = random.nextInt(64);
				int z = random.nextInt(40);
				int[] tests = {0};
				ConnectionProbe probe = randomSet.probe(PolePosition.onFloor(x, y, z), rules, (ax, ay, az, bx, by, bz) -> {
					tests[0]++;
					return sight.clear(ax, ay, az, bx, by, bz);
				});
				assertTrue(tests[0] <= rules.sightTests());
				TetherRules everyTest = new TetherRules(rules.linkDistance(), 1, MOST_LINKS);
				boolean links = randomSet.probe(PolePosition.onFloor(x, y, z), everyTest, sight).state() == CONNECTED;
				if (probe.state() == BLOCKED && links) {
					cutShort++;
				}
				if (!(randomSet.place(PolePosition.onFloor(x, y, z), false, rules, sight) instanceof Placement.Placed placed)) {
					continue;
				}
				assertEquals(links, !placed.linkedTo().isEmpty());
				switch (probe.state()) {
					case CONNECTED -> {
						connected++;
						int linked = placed.linkedTo().getInt(0);
						if (tests[0] < rules.sightTests()) {
							assertEquals(linked, probe.poleId());
						}
						// With no test left, it can be another that is as near.
						assertEquals(randomSet.length(placed.id(), linked), randomSet.length(placed.id(), probe.poleId()));
					}
					case BLOCKED -> blocked++;
					case NONE -> none++;
				}
			}
		}
		// All cases came up, including those where only the limit on sight tests stood in the way.
		assertTrue(Math.min(connected, Math.min(blocked, none)) > 100, connected + " " + blocked + " " + none);
		assertTrue(cutShort > 100, "cut short: " + cutShort);
	}
}
