package com.aidandevelops.tetherline.core;

/**
 * Whether a pole placed at some position would connect to anything: the state behind the spool.
 *
 * @param state    see {@link State}
 * @param poleId   the connected pole, or the nearest one when blocked, or {@link TetherSet#NO_POLE}
 * @param distance head-to-head distance to that pole in blocks, or infinity without one
 */
public record ConnectionProbe(State state, int poleId, double distance) {
	public static final int DEFAULT_RAY_BUDGET = 8;

	static final ConnectionProbe NONE = new ConnectionProbe(State.NONE, TetherSet.NO_POLE, Double.POSITIVE_INFINITY);

	public enum State {
		/** A pole is within the link distance and in sight. */
		CONNECTED,
		/** Poles are within the link distance, but none of those tested is in sight. */
		BLOCKED,
		/** No pole is within the link distance. */
		NONE
	}
}
