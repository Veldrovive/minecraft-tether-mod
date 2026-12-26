package com.aidandevelops.tethercrumbs.crafted;

import java.util.UUID;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * Who is putting a pole's block into the world, for the block's own hook, which the game tells only of the block. Server
 * thread only.
 *
 * @param player null if it is no player, as with a command
 */
record Placer(@Nullable UUID player) {
	private static final Placer NOBODY = new Placer(null);
	private static Placer current = NOBODY;

	static Placer current() {
		return current;
	}

	/** @param placing puts the block there, and nothing else */
	<T> T during(Supplier<T> placing) {
		current = this;
		try {
			return placing.get();
		} finally {
			current = NOBODY;
		}
	}
}
