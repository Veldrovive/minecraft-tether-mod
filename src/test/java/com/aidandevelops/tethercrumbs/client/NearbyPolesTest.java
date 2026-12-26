package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherCell;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class NearbyPolesTest {
	private final TetherSet set = new TetherSet();
	private final NearbyPoles nearby = new NearbyPoles();

	private int place(int x, int y, int z) {
		int id = set.nextId();
		set.place(PolePosition.onFloor(x, y * 16, z), false, TetherRules.DEFAULT, TestSets.CLEAR);
		return id;
	}

	@Test
	void nothingIsNearInAnEmptySet() {
		assertFalse(nearby.around(set, 0, 64, 0, 16));
	}

	@Test
	void changesAreNoticedAtOnce() {
		assertFalse(nearby.around(set, 0, 64, 0, 16));
		int pole = place(20, 64, 0);
		assertTrue(nearby.around(set, 0, 64, 0, 16));
		assertFalse(nearby.around(set, 1000, 64, 0, 16));
		assertTrue(nearby.around(set, 0, 64, 0, 16));
		set.remove(pole);
		assertFalse(nearby.around(set, 0, 64, 0, 16));
		place(20, 64, 0);
		assertTrue(nearby.around(set, 0, 64, 0, 16));
		assertFalse(nearby.around(new TetherSet(), 0, 64, 0, 16));
	}

	/** Whatever has to do with a pole must not be kept from it. */
	@Test
	void everyPoleThatLightsOrLinksCounts() {
		Random random = new Random(1);
		for (double linkDistance : new double[] {8, 16, 48, 128}) {
			double reach = Math.max(TetherLight.RANGE, linkDistance + 2);
			for (int i = 0; i < 300; i++) {
				TetherSet one = new TetherSet();
				one.place(PolePosition.onFloor(random.nextInt(-200, 200), random.nextInt(-60, 300) * 16, random.nextInt(-200, 200)),
						false, TetherRules.DEFAULT, TestSets.CLEAR);
				PolePosition pole = one.position(0);
				double angle = random.nextDouble() * 2 * Math.PI;
				double tilt = random.nextDouble() * Math.PI - Math.PI / 2;
				double far = random.nextDouble() * reach;
				assertTrue(nearby.around(one, pole.baseX() + far * Math.cos(angle) * Math.cos(tilt),
						pole.baseY() + far * Math.sin(tilt), pole.baseZ() + far * Math.sin(angle) * Math.cos(tilt), linkDistance));
			}
		}
	}

	@Test
	void bothWaysOfLookingAgree() {
		Random random = new Random(2);
		for (int i = 0; i < 400; i++) {
			place(random.nextInt(-400, 400), random.nextInt(-60, 300), random.nextInt(-400, 400));
		}
		for (int i = 0; i < 300; i++) {
			long cell = TetherCell.key(random.nextInt(-15, 15), random.nextInt(-3, 11), random.nextInt(-15, 15));
			int range = random.nextInt(5);
			boolean[] expected = {false};
			for (int x = -range; x <= range; x++) {
				for (int y = -range; y <= range; y++) {
					for (int z = -range; z <= range; z++) {
						expected[0] |= set.hasPoles(TetherCell.key(TetherCell.x(cell) + x, TetherCell.y(cell) + y,
								TetherCell.z(cell) + z));
					}
				}
			}
			assertEquals(expected[0], set.hasPolesAround(cell, range));
		}
	}
}
