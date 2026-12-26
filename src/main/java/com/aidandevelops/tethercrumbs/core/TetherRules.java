package com.aidandevelops.tethercrumbs.core;

/**
 * The numbers that the connection and placing rules go by. A value, because a server can override the client's. Only the
 * link distance is adjustable; the others are always those of {@link #DEFAULT}, but for unit tests.
 *
 * @param linkDistance the longest link, in blocks between two pole heads (inclusive)
 * @param minSpacing   a pole is refused when another stands nearer than this, base to base in blocks, or in the same cell of
 *                     the block grid
 * @param sightTests   the most poles that {@link TetherSet#probe} tests for sight, nearest first; it bounds the raycasts of
 *                     what is asked again and again
 */
public record TetherRules(double linkDistance, double minSpacing, int sightTests) {
	/** Bounds the number of grid cells a placement looks at, whatever a server asks for. */
	public static final double MAX_LINK_DISTANCE = 128;
	public static final int MAX_SIGHT_TESTS = 64;

	public static final TetherRules DEFAULT = new TetherRules(16, 0.5, 8);

	/** With the defaults for what is not adjustable by anyone. */
	public static TetherRules of(int linkDistance) {
		return new TetherRules(linkDistance, DEFAULT.minSpacing, DEFAULT.sightTests);
	}

	public TetherRules {
		if (!(linkDistance > 0 && linkDistance <= MAX_LINK_DISTANCE)) {
			throw new IllegalArgumentException("Link distance out of range: " + linkDistance);
		}
		if (!(minSpacing >= 0 && minSpacing <= MAX_LINK_DISTANCE)) {
			throw new IllegalArgumentException("Minimum spacing out of range: " + minSpacing);
		}
		if (sightTests < 1 || sightTests > MAX_SIGHT_TESTS) {
			throw new IllegalArgumentException("Sight tests out of range: " + sightTests);
		}
	}
}
