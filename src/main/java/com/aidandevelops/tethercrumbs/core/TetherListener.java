package com.aidandevelops.tethercrumbs.core;

import it.unimi.dsi.fastutil.ints.IntCollection;

/**
 * Hears what changes in a {@link TetherSet}, so that whatever is derived from it (meshes, lights, packets) can be
 * brought up to date. Callbacks may read the set but must not change it.
 *
 * <p>The two removal callbacks come just before the removal, while the pole and its links can still be read; all
 * others come after the whole change is complete.
 */
public interface TetherListener {
	/** A pole was added. Its distance is final: it is not repeated in {@link #distancesChanged}. */
	default void poleAdded(int id) {
	}

	/** A pole is about to go. Its links have been reported with {@link #linkRemoved} first. */
	default void poleRemoved(int id) {
	}

	default void linkAdded(int lowerId, int higherId) {
	}

	/** A link is about to go. */
	default void linkRemoved(int lowerId, int higherId) {
	}

	default void anchorChanged(int id, boolean anchor) {
	}

	default void markChanged(int id) {
	}

	/**
	 * The path distance of these poles changed, in blocks or in links, which affects every link that ends at them.
	 *
	 * @param ids each pole once, in no particular order; valid only during the call
	 */
	default void distancesChanged(IntCollection ids) {
	}
}
