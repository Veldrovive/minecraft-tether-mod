package com.aidandevelops.tetherline.client;

import it.unimi.dsi.fastutil.ints.IntList;

import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.render.PoleShape;

/** Finds the pole someone is looking at. Poles are not entities or blocks, so the game cannot tell. */
final class PolePicker {
	/** A pole is taken to be this much wider on each side than it is drawn, because it is a thin thing to aim at. */
	private static final double MARGIN = 0.08;
	private static final double RADIUS = PoleShape.MAX_RADIUS + MARGIN;

	private PolePicker() {
	}

	/**
	 * The first pole on a line of sight. Not one whose box the eye is in, such as that of an anchor just placed where
	 * someone sneaks: it is all around them and not in front.
	 *
	 * @param dx with {@code dy} and {@code dz}, the direction, of length 1
	 * @param reach how far to look, in blocks
	 * @return its id, or {@link TetherSet#NO_POLE}
	 */
	static int pick(TetherSet set, double x, double y, double z, double dx, double dy, double dz, double reach) {
		IntList near = set.nearestPoles(x, y, z, reach + PoleShape.height(true) + RADIUS, Integer.MAX_VALUE);
		int picked = TetherSet.NO_POLE;
		double pickedDistance = reach;
		for (int i = 0; i < near.size(); i++) {
			int id = near.getInt(i);
			double bottom = set.ySixteenths(id) / 16.0;
			double distance = distanceToBox(x, y, z, dx, dy, dz, set.blockX(id) + 0.5, bottom,
					bottom + PoleShape.height(set.isAnchor(id)), set.blockZ(id) + 0.5);
			if (distance <= pickedDistance) {
				picked = id;
				pickedDistance = distance;
			}
		}
		return picked;
	}

	/** Distance along a ray to a pole's box: infinite if the ray misses it or starts inside. */
	private static double distanceToBox(double x, double y, double z, double dx, double dy, double dz,
			double centreX, double bottom, double top, double centreZ) {
		double enter = Math.max(enter(x, dx, centreX - RADIUS, centreX + RADIUS),
				Math.max(enter(y, dy, bottom, top), enter(z, dz, centreZ - RADIUS, centreZ + RADIUS)));
		double leave = Math.min(leave(x, dx, centreX - RADIUS, centreX + RADIUS),
				Math.min(leave(y, dy, bottom, top), leave(z, dz, centreZ - RADIUS, centreZ + RADIUS)));
		return enter <= leave && enter >= 0.0 ? enter : Double.POSITIVE_INFINITY;
	}

	/** Where a ray enters the space between two parallel planes: on one axis, as a distance along the ray. */
	private static double enter(double from, double direction, double low, double high) {
		if (direction == 0.0) {
			return from >= low && from <= high ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
		}
		return Math.min((low - from) / direction, (high - from) / direction);
	}

	private static double leave(double from, double direction, double low, double high) {
		if (direction == 0.0) {
			return Double.POSITIVE_INFINITY;
		}
		return Math.max((low - from) / direction, (high - from) / direction);
	}
}
