package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.ConnectionProbe;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.SightTest;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class LineAttachmentTest {
	private static final double HEAD = PolePosition.HEAD_HEIGHT;
	private static final double WAIST = 1.0;
	private static final int RAYS = 8;
	private static final int DROOP = 5;
	private static final double HEIGHT = 0.2;
	private static final double WAVE_LENGTH = 1.25;
	private static final long FRAME = 10_000_000L;
	/** What a player who runs comes on in a frame. */
	private static final double STEP = 0.05;
	private static final SightTest NOTHING_IN_SIGHT = (ax, ay, az, bx, by, bz) -> false;

	private final TetherSet set = new TetherSet();
	private final LineAttachment attachment = new LineAttachment();
	private long now;

	/** Poles stand at the middle of a block; coordinates in the tests are those of the middle, less a half. */
	private void add(int id, int x, int z, boolean anchor, int... linkedTo) {
		set.add(id, PolePosition.onFloor(x, 0, z), anchor, null, IntArrayList.of(linkedTo));
	}

	private void connect(int pole, double x, double z, SightTest sight) {
		attachment.connect(set, pole, x + 0.5, WAIST, z + 0.5, sight, RAYS);
	}

	/** With the lines straight and at rest. */
	private void follow(double x, double z) {
		now += FRAME;
		attachment.follow(x + 0.5, WAIST, z + 0.5, 0, 0.0, WAVE_LENGTH, 0.0, now);
	}

	private void assertEnd(double x, double z) {
		assertEquals(x + 0.5, attachment.x, 1e-9);
		assertEquals(HEAD, attachment.y, 1e-9);
		assertEquals(z + 0.5, attachment.z, 1e-9);
	}

	private void waitForEase(double x, double z) {
		now += LineAttachment.EASE_NANOS;
		follow(x, z);
	}

	@Test
	void theEndIsTheNearestPointOfTheLine() {
		add(0, 0, 0, true);
		add(1, 12, 0, false, 0);
		connect(0, 5, 3, TestSets.CLEAR);
		follow(5, 3);
		assertEnd(5, 0);
		assertEquals(5, attachment.pathDistance, 1e-9);
		assertEquals(5 / 12.0, attachment.hopDistance, 1e-9);
		follow(9, -2);
		assertEnd(9, 0);
		// Beyond both ends.
		follow(-4, 3);
		assertEnd(0, 0);
		follow(20, 1);
		assertEnd(12, 0);
	}

	/** From a pole on a wall, with its head at 9.265, 0.5, 0.5, to one on a ceiling, with its head at 0.5, 4.265, 0.5. */
	@Test
	void theLineRunsBetweenTheHeadsOfTurnedPoles() {
		set.add(0, new PolePosition(9, 0, 0, Mount.WEST), true, null, IntArrayList.of());
		set.add(1, new PolePosition(0, 4, 0, Mount.CEILING), false, null, IntArrayList.of(0));
		for (double place : new double[] {0, 0.25, 0.5, 1}) {
			double x = 9.265 - 8.765 * place;
			double y = 0.5 + 3.765 * place;
			attachment.disconnect();
			// Beside the line, at a right angle to it.
			attachment.connect(set, 0, x, y, 2.5, TestSets.CLEAR, RAYS);
			attachment.follow(x, y, 2.5, 0, 0.0, WAVE_LENGTH, 0.0, now);
			assertEquals(x, attachment.x, 1e-9);
			assertEquals(y, attachment.y, 1e-9);
			assertEquals(0.5, attachment.z, 1e-9);
			assertEquals(place * Math.hypot(8.765, 3.765), attachment.pathDistance, 1e-9);
		}
	}

	@Test
	void aPoleWithoutLinesIsTheEndItself() {
		add(0, 0, 0, true);
		connect(0, 5, 3, TestSets.CLEAR);
		follow(5, 3);
		assertEnd(0, 0);
		assertEquals(0, attachment.pathDistance);
	}

	@Test
	void theEndIsOnTheLineAsItIsDrawn() {
		add(0, 0, 0, true);
		add(1, 14, 0, false, 0);
		connect(0, 5, 3, TestSets.CLEAR);
		int segments = RibbonCurve.segments(14);
		double sag = RibbonCurve.sag(14, DROOP);
		for (int step = 0; step <= 140; step++) {
			double x = step / 10.0;
			double phase = step * 0.37 % 1;
			attachment.follow(x + 0.5, WAIST, 2.5, DROOP, HEIGHT, WAVE_LENGTH, phase, now);
			// Between the two joints of the drawn line that it is between.
			int joint = Math.min((int) (x / 14 * segments), segments - 1);
			double before = joint / (double) segments;
			double after = (joint + 1.0) / segments;
			double heightBefore = RibbonCurve.offset(sag, before)
					+ RibbonWaves.lift(before, 14, before, HEIGHT, WAVE_LENGTH, phase);
			double heightAfter = RibbonCurve.offset(sag, after)
					+ RibbonWaves.lift(after, 14, after, HEIGHT, WAVE_LENGTH, phase);
			double between = (x / 14 - before) * segments;
			assertEquals(HEAD + heightBefore + (heightAfter - heightBefore) * between, attachment.y, 1e-9);
		}
	}

	@Test
	void aLineThatReachesNoAnchorIsAtRest() {
		add(0, 0, 0, false);
		add(1, 12, 0, false, 0);
		connect(0, 6, 3, TestSets.CLEAR);
		attachment.follow(6.5, WAIST, 3.5, 0, HEIGHT, WAVE_LENGTH, 0.3, now);
		assertEnd(6, 0);
		assertEquals(TetherSet.UNREACHABLE, attachment.pathDistance);
	}

	@Test
	void theEndNeverMovesFartherThanAPlayerWhoFollowsAStraightRow() {
		int[][] row = {{0, 0}, {12, 0}, {22, 0}, {34, 0}, {46, 0}};
		for (double z : new double[] {-3, 0, 5}) {
			// At a pole the step into the next line is eased as well, which adds a little to the frames after it.
			assertEquals(STEP, farthestMoveOnAWalk(row, z), 0.1 * STEP);
		}
	}

	/** Inside a bend the nearest point leaps from one line to the other; that takes a few frames, not one. */
	@Test
	void theEndNeverJumpsAtABend() {
		int[][] trail = {{0, 0}, {12, 0}, {22, 3}, {34, 3}, {46, 0}};
		for (double z : new double[] {-3, 0.5, 5}) {
			assertTrue(farthestMoveOnAWalk(trail, z) <= 4 * STEP);
		}
	}

	/** Walks along x with the connection checked now and then, as in the game, and looks at what else must not jump. */
	private double farthestMoveOnAWalk(int[][] trail, double z) {
		TetherSet walked = new TetherSet();
		for (int i = 0; i < trail.length; i++) {
			walked.add(i, PolePosition.onFloor(trail[i][0], 0, trail[i][1]), i == 0, null, i == 0 ? IntArrayList.of() : IntArrayList.of(i - 1));
		}
		attachment.disconnect();
		int switches = 0;
		int pole = 0;
		double farthest = 0;
		double lastX = 0;
		double lastY = 0;
		double lastZ = 0;
		double lastPathDistance = 0;
		double lastHopDistance = 0;
		for (int frame = 0; frame * STEP <= 46; frame++) {
			double x = frame * STEP;
			if (frame % 25 == 0) {
				ConnectionProbe probe = walked.probe(PolePosition.onFloor((int) Math.floor(x + 0.5), 0, (int) Math.floor(z + 0.5)),
						TetherRules.DEFAULT, TestSets.CLEAR);
				switches += probe.poleId() == pole ? 0 : 1;
				pole = probe.poleId();
				attachment.connect(walked, pole, x + 0.5, WAIST, z + 0.5, TestSets.CLEAR, RAYS);
			}
			now += FRAME;
			attachment.follow(x + 0.5, WAIST, z + 0.5, DROOP, HEIGHT, WAVE_LENGTH, 0.0, now);
			if (frame > 0) {
				farthest = Math.max(farthest, Math.hypot(attachment.x - lastX, attachment.z - lastZ));
				assertEquals(lastY, attachment.y, 0.05);
				assertEquals(lastPathDistance, attachment.pathDistance, 4 * STEP);
				assertEquals(lastHopDistance, attachment.hopDistance, 0.05);
			}
			lastX = attachment.x;
			lastY = attachment.y;
			lastZ = attachment.z;
			lastPathDistance = attachment.pathDistance;
			lastHopDistance = attachment.hopDistance;
		}
		assertEquals(4, switches);
		return farthest;
	}

	@Test
	void changingFromOneEndOfALineToTheOtherMovesNothing() {
		add(0, 0, 0, true);
		add(1, 12, 0, false, 0);
		add(2, 24, 2, false, 1);
		connect(1, 6, 1, TestSets.CLEAR);
		follow(6, 1);
		assertEnd(6, 0);
		connect(0, 6, 1, TestSets.CLEAR);
		follow(6, 1);
		assertEnd(6, 0);
		connect(1, 6, 1, TestSets.CLEAR);
		follow(6, 1);
		assertEnd(6, 0);
	}

	/** Two lines at a right angle; the player crosses from beside one to beside the other. */
	@Test
	void anotherLineTakesOverOnlyWhenItIsClearlyNearer() {
		add(0, 0, 0, true);
		add(1, 12, 0, false, 0);
		add(2, 0, 12, false, 0);
		connect(0, 5, 4, TestSets.CLEAR);
		follow(5, 4);
		assertEnd(5, 0);
		for (int i = 0; i < 10; i++) {
			follow(4.9, 5);
			assertEnd(4.9, 0);
			follow(5, 4.9);
			assertEnd(5, 0);
		}
		follow(4, 6);
		// On its way, not there yet.
		assertTrue(attachment.x > 4 && attachment.z < 1.5);
		waitForEase(4, 6);
		assertEnd(0, 6);
		follow(5, 5.2);
		assertEnd(0, 5.2);
	}

	@Test
	void aPointOutOfSightIsGivenUpForTheHeadAndTakenUpAgain() {
		add(0, 0, 0, true);
		add(1, 12, 0, false, 0);
		connect(0, 5, 3, TestSets.CLEAR);
		follow(5, 3);
		connect(0, 5, 3, NOTHING_IN_SIGHT);
		follow(5, 3);
		assertEnd(5, 0);
		connect(0, 5, 3, NOTHING_IN_SIGHT);
		double last = 5;
		for (int frame = 0; frame < 30; frame++) {
			follow(5, 3);
			assertTrue(attachment.x <= last + 0.5 + 1e-9 && last + 0.5 - attachment.x < 0.5, "a jump");
			last = attachment.x - 0.5;
		}
		assertEnd(0, 0);
		connect(0, 5, 3, TestSets.CLEAR);
		follow(5, 3);
		assertEnd(0, 0);
		connect(0, 5, 3, TestSets.CLEAR);
		waitForEase(5, 3);
		waitForEase(5, 3);
		assertEnd(5, 0);
	}

	@Test
	void sightThatComesAndGoesMovesNothing() {
		add(0, 0, 0, true);
		add(1, 12, 0, false, 0);
		connect(0, 5, 3, TestSets.CLEAR);
		for (int check = 0; check < 20; check++) {
			follow(5, 3);
			assertEnd(5, 0);
			connect(0, 5, 3, check % 2 == 0 ? NOTHING_IN_SIGHT : TestSets.CLEAR);
		}
	}

	@Test
	void theFirstLookDecidesAtOnce() {
		add(0, 0, 0, true);
		add(1, 12, 0, false, 0);
		connect(0, 5, 3, NOTHING_IN_SIGHT);
		follow(5, 3);
		assertEnd(0, 0);
	}

	@Test
	void sightIsTestedOnceALineAndNoMoreThanAllowed() {
		add(0, 0, 0, true);
		add(1, 12, 0, false, 0);
		add(2, 0, 12, false, 0);
		add(3, 9, 9, false, 0);
		add(4, -12, -12, false, 0);
		int[] tests = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			tests[0]++;
			return true;
		};
		connect(0, 5, 4, counting);
		// The last line leads away: its nearest point is the head, which is known to be in sight.
		assertEquals(3, tests[0]);
		tests[0] = 0;
		attachment.disconnect();
		attachment.connect(set, 0, 5.5, WAIST, 1.5, counting, 1);
		assertEquals(1, tests[0]);
		follow(5, 1);
		assertEnd(5, 0);
		// What could not be tested is not gone to.
		follow(1, 5);
		assertEnd(1, 0);
	}

	@Test
	void theLiftIsTheShaders() throws IOException {
		ShaderWiggle shader = new ShaderWiggle();
		for (double length : new double[] {1.5, 4, 11.9, 12, 16, 48}) {
			for (double waveLength : new double[] {0.5, 1.25, 6}) {
				for (double place = 0; place <= 1; place += 0.125) {
					for (double phase = 0; phase < 1; phase += 0.15) {
						for (double hops : new double[] {place, 7 - place, 1000.3}) {
							assertEquals(shader.lift(place, length, hops, 0.3, waveLength, phase),
									RibbonWaves.lift(place, length, hops, 0.3, waveLength, phase), 1e-6);
						}
					}
				}
			}
		}
	}
}
