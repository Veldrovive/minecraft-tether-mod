package com.aidandevelops.tetherline.client;

import com.aidandevelops.tetherline.core.ConnectionProbe;

/** What the spool shows, worked out from the connection checks and the time. */
public final class SpoolGauge {
	public enum State {
		/** Nothing: no pole is in range. */
		HIDDEN,
		/** The line that is left. */
		CONNECTED,
		/** The line there would be, and that something stands in the way. */
		BLOCKED,
		/** An empty spool, for a moment after the player went too far. */
		SNAPPED
	}

	static final long SNAPPED_MILLIS = 2_000;
	/** With this part of the line left, or less, the thread is red. */
	private static final double LOW_LINE = 0.25;

	private State state = State.HIDDEN;
	private double lineLeft;
	private long snappedAtMillis;

	void reset() {
		state = State.HIDDEN;
	}

	/**
	 * Takes in a connection check.
	 *
	 * @param lastPoleStands whether the pole of the check before this one still exists: when it was removed, the line
	 *                       did not snap
	 */
	void update(ConnectionProbe probe, double linkDistance, boolean lastPoleStands, long nowMillis) {
		switch (probe.state()) {
			case CONNECTED -> state = State.CONNECTED;
			case BLOCKED -> state = State.BLOCKED;
			case NONE -> {
				if (state == State.CONNECTED && lastPoleStands) {
					state = State.SNAPPED;
					snappedAtMillis = nowMillis;
				} else if (state != State.SNAPPED) {
					state = State.HIDDEN;
				}
			}
		}
		lineLeft = probe.state() == ConnectionProbe.State.NONE ? 0.0 : 1.0 - probe.distance() / linkDistance;
	}

	public State state(long nowMillis) {
		return state == State.SNAPPED && nowMillis - snappedAtMillis >= SNAPPED_MILLIS ? State.HIDDEN : state;
	}

	/** From 1 at the pole to 0 at the end of the line. */
	public double lineLeft() {
		return lineLeft;
	}

	/** Whether the thread is red: near the end of the line, and always when there is no connection. */
	public boolean isWarning() {
		return state != State.CONNECTED || lineLeft <= LOW_LINE;
	}
}
