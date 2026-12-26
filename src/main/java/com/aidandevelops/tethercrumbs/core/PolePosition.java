package com.aidandevelops.tethercrumbs.core;

/**
 * Where a pole stands and which way it points: the one place that knows where its base and its head are. A pole takes one
 * cell of the block grid, and its base is in the middle of the cell's bottom, of its top, or of the side that is against
 * the wall.
 *
 * @param cellX with {@code cellY} and {@code cellZ} the cell, not the block that the pole is fixed to
 */
public record PolePosition(int cellX, int cellY, int cellZ, Mount mount) {
	/**
	 * Lines are tied this far from a pole's base, in blocks, on anchors too: at the middle of the drawn pole's bright band.
	 * Lines of sight and link lengths are measured between these points, the heads.
	 */
	public static final double HEAD_HEIGHT = 0.735;

	public static PolePosition onFloor(int cellX, int cellY, int cellZ) {
		return new PolePosition(cellX, cellY, cellZ, Mount.FLOOR);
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
		return cellX + PolePoints.BASES.x[mount.ordinal()];
	}

	public double baseY() {
		return cellY + PolePoints.BASES.y[mount.ordinal()];
	}

	public double baseZ() {
		return cellZ + PolePoints.BASES.z[mount.ordinal()];
	}

	public double headX() {
		return cellX + PolePoints.HEADS.x[mount.ordinal()];
	}

	public double headY() {
		return cellY + PolePoints.HEADS.y[mount.ordinal()] + HEAD_HEIGHT;
	}

	public double headZ() {
		return cellZ + PolePoints.HEADS.z[mount.ordinal()];
	}
}
