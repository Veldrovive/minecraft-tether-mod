package com.aidandevelops.tethercrumbs.core;

/**
 * Where a certain point of a pole is, relative to its block and its height, for every packed mount of a
 * {@link PolePosition}. Tables, so that going through many poles costs a look-up each and nothing is worked out.
 */
final class PolePoints {
	static final PolePoints BASES = new PolePoints(0.0);
	/**
	 * Heights are less {@link PolePosition#HEAD_HEIGHT}, which every head has in common: so the numbers for a pole on a
	 * floor are exact, and with them the distances between such poles.
	 */
	static final PolePoints HEADS = new PolePoints(PolePosition.HEAD_HEIGHT);

	final double[] x;
	final double[] y;
	final double[] z;
	/** How far from the base a point can be on any axis, compared with that of a pole on a floor. */
	final double reach;

	/** @param out how far the point is from the base */
	private PolePoints(double out) {
		int size = Byte.MAX_VALUE + 1;
		x = new double[size];
		y = new double[size];
		z = new double[size];
		reach = 2 * out;
		for (int packed = 0; packed < size; packed++) {
			if (PolePosition.isPackedMount((byte) packed)) {
				PolePosition pole = PolePosition.of(0, 0, 0, (byte) packed);
				Mount mount = pole.mount();
				x[packed] = onSurface(mount.x, pole.inset()) + mount.x * out;
				y[packed] = (mount.y - 1) * out;
				z[packed] = onSurface(mount.z, pole.inset()) + mount.z * out;
			}
		}
	}

	/** Place of the base within the block on one sideways axis: its middle, unless the pole points along the axis. */
	private static double onSurface(int direction, int inset) {
		return switch (direction) {
			case 1 -> 1.0 - inset / 16.0;
			case -1 -> inset / 16.0;
			default -> 0.5;
		};
	}
}
