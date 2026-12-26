package com.aidandevelops.tethercrumbs.core;

import it.unimi.dsi.fastutil.ints.IntList;

/** What came of {@link TetherSet#place}. */
public sealed interface Placement {
	/**
	 * The pole now stands.
	 *
	 * @param id       the new pole
	 * @param linkedTo the poles it was linked to, nearest first
	 * @param others   what else changed: links between poles that stood already
	 */
	record Placed(int id, IntList linkedTo, LinkChanges others) implements Placement {
	}

	/**
	 * Refused: a pole already stands nearer than the minimum spacing, or in the same cell of the block grid.
	 *
	 * @param nearestId the nearest such pole
	 */
	record TooClose(int nearestId) implements Placement {
	}
}
