package com.aidandevelops.tethercrumbs.client;

import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.ConnectionProbe;

/**
 * What the spool shows, worked out from the connection checks and the time: what a pole placed at the player's feet would
 * connect to or, while one would go somewhere else, what it would connect to there. For a moment also how the last pole
 * the player placed turned out.
 */
public final class SpoolGauge {
	public enum State {
		/** Nothing: no pole is in range. */
		HIDDEN,
		/** The line that is left. */
		CONNECTED,
		/** The line there would be, and that something stands in the way. */
		BLOCKED,
		/**
		 * An empty spool: for a moment after the player went too far, and for as long as they aim at a place that no line
		 * reaches while there is something to show for where they stand.
		 */
		SNAPPED
	}

	/** How the pole that the player has just placed turned out. */
	public enum Sign {
		/** None was placed lately. */
		NONE,
		/** It was linked to others. */
		LINKED,
		/** It stands by itself. */
		ALONE
	}

	static final long SNAPPED_MILLIS = 2_000;
	static final long SIGN_MILLIS = 1_500;
	/** With this part of the line left, or less, the thread is red. */
	private static final double LOW_LINE = 0.25;

	private State state = State.HIDDEN;
	private double lineLeft;
	private long snappedAtMillis;
	/** What a check of the place aimed at found, or null while none is aimed at. */
	private ConnectionProbe.@Nullable State aimedState;
	private double aimedLineLeft;
	private boolean idle;
	private Sign sign = Sign.NONE;
	private boolean signIsAnchor;
	private long signAtMillis;

	void reset() {
		state = State.HIDDEN;
		aimedState = null;
		idle = false;
		sign = Sign.NONE;
	}

	/**
	 * Takes in a connection check at the player's feet.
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
		lineLeft = lineLeft(probe, linkDistance);
	}

	/**
	 * Takes in a check of the place aimed at, which is what is shown until there is none.
	 *
	 * @param probe null if a pole placed now would stand at the player's feet
	 */
	void aim(@Nullable ConnectionProbe probe, double linkDistance) {
		aimedState = probe == null ? null : probe.state();
		aimedLineLeft = probe == null ? 0.0 : lineLeft(probe, linkDistance);
	}

	/** @param idle whether the player holds a tether but looks at nothing it could be placed on: the spool is then greyed */
	void setIdle(boolean idle) {
		this.idle = idle;
	}

	boolean isIdle() {
		return idle;
	}

	private static double lineLeft(ConnectionProbe probe, double linkDistance) {
		return probe.state() == ConnectionProbe.State.NONE ? 0.0 : 1.0 - probe.distance() / linkDistance;
	}

	/** Takes in that the player has placed a pole. */
	void placed(boolean linked, boolean anchor, long nowMillis) {
		sign = linked ? Sign.LINKED : Sign.ALONE;
		signIsAnchor = anchor;
		signAtMillis = nowMillis;
	}

	public State state(long nowMillis) {
		State atFeet = state == State.SNAPPED && nowMillis - snappedAtMillis >= SNAPPED_MILLIS ? State.HIDDEN : state;
		if (aimedState == null) {
			return atFeet;
		}
		return switch (aimedState) {
			case CONNECTED -> State.CONNECTED;
			case BLOCKED -> State.BLOCKED;
			case NONE -> atFeet == State.HIDDEN ? State.HIDDEN : State.SNAPPED;
		};
	}

	/** From 1 at the pole to 0 at the end of the line. */
	public double lineLeft() {
		return aimedState == null ? lineLeft : aimedLineLeft;
	}

	/** Whether the thread is red: near the end of the line, and always when there is no connection. */
	boolean isWarning() {
		boolean connected = aimedState == null ? state == State.CONNECTED : aimedState == ConnectionProbe.State.CONNECTED;
		return !connected || lineLeft() <= LOW_LINE;
	}

	/**
	 * Whether a pole is in range of where one placed now would stand, in sight or not.
	 *
	 * @param onBlock whether it would be placed on the block looked at, if there is one, and not at the feet
	 */
	boolean hasLine(boolean onBlock) {
		return !onBlock || aimedState == null ? state == State.CONNECTED || state == State.BLOCKED
				: aimedState != ConnectionProbe.State.NONE;
	}

	public Sign sign(long nowMillis) {
		return nowMillis - signAtMillis >= SIGN_MILLIS ? Sign.NONE : sign;
	}

	/** Whether the pole that the {@link #sign} is about is an anchor. */
	boolean signIsAnchor() {
		return signIsAnchor;
	}
}
