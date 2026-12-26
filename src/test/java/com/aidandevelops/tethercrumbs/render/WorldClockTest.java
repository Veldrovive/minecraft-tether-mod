package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.DeltaTracker;
import org.junit.jupiter.api.Test;

/** With the game's own tracker of ticks, asked and told in the order in which the game does it in a frame. */
class WorldClockTest {
	private static final int FRAME_MILLIS = 7;
	/** The tracker counts in floats. */
	private static final double ROUNDING = 1e-3;

	private final WorldClock clock = new WorldClock();
	private float millisPerTick = 50;
	private final DeltaTracker.Timer tracker = new DeltaTracker.Timer(20, 0, usual -> millisPerTick);
	private long now;
	/** What the next frame ends with. */
	private boolean pausing;
	private boolean paused;
	/** What the next tick finds. */
	private boolean freezing;

	/** Runs frames for so long and checks that the time never goes back nor leaps in any of them. */
	private void run(int millis) {
		for (long end = now + millis; now < end;) {
			double secondsBefore = clock.seconds(tracker);
			long nanosBefore = clock.playerNanos(tracker);
			now += FRAME_MILLIS;
			int ticks = tracker.advanceGameTime(now);
			for (int i = 0; i < ticks; i++) {
				clock.tick(paused, freezing);
			}
			// Here the frame is drawn. When the world freezes, the tick that has begun is drawn to its end at once.
			double moved = clock.seconds(tracker) - secondsBefore;
			assertTrue(moved > -1e-6 && moved <= 0.05 + ROUNDING, "moved by " + moved);
			assertTrue(clock.playerNanos(tracker) >= nanosBefore);
			paused = pausing;
			tracker.updatePauseState(paused);
			tracker.updateFrozenState(freezing);
		}
	}

	@Test
	void goesWithTheTimeWhileTheGameRuns() {
		run(7_000);
		assertEquals(7, clock.seconds(tracker), ROUNDING);
		assertEquals(7e9, clock.playerNanos(tracker), 1e6);
	}

	@Test
	void standsStillWhileTheGameIsPausedAndGoesOnFromThere() {
		run(1_015);
		pausing = true;
		run(FRAME_MILLIS);
		double seconds = clock.seconds(tracker);
		long nanos = clock.playerNanos(tracker);
		for (int i = 0; i < 500; i++) {
			run(FRAME_MILLIS);
			assertEquals(seconds, clock.seconds(tracker));
			assertEquals(nanos, clock.playerNanos(tracker));
		}
		pausing = false;
		run(FRAME_MILLIS);
		assertEquals(seconds, clock.seconds(tracker));
		run(1_001);
		assertEquals(seconds + 1, clock.seconds(tracker), 0.01);
	}

	@Test
	void standsStillWhileTheWorldIsFrozenButNotForThePlayer() {
		run(1_015);
		freezing = true;
		run(100);
		double seconds = clock.seconds(tracker);
		long nanos = clock.playerNanos(tracker);
		run(3_500);
		assertEquals(seconds, clock.seconds(tracker));
		assertEquals(3.5e9, clock.playerNanos(tracker) - nanos, 1e6);
		freezing = false;
		run(1_050);
		assertEquals(seconds + 1, clock.seconds(tracker), 0.06);
	}

	@Test
	void followsTheTickRate() {
		millisPerTick = 200;
		run(8_400);
		assertEquals(2.1, clock.seconds(tracker), ROUNDING);
	}
}
