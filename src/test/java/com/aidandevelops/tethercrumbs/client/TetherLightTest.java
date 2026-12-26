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

class TetherLightTest {
	private static final double HEAD = 64 + PolePosition.HEAD_HEIGHT;

	private final TetherSet set = new TetherSet();
	private final TetherCrumbsConfig config = new TetherCrumbsConfig();

	private void place(int x, int z, boolean anchor) {
		set.place(PolePosition.onFloor(x, 64 * 16, z), anchor, TetherRules.DEFAULT, TestSets.CLEAR);
	}

	private List<TetherLight> around(double x, double z) {
		return TetherLight.around(set, x, 64, z, config);
	}

	@Test
	void polesAndAnchorsHaveTheirOwnBrightness() {
		place(0, 0, true);
		place(10, 0, false);
		config.poleBrightness = 5;
		config.anchorBrightness = 14;
		assertEquals(List.of(new TetherLight(TetherLight.Source.of(0), 0.5, HEAD, 0.5, 14),
				new TetherLight(TetherLight.Source.of(1), 10.5, HEAD, 0.5, 5)), around(0.5, 0.5));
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
		List<TetherLight> lights = around(0.5, 0.5);
		assertEquals(TetherLight.MAX_LIGHTS, lights.size());
		// A circle of 64 poles, 2 blocks apart, has a radius of 9 blocks.
		assertTrue(lights.stream().allMatch(light -> Math.hypot(light.x() - 0.5, light.z() - 0.5) < 10));
	}

	@Test
	void switchedOffNothingIsLit() {
		place(0, 0, true);
		config.polesCastLight = false;
		assertEquals(List.of(), around(0.5, 0.5));
	}

	@Test
	void aLineHasALightAtMostEveryEightBlocks() {
		assertEquals(0, TetherLight.countOnLine(0));
		assertEquals(0, TetherLight.countOnLine(8));
		assertEquals(1, TetherLight.countOnLine(8.01));
		assertEquals(1, TetherLight.countOnLine(16));
		assertEquals(2, TetherLight.countOnLine(16.01));
		assertEquals(2, TetherLight.countOnLine(24));
		assertEquals(5, TetherLight.countOnLine(48));
	}

	@Test
	void theLightsOfALineAreAtEqualDistancesBetweenTheHeads() {
		TetherRules far = TetherRules.of(48);
		set.place(PolePosition.onFloor(0, 1024, 0), false, far, TestSets.CLEAR);
		set.place(PolePosition.onFloor(24, 1024, 0), false, far, TestSets.CLEAR);
		config.linesCastLight = true;
		config.polesCastLight = false;
		config.lineBrightness = 7;
		assertEquals(List.of(onLine(0, 1, 0, 8.5, 7), onLine(0, 1, 1, 16.5, 7)), around(0.5, 0.5));
		// From the other end the same lights, the other way round.
		assertEquals(List.of(onLine(0, 1, 1, 16.5, 7), onLine(0, 1, 0, 8.5, 7)), around(24.5, 0.5));
	}

	private static TetherLight onLine(int lowerId, int higherId, int index, double x, int brightness) {
		return new TetherLight(new TetherLight.Source(lowerId, higherId, index), x, HEAD, 0.5, brightness);
	}

	@Test
	void linesGiveNoLightUnlessSwitchedOn() {
		place(0, 0, false);
		place(16, 0, false);
		assertEquals(2, around(0.5, 0.5).size());
		config.linesCastLight = true;
		assertEquals(3, around(0.5, 0.5).size());
	}

	/** Also of a line to a pole that is out of range itself. */
	@Test
	void onlyLightsOfLinesInRangeCount() {
		place(40, 0, false);
		place(52, 0, false);
		config.linesCastLight = true;
		assertEquals(2, around(0.5, 0.5).size());
		assertEquals(1, around(-4.5, 0.5).size());
	}

	@Test
	void atTheSameDistanceAPoleComesBeforeALine() {
		place(0, 0, false);
		place(16, 0, false);
		// As far from the player as the light in the middle of the line, and linked to nothing.
		set.place(PolePosition.onFloor(8, 1024, 40), false, TetherRules.DEFAULT, TestSets.NO_SIGHT);
		config.linesCastLight = true;
		List<TetherLight> lights = around(8.5, 20.5);
		assertEquals(4, lights.size());
		assertEquals(TetherLight.Source.of(2), lights.get(0).source());
		assertEquals(new TetherLight.Source(0, 1, 0), lights.get(1).source());
	}

	@Test
	void polesAndLinesShareTheMostThereCanBe() {
		for (int x = -45; x <= 45; x += 9) {
			for (int z = -45; z <= 45; z += 9) {
				place(x, z, false);
			}
		}
		config.linesCastLight = true;
		List<TetherLight> lights = around(0.5, 0.5);
		assertEquals(TetherLight.MAX_LIGHTS, lights.size());
		assertTrue(lights.stream().anyMatch(light -> light.source().isOnLine()));
		assertTrue(lights.stream().anyMatch(light -> !light.source().isOnLine()));
		assertEquals(lights.size(), lights.stream().map(TetherLight::source).distinct().count());
	}
}
