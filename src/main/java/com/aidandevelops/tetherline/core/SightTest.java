package com.aidandevelops.tetherline.core;

/**
 * Tells whether the straight line between two pole heads is free of blocks. The game backs it with a block raycast.
 * It is called from inside a query on a {@link TetherSet}, so it must not use that set.
 */
@FunctionalInterface
public interface SightTest {
	boolean clear(double ax, double ay, double az, double bx, double by, double bz);
}
