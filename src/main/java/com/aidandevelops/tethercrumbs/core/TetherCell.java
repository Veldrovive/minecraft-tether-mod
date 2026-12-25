package com.aidandevelops.tethercrumbs.core;

/**
 * The cubic cells poles are grouped by, each named by a long that packs its three cell coordinates. A pole belongs
 * to the cell its block and the height of its base are in, a link to the cell of its endpoint with the lower id.
 *
 * <p>Keys are unique within 67 million blocks of the origin sideways and 16 million up and down.
 */
public final class TetherCell {
	/** Edge length in blocks. */
	public static final int SIZE = 32;
	private static final int SIZE_BITS = 5;
	/** Heights are in sixteenths of a block. */
	private static final int HEIGHT_BITS = SIZE_BITS + 4;

	private TetherCell() {
	}

	/** The cell of a pole at this position. */
	public static long containing(int blockX, int ySixteenths, int blockZ) {
		return key(blockX >> SIZE_BITS, ySixteenths >> HEIGHT_BITS, blockZ >> SIZE_BITS);
	}

	/** The cell whose lowest corner is at these coordinates times {@link #SIZE}. */
	public static long key(int cellX, int cellY, int cellZ) {
		return (cellX & 0x3FFFFFL) << 42 | (cellY & 0xFFFFFL) << 22 | cellZ & 0x3FFFFFL;
	}

	public static int x(long key) {
		return (int) (key >> 42);
	}

	public static int y(long key) {
		return (int) (key << 22 >> 44);
	}

	public static int z(long key) {
		return (int) (key << 42 >> 42);
	}
}
