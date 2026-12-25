package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class PoleLightTest {
	private final TetherSet set = new TetherSet();
	private final TetherCrumbsConfig config = new TetherCrumbsConfig();

	private void place(int x, int z, boolean anchor) {
		set.place(PolePosition.onFloor(x, 64 * 16, z), anchor, TetherRules.DEFAULT, TestSets.CLEAR);
	}

	private List<PoleLight> around(double x, double z) {
		return PoleLight.around(set, x, 64, z, config);
	}

	@Test
	void polesAndAnchorsHaveTheirOwnBrightness() {
		place(0, 0, true);
		place(10, 0, false);
		config.poleBrightness = 5;
		config.anchorBrightness = 14;
		assertEquals(List.of(new PoleLight(0, PolePosition.onFloor(0, 1024, 0), 14),
				new PoleLight(1, PolePosition.onFloor(10, 1024, 0), 5)), around(0.5, 0.5));
	}

	@Test
	void onlyPolesInRangeAreLit() {
		place(0, 0, false);
		place(48, 0, false);
		place(49, 0, false);
		assertEquals(2, around(0.5, 0.5).size());
		assertEquals(List.of(), around(1000, 0));
	}

	@Test
	void onlyTheNearestPolesOfManyAreLit() {
		for (int x = -10; x < 10; x++) {
			for (int z = -10; z < 10; z++) {
				place(x * 2, z * 2, false);
			}
		}
		List<PoleLight> lights = around(0.5, 0.5);
		assertEquals(PoleLight.MAX_LIGHTS, lights.size());
		// A circle of 64 poles, 2 blocks apart, has a radius of 9 blocks.
		assertTrue(lights.stream().allMatch(light -> Math.hypot(light.position().blockX(),
				light.position().blockZ()) < 10));
	}

	@Test
	void switchedOffNothingIsLit() {
		place(0, 0, true);
		config.polesCastLight = false;
		assertEquals(List.of(), around(0.5, 0.5));
	}
}
