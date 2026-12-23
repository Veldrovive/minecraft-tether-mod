package com.aidandevelops.tetherline.core;

import it.unimi.dsi.fastutil.ints.IntList;

/** What came of {@link TetherSet#place}. */
public sealed interface Placement {
	/**
	 * The pole now stands.
	 *
	 * @param id       the new pole
	 * @param linkedTo the poles it was linked to, nearest first
	 */
	record Placed(int id, IntList linkedTo) implements Placement {
	}

	/**
	 * Refused: a pole already stands nearer than the minimum spacing.
	 *
	 * @param nearestId the nearest such pole
	 */
	record TooClose(int nearestId) implements Placement {
	}
}
