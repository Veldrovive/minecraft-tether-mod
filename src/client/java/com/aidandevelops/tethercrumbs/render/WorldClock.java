package com.aidandevelops.tethercrumbs.render;

import net.minecraft.client.DeltaTracker;

/**
 * The time that what is drawn in the world goes by: the client's ticks and the part of one that has gone since. So it stands
 * still while the game is paused and slows down with the tick rate, and it does not jump when a server lags, as the world's
 * own time does.
 */
final class WorldClock {
	private static final double TICKS_PER_SECOND = 20.0;
	private static final double NANOS_PER_TICK = 1.0e9 / TICKS_PER_SECOND;

	private long worldTicks;
	private long playerTicks;
	private boolean frozen;

	/**
	 * After each tick of the client, which has them while the game is paused too.
	 *
	 * @param frozen whether the world stood still in this tick, as after {@code /tick freeze}
	 */
	void tick(boolean paused, boolean frozen) {
		if (paused) {
			return;
		}
		this.frozen = frozen;
		playerTicks++;
		if (!frozen) {
			worldTicks++;
		}
	}

	/** The world's time in the frame that begins, in seconds of the usual tick rate. */
	double seconds(DeltaTracker tracker) {
		// A frozen world is drawn as at the end of its last tick. The tracker's own answer would come a frame late.
		return (worldTicks + (frozen ? 1.0 : tracker.getGameTimeDeltaPartialTick(true))) / TICKS_PER_SECOND;
	}

	/** The same for what goes by the player, who can move in a frozen world, in nanoseconds. */
	long playerNanos(DeltaTracker tracker) {
		return Math.round((playerTicks + (double) tracker.getGameTimeDeltaPartialTick(true)) * NANOS_PER_TICK);
	}
}
