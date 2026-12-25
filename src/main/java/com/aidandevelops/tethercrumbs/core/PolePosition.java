package com.aidandevelops.tethercrumbs.core;

/**
 * Where a pole stands and which way it points: the one place that knows where its base and its head are.
 *
 * <p>On a floor or a ceiling the base is at the centre of the block column. On a wall it is centred on the block
 * sideways, at any height, and as far into the block as the wall's surface is: 0 for a full block, 7 for a glass pane.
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
