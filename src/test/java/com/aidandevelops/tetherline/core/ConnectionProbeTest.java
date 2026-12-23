package com.aidandevelops.tetherline.core;

import static com.aidandevelops.tetherline.core.ConnectionProbe.DEFAULT_RAY_BUDGET;
import static com.aidandevelops.tetherline.core.ConnectionProbe.State.BLOCKED;
import static com.aidandevelops.tetherline.core.ConnectionProbe.State.CONNECTED;
import static com.aidandevelops.tetherline.core.TestSets.CLEAR;
import static com.aidandevelops.tetherline.core.TestSets.NO_SIGHT;
import static com.aidandevelops.tetherline.core.TestSets.pole;
import static com.aidandevelops.tetherline.core.TestSets.wallAt;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ConnectionProbeTest {
	private final TetherSet set = new TetherSet();

	private ConnectionProbe probe(SightTest sight, int rayBudget) {
		return set.probe(0, 0, 0, TetherRules.DEFAULT, sight, rayBudget);
	}

	@Test
	void connectsToTheNearestPoleInSight() {
		int near = pole(set, 5, 0);
		int far = pole(set, -9, 0);
		assertEquals(new ConnectionProbe(CONNECTED, near, 5), probe(CLEAR, DEFAULT_RAY_BUDGET));
		assertEquals(new ConnectionProbe(CONNECTED, far, 9), probe(wallAt(3), DEFAULT_RAY_BUDGET));
	}

	@Test
	void isBlockedWhenNothingInRangeIsInSight() {
		pole(set, -9, 0);
		int near = pole(set, 5, 0);
		assertEquals(new ConnectionProbe(BLOCKED, near, 5), probe(NO_SIGHT, DEFAULT_RAY_BUDGET));
	}

	@Test
	void findsNothingOutOfRange() {
		assertEquals(ConnectionProbe.NONE, probe(CLEAR, DEFAULT_RAY_BUDGET));
		pole(set, 17, 0);
		assertEquals(ConnectionProbe.NONE, probe(CLEAR, DEFAULT_RAY_BUDGET));
		int atTheLimit = pole(set, 16, 2);
		set.remove(atTheLimit);
		atTheLimit = pole(set, 0, 16);
		assertEquals(new ConnectionProbe(CONNECTED, atTheLimit, 16), probe(CLEAR, DEFAULT_RAY_BUDGET));
	}

	@Test
	void stopsAtTheRayBudget() {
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
}
