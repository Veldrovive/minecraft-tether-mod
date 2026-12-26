package com.aidandevelops.tethercrumbs.core;

/**
 * Where a pole stands and which way it points: the one place that knows where its base and its head are.
 *
 * <p>A new pole takes one cell of the block grid, see {@link #inCell}. Poles from before that was so can be at any height, to
 * a sixteenth of a block, and on a wall as far into the block as its surface was: 0 for a full block, 7 for a glass pane.
 *
 * @param blockX      with {@code blockZ}, the block column; for a wall, that of the block the pole is fixed to
 * @param ySixteenths height of the base, in sixteenths of a block
 * @param inset       only for a wall: how far its surface is behind the block's own side, in sixteenths, 0 to 15
 */
public record PolePosition(int blockX, int ySixteenths, int blockZ, Mount mount, int inset) {
	/**
	 * Lines are tied this far from a pole's base, in blocks, on anchors too: at the middle of the drawn pole's bright band.
	 * Lines of sight and link lengths are measured between these points, the heads.
	 */
	public static final double HEAD_HEIGHT = 0.86;

	/** In a block. */
	private static final int SIXTEENTHS = 16;
	private static final int INSET_SHIFT = 3;
	private static final int MOUNT_MASK = (1 << INSET_SHIFT) - 1;
	static final int MAX_INSET = 15;

	public PolePosition {
		if (inset < 0 || inset > (mount.isWall() ? MAX_INSET : 0)) {
			throw new IllegalArgumentException("Invalid inset for " + mount + ": " + inset);
		}
	}

	public static PolePosition onFloor(int blockX, int ySixteenths, int blockZ) {
		return new PolePosition(blockX, ySixteenths, blockZ, Mount.FLOOR, 0);
	}

	/**
	 * A pole that takes a cell of the block grid: its base is in the middle of the cell's bottom, of its top, or of the side
	 * that is against the wall.
	 */
	public static PolePosition inCell(int cellX, int cellY, int cellZ, Mount mount) {
		int height = switch (mount) {
			case FLOOR -> 0;
			case CEILING -> SIXTEENTHS;
			case NORTH, SOUTH, WEST, EAST -> SIXTEENTHS / 2;
		};
		return new PolePosition(cellX - mount.x, cellY * SIXTEENTHS + height, cellZ - mount.z, mount, 0);
	}

	/**
	 * @param packedMount from {@link #packedMount()}
	 * @throws IllegalArgumentException if it is not a value of that
	 */
	public static PolePosition of(int blockX, int ySixteenths, int blockZ, byte packedMount) {
		if (!isPackedMount(packedMount)) {
			throw new IllegalArgumentException("Not a mount: " + packedMount);
		}
		return new PolePosition(blockX, ySixteenths, blockZ, Mount.of(packedMount & MOUNT_MASK),
				packedMount >> INSET_SHIFT);
	}

	/** Mount and inset in one byte, which is 0 for every pole on a floor. */
	public byte packedMount() {
		return (byte) (mount.ordinal() | inset << INSET_SHIFT);
	}

	/** Whether a byte from outside stands for a mount and an inset that go together. */
	static boolean isPackedMount(byte value) {
		int mount = value & MOUNT_MASK;
		return value >= 0 && mount < Mount.count() && (value <= MOUNT_MASK || Mount.of(mount).isWall());
	}

	/**
	 * An order of positions, for where one of two poles must come first and that must not depend on which was there first.
	 * No two poles have the same.
	 */
	static int compare(int ax, int ay, int az, byte aMount, int bx, int by, int bz, byte bMount) {
		if (ax != bx) {
			return Integer.compare(ax, bx);
		}
		if (ay != by) {
			return Integer.compare(ay, by);
		}
		return az != bz ? Integer.compare(az, bz) : Byte.compare(aMount, bMount);
	}

	/**
	 * With {@link #cellY} and {@link #cellZ} the cell of the block grid that the pole is in, wherever it stands: the one with
	 * the point that is a thirty-second of a block out from its base.
	 */
	public int cellX() {
		return inset == 0 ? blockX + mount.x : blockX;
	}

	public int cellY() {
		return Math.floorDiv(mount == Mount.CEILING ? ySixteenths - 1 : ySixteenths, SIXTEENTHS);
	}

	public int cellZ() {
		return inset == 0 ? blockZ + mount.z : blockZ;
	}

	public boolean isInCell(int x, int y, int z) {
		return cellX() == x && cellY() == y && cellZ() == z;
	}

	/** Whether it stands as {@link #inCell} says, as every new pole does. */
	public boolean isOnGrid() {
		return equals(inCell(cellX(), cellY(), cellZ(), mount));
	}

	public double baseX() {
		return blockX + PolePoints.BASES.x[packedMount()];
	}

	public double baseY() {
		return ySixteenths / 16.0;
	}

	public double baseZ() {
		return blockZ + PolePoints.BASES.z[packedMount()];
	}

	public double headX() {
		return blockX + PolePoints.HEADS.x[packedMount()];
	}

	public double headY() {
		return baseY() + PolePoints.HEADS.y[packedMount()] + HEAD_HEIGHT;
	}

	public double headZ() {
		return blockZ + PolePoints.HEADS.z[packedMount()];
	}
}
