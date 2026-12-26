package com.aidandevelops.tethercrumbs.core;

/**
 * Where a certain point of a pole is, relative to the lowest corner of its cell, by the ordinal of its {@link Mount}.
 * Tables, so that going through many poles costs a look-up each and nothing is worked out.
 */
final class PolePoints {
	static final PolePoints BASES = new PolePoints(0.0);
	/**
	 * Heights are less {@link PolePosition#HEAD_HEIGHT}, which every head has in common: so the numbers for a pole on a
	 * floor are exact, and with them the distances between such poles.
	 */
	static final PolePoints HEADS = new PolePoints(PolePosition.HEAD_HEIGHT);

	final double[] x = new double[Mount.count()];
	final double[] y = new double[Mount.count()];
	final double[] z = new double[Mount.count()];
	/** How far from the base a point can be on any axis, compared with that of a pole on a floor. */
	final double reach;

	/** @param out how far the point is from the base */
	private PolePoints(double out) {
		reach = 2 * out;
		for (int i = 0; i < Mount.count(); i++) {
			Mount mount = Mount.of(i);
			x[i] = base(mount.x) + mount.x * out;
			y[i] = base(mount.y) + (mount.y - 1) * out;
			z[i] = base(mount.z) + mount.z * out;
		}
	}

	/** Place of the base on one axis: the middle of the cell, unless the pole points along the axis. */
	private static double base(int direction) {
		return (1 - direction) / 2.0;
	}
}
