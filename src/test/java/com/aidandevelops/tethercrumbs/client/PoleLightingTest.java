package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class PoleLightingTest {
	private static final Vec3 HERE = new Vec3(0.5, 64, 0.5);
	/** Ticks from one switch to the next. */
	private static final int TURN = 5;
	private static final int DAY = 15;
	private static final int NIGHT = 4;

	private final TetherCrumbsConfig config = new TetherCrumbsConfig();
	private final TetherSet set = new TetherSet();
	private final PoleLighting lighting = new PoleLighting();
	private int worldLight = NIGHT;
	/** East of here it is as bright as by day. */
	private int brightFromX = Integer.MAX_VALUE;
	/** What the engine was told, in order: + or - and where the light is along x, with "line" if it is on one. */
	private final List<String> told = new ArrayList<>();
	private final List<TetherLight> inEngine = new ArrayList<>();

	@BeforeEach
	void chooseBrightness() {
		config.poleBrightness = 8;
		config.anchorBrightness = 12;
		config.lineBrightness = 6;
	}

	private int place(int x, boolean anchor) {
		return place(set, x, anchor);
	}

	private static int place(TetherSet tethers, int x, boolean anchor) {
		int id = tethers.nextId();
		tethers.place(PolePosition.onFloor(x, 1024, 0), anchor, TetherRules.DEFAULT, TestSets.CLEAR);
		return id;
	}

	private void connect() {
		lighting.connect(new PoleLighting.LightEngine() {
			@Override
			public void add(TetherLight light) {
				told.add("+" + where(light));
				assertTrue(!inEngine.contains(light));
				inEngine.add(light);
			}

			@Override
			public void remove(TetherLight light) {
				told.add("-" + where(light));
				assertTrue(inEngine.remove(light));
			}
		});
	}

	private static String where(TetherLight light) {
		return (light.source().isOnLine() ? "line" : "") + (int) Math.floor(light.x());
	}

	private int light(BlockPos block) {
		return block.getX() >= brightFromX ? DAY : worldLight;
	}

	private void tick(Vec3 player, TetherSet tethers) {
		lighting.tick(player, tethers, tethers != null && tethers.poleCount() > 0, config, this::light);
	}

	/** Checks what the engine is told within so many ticks, all together. */
	private void assertTicks(int ticks, Vec3 player, TetherSet tethers, String... expected) {
		told.clear();
		for (int i = 0; i < ticks; i++) {
			tick(player, tethers);
		}
		assertEquals(List.of(expected), told);
		assertEquals(inEngine.size(), lighting.lights());
	}

	@Test
	void theyGoOnOneByOneFromTheNearest() {
		place(20, false);
		place(0, true);
		place(10, false);
		connect();
		assertTicks(1, HERE, set, "+0");
		assertTicks(TURN - 1, HERE, set);
		assertTicks(1, HERE, set, "+10");
		assertTicks(TURN, HERE, set, "+20");
		assertTicks(40, HERE, set);
	}

	@Test
	void noneIsLitWhereTheWorldIsAsBright() {
		place(0, true);
		place(10, false);
		connect();
		worldLight = config.anchorBrightness;
		assertTicks(20, HERE, set);
		// Darker than the anchor, but not than the pole.
		worldLight = config.anchorBrightness - 1;
		assertTicks(20, HERE, set, "+0");
		worldLight = config.poleBrightness;
		assertTicks(20, HERE, set);
		worldLight = config.poleBrightness - 1;
		assertTicks(20, HERE, set, "+10");
	}

	@Test
	void atDawnTheyGoOffOneByOneFromTheFarthest() {
		for (int x = 0; x <= 40; x += 10) {
			place(x, false);
		}
		connect();
		assertTicks(5 * TURN, HERE, set, "+0", "+10", "+20", "+30", "+40");
		worldLight = DAY;
		assertTicks(5 * TURN, HERE, set, "-40", "-30", "-20", "-10", "-0");
	}

	@Test
	void changesToTethersShowAtTheNextTick() {
		int anchor = place(0, true);
		int pole = place(10, false);
		connect();
		assertTicks(4 * TURN, HERE, set, "+0", "+10");
		set.setAnchor(anchor, false);
		// Both at once, so that the world around it is meshed again only once.
		assertTicks(1, HERE, set, "-0", "+0");
		assertEquals(config.poleBrightness, inEngine.getLast().brightness());
		assertTicks(2 * TURN, HERE, set);
		set.remove(pole);
		assertTicks(1, HERE, set, "-10");
		assertTicks(2 * TURN, HERE, set);
		place(5, false);
		assertTicks(1, HERE, set, "+5");
	}

	@Test
	void changesToSettingsShowAtOnce() {
		place(0, true);
		place(10, false);
		place(20, false);
		connect();
		assertTicks(4 * TURN, HERE, set, "+0", "+10", "+20");
		config.polesCastLight = false;
		assertTicks(1, HERE, set, "-20", "-10", "-0");
		assertTicks(20, HERE, set);
		config.polesCastLight = true;
		assertTicks(1, HERE, set, "+0", "+10", "+20");
		config.poleBrightness = 9;
		assertTicks(1, HERE, set, "-10", "+10", "-20", "+20");
	}

	@Test
	void aPoleNextToThePlayerDoesNotWaitForFarOnes() {
		for (int x = 0; x < 40; x++) {
			place(x, false);
		}
		connect();
		assertTicks(40 * TURN, HERE, set, java.util.stream.IntStream.range(0, 40).mapToObj(x -> "+" + x).toArray(String[]::new));
		worldLight = DAY;
		int near = place(-3, true);
		// All of the 40 are to go off, and the new one is not to go on.
		assertTicks(TURN, HERE, set, "-39");
		worldLight = config.anchorBrightness - 1;
		assertTicks(TURN, HERE, set, "+-3");
		set.remove(near);
		assertTicks(TURN, HERE, set, "--3");
		assertTicks(TURN, HERE, set, "-38");
	}

	/** While walking along poles some go on ahead and others off behind, by turns. */
	@Test
	void walkingOnMovesTheLights() {
		for (int x = 0; x <= 100; x += 20) {
			place(x, false);
		}
		connect();
		assertTicks(4 * TURN, HERE, set, "+0", "+20", "+40");
		assertTicks(4 * TURN, new Vec3(80.5, 64, 0.5), set, "+80", "-0", "+60", "-20");
		assertTicks(4 * TURN, new Vec3(80.5, 64, 0.5), set, "+100");
	}

	@Test
	void neverMoreAtOnceThanTheEngineCanDo() {
		for (int x = -90; x < 90; x++) {
			place(x, false);
		}
		connect();
		for (int tick = 0; tick < 70 * TURN; tick++) {
			tick(HERE, set);
		}
		assertEquals(TetherLight.MAX_LIGHTS, lighting.lights());
		for (int tick = 0; tick < 200 * TURN; tick++) {
			tick(new Vec3(40.5, 64, 0.5), set);
			assertTrue(lighting.lights() <= TetherLight.MAX_LIGHTS);
		}
		assertEquals(TetherLight.MAX_LIGHTS, lighting.lights());
		assertTrue(inEngine.stream().allMatch(light -> Math.abs(light.x() - 40.5) <= 32));
	}

	/** The shade of a house, or the night at one end of a tunnel. */
	@Test
	void eachPoleGoesByTheLightWhereItStands() {
		place(0, false);
		place(10, false);
		place(20, false);
		brightFromX = 10;
		connect();
		assertTicks(20, HERE, set, "+0");
		brightFromX = 20;
		assertTicks(20, HERE, set, "+10");
	}

	@Test
	void anotherDimensionStartsAfresh() {
		place(0, true);
		place(10, false);
		connect();
		assertTicks(2 * TURN, HERE, set, "+0", "+10");
		assertTicks(1, HERE, null, "-0", "-10");
		assertTicks(2 * TURN, HERE, set, "+0", "+10");
		// Even with poles in the very same places, and without a tick in between.
		TetherSet same = new TetherSet();
		place(same, 0, true);
		assertTicks(1, HERE, same, "-0", "-10", "+0");
		assertTicks(1, null, null, "-0");
	}

	@Test
	void anEngineThatComesLateGetsAllLights() {
		place(0, true);
		place(10, false);
		tick(HERE, set);
		assertEquals(0, lighting.lights());
		connect();
		assertTicks(2 * TURN, HERE, set, "+0", "+10");
	}

	/** Where no pole is near, those that are still lit go off all the same. */
	@Test
	void farFromAllPolesTheLastLightsGoOff() {
		place(0, true);
		place(10, false);
		connect();
		assertTicks(2 * TURN, HERE, set, "+0", "+10");
		told.clear();
		for (int i = 0; i < 4 * TURN; i++) {
			lighting.tick(new Vec3(5000, 64, 0), set, false, config, this::light);
		}
		assertEquals(List.of("-0", "-10"), told);
	}

	@Test
	void linesGoOnAmongThePolesByDistance() {
		place(0, false);
		place(16, false);
		place(32, false);
		config.linesCastLight = true;
		connect();
		assertTicks(6 * TURN, HERE, set, "+0", "+line8", "+16", "+line24", "+32");
		assertEquals(config.lineBrightness, inEngine.get(1).brightness());
	}

	@Test
	void theLightsOfALineGoOffWithIt() {
		place(0, false);
		int pole = place(16, false);
		config.linesCastLight = true;
		connect();
		assertTicks(3 * TURN, HERE, set, "+0", "+line8", "+16");
		set.remove(pole);
		assertTicks(3 * TURN, HERE, set, "-line8", "-16");
	}

	/** The poles stay, and one between them takes the line over. */
	@Test
	void aLineThatIsReplacedGoesOff() {
		place(0, false);
		place(16, false);
		config.linesCastLight = true;
		connect();
		assertTicks(3 * TURN, HERE, set, "+0", "+line8", "+16");
		place(6, false);
		assertTicks(4 * TURN, HERE, set, "+6", "-line8", "+line11");
	}

	@Test
	void linesHaveSettingsOfTheirOwn() {
		place(0, false);
		place(16, false);
		connect();
		assertTicks(3 * TURN, HERE, set, "+0", "+16");
		config.linesCastLight = true;
		assertTicks(1, HERE, set, "+line8");
		config.lineBrightness = 9;
		assertTicks(1, HERE, set, "-line8", "+line8");
		assertEquals(9, inEngine.getLast().brightness());
		config.polesCastLight = false;
		assertTicks(1, HERE, set, "-16", "-0");
		config.linesCastLight = false;
		assertTicks(1, HERE, set, "-line8");
	}

	@Test
	void aLineIsLitOnlyWhereTheWorldIsDarker() {
		place(0, false);
		place(16, false);
		config.linesCastLight = true;
		worldLight = config.lineBrightness;
		connect();
		assertTicks(4 * TURN, HERE, set, "+0", "+16");
		worldLight = config.lineBrightness - 1;
		assertTicks(TURN, HERE, set, "+line8");
	}

	@Test
	void linesCountTowardTheMostThereCanBe() {
		for (int z = -40; z <= 40; z += 10) {
			for (int x = -40; x <= 40; x += 10) {
				set.place(PolePosition.onFloor(x, 1024, z), false, TetherRules.DEFAULT, TestSets.CLEAR);
			}
		}
		config.linesCastLight = true;
		connect();
		for (int tick = 0; tick < 70 * TURN; tick++) {
			tick(HERE, set);
			assertTrue(lighting.lights() <= TetherLight.MAX_LIGHTS);
		}
		assertEquals(TetherLight.MAX_LIGHTS, lighting.lights());
		assertTrue(inEngine.stream().anyMatch(light -> light.source().isOnLine()));
	}
}
