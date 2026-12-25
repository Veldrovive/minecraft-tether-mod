package com.aidandevelops.tethercrumbs.server;

/** Lets one player ask for something about as often as someone can press keys, with some to spare for a quick burst. */
final class RateLimit {
	private static final int BURST = 20;
	private static final int PER_SECOND = 10;

	private double available = BURST;
	private long lastMillis;

	RateLimit(long nowMillis) {
		lastMillis = nowMillis;
	}

	/** @return whether one more request is all right now */
	boolean allow(long nowMillis) {
		available = Math.min(BURST, available + (nowMillis - lastMillis) * PER_SECOND / 1000.0);
		lastMillis = nowMillis;
		if (available < 1) {
			return false;
		}
		available--;
		return true;
	}
}
