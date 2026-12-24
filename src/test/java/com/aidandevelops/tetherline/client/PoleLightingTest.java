package com.aidandevelops.tetherline.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.PolePosition;
import com.aidandevelops.tetherline.core.TestSets;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;

class PoleLightingTest {
	private static final Vec3 HERE = new Vec3(0.5, 64, 0.5);
	private static final PoleLight ANCHOR = new PoleLight(PolePosition.onFloor(0, 1024, 0), 12);
	private static final PoleLight POLE = new PoleLight(PolePosition.onFloor(10, 1024, 0), 8);

	private final TetherlineConfig config = new TetherlineConfig();
	private final TetherSet set = anchorAndPole();
	private final PoleLighting lighting = new PoleLighting();
	private final List<PoleLight> added = new ArrayList<>();
	private final List<PoleLight> removed = new ArrayList<>();

	private static TetherSet anchorAndPole() {
		TetherSet set = new TetherSet();
		set.place(PolePosition.onFloor(0, 1024, 0), true, TetherRules.DEFAULT, TestSets.CLEAR);
		set.place(PolePosition.onFloor(10, 1024, 0), false, TetherRules.DEFAULT, TestSets.CLEAR);
		return set;
	}

	private void connect() {
		lighting.connect(new PoleLighting.LightEngine() {
			@Override
			public void add(PoleLight light) {
				added.add(light);
			}

			@Override
			public void remove(PoleLight light) {
				removed.add(light);
			}
		});
	}

	/** Ticks once, and checks what that alone made the engine do. */
	private void assertTick(Vec3 player, TetherSet tethers, List<PoleLight> expectedAdded,
			List<PoleLight> expectedRemoved) {
		added.clear();
		removed.clear();
		lighting.tick(player, tethers, config);
		assertEquals(expectedAdded, sorted(added));
		assertEquals(expectedRemoved, sorted(removed));
	}

	private static List<PoleLight> sorted(List<PoleLight> lights) {
		return lights.stream().sorted(Comparator.comparingInt((PoleLight light) -> light.position().blockX())).toList();
	}

	@Test
	void whatStaysTheSameIsLeftAlone() {
		connect();
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
		for (int tick = 0; tick < 20; tick++) {
			assertTick(HERE, set, List.of(), List.of());
		}
		assertEquals(2, lighting.litPoles());
	}

	@Test
	void changesToTethersShowAtTheNextTick() {
		connect();
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
		set.setAnchor(0, false);
		assertTick(HERE, set, List.of(new PoleLight(PolePosition.onFloor(0, 1024, 0), 8)), List.of(ANCHOR));
		set.remove(1);
		assertTick(HERE, set, List.of(), List.of(POLE));
	}

	@Test
	void changesToSettingsShowAtTheNextTick() {
		connect();
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
		config.polesCastLight = false;
		lighting.checkSoon();
		assertTick(HERE, set, List.of(), List.of(ANCHOR, POLE));
		config.polesCastLight = true;
		lighting.checkSoon();
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
	}

	@Test
	void walkingAwayPutsThemOut() {
		connect();
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
		added.clear();
		for (int tick = 0; tick < 5; tick++) {
			lighting.tick(new Vec3(55, 64, 0.5), set, config);
		}
		assertEquals(List.of(ANCHOR), removed);
		assertEquals(List.of(), added);
	}

	@Test
	void anotherDimensionStartsAfresh() {
		connect();
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
		assertTick(HERE, null, List.of(), List.of(ANCHOR, POLE));
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
		// Even with poles in the very same places, and without a tick in between.
		assertTick(HERE, anchorAndPole(), List.of(ANCHOR, POLE), List.of(ANCHOR, POLE));
		assertTick(null, null, List.of(), List.of(ANCHOR, POLE));
	}

	@Test
	void anEngineThatComesLateGetsAllLights() {
		lighting.tick(HERE, set, config);
		assertEquals(0, lighting.litPoles());
		connect();
		assertTick(HERE, set, List.of(ANCHOR, POLE), List.of());
	}
}
