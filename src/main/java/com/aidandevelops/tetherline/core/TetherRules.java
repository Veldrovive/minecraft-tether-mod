package com.aidandevelops.tetherline.core;

/**
 * The adjustable part of the connection and placing rules. A value, because a server can override the client's.
 *
 * @param linkDistance    the longest link, in blocks between two pole heads (inclusive)
 * @param maxLinksPerPole how many links a new pole makes; poles already standing may end up with more
 * @param minSpacing      a pole is refused when another stands nearer than this, base to base in blocks
 * @param sightTests      the most poles a placement or a probe tests for sight, nearest first; it bounds the raycasts
 *                        in a dense cluster, and being shared it keeps the two in agreement
 */
public record TetherRules(double linkDistance, int maxLinksPerPole, double minSpacing, int sightTests) {
	/** Bounds the number of grid cells a placement looks at, whatever a server asks for. */
	public static final double MAX_LINK_DISTANCE = 128;
	/** The file format keeps the number of links a pole made in one byte. */
	public static final int MAX_LINKS_PER_POLE = 64;
	public static final int MAX_SIGHT_TESTS = 64;

	public static final TetherRules DEFAULT = new TetherRules(16, 4, 1, 8);

	/** With the defaults for what is not adjustable by anyone. */
	public static TetherRules of(int linkDistance, int maxLinksPerPole) {
		return new TetherRules(linkDistance, maxLinksPerPole, DEFAULT.minSpacing, DEFAULT.sightTests);
	}

	public TetherRules {
		if (!(linkDistance > 0 && linkDistance <= MAX_LINK_DISTANCE)) {
			throw new IllegalArgumentException("Link distance out of range: " + linkDistance);
		}
		if (maxLinksPerPole < 1 || maxLinksPerPole > MAX_LINKS_PER_POLE) {
			throw new IllegalArgumentException("Links per pole out of range: " + maxLinksPerPole);
		}
		if (!(minSpacing >= 0 && minSpacing <= MAX_LINK_DISTANCE)) {
			throw new IllegalArgumentException("Minimum spacing out of range: " + minSpacing);
		}
		if (sightTests < 1 || sightTests > MAX_SIGHT_TESTS) {
			throw new IllegalArgumentException("Sight tests out of range: " + sightTests);
		}
	}
}
