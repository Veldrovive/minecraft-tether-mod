package com.aidandevelops.tetherline.core;

/**
 * The adjustable part of the connection and placing rules. A value, because a server can override the client's.
 *
 * @param linkDistance    the longest link, in blocks between two pole heads (inclusive)
 * @param maxLinksPerPole how many links a new pole makes; poles already standing may end up with more
 * @param minSpacing      a pole is refused when another stands at this distance or nearer, in blocks
 */
public record TetherRules(double linkDistance, int maxLinksPerPole, double minSpacing) {
	/** Bounds the number of grid cells a placement looks at, whatever a server asks for. */
	public static final double MAX_LINK_DISTANCE = 128;
	/** The file format keeps the number of links a pole made in one byte. */
	public static final int MAX_LINKS_PER_POLE = 64;

	public static final TetherRules DEFAULT = new TetherRules(16, 4, 1);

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
	}
}
