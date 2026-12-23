package com.aidandevelops.tetherline.render;

import com.aidandevelops.tetherline.core.TetherSet;

/**
 * What the CPU works out for the dimming bands: their clock, and the path distance at each point of a ribbon. Where a
 * band is on the ribbon is worked out from the two in {@code ribbon.fsh}.
 */
public final class RibbonWaves {
	/** In place of a path distance: no anchor can be reached, so no bands. The shader takes any negative value so. */
	public static final double STEADY = -1.0;

	private static final double NANOS_PER_SECOND = 1.0e9;

	private RibbonWaves() {
	}

	/**
	 * How far the pattern has moved toward the anchor, as a fraction of the spacing. Wrapping here, in double
	 * precision, keeps the motion smooth however long the game has been running and whatever the speed and spacing.
	 */
	public static float phase(long nanos, double speed, double spacing) {
		double cycles = nanos / NANOS_PER_SECOND * speed / spacing;
		return (float) (cycles - Math.floor(cycles));
	}

	/**
	 * Path distance at a point of a link: by way of whichever end is the shorter way to an anchor. Where the two ways
	 * are equally long the distance peaks, and the bands part there and run to both ends.
	 *
	 * @param fromDistance path distance at one end, or {@link TetherSet#UNREACHABLE}
	 * @param toDistance path distance at the other end, or {@link TetherSet#UNREACHABLE}
	 * @param along blocks from the first end
	 * @return never infinite; {@link #STEADY} if neither end reaches an anchor
	 */
	public static double pathDistance(double fromDistance, double toDistance, double length, double along) {
		double distance = Math.min(fromDistance + along, toDistance + length - along);
		return distance == TetherSet.UNREACHABLE ? STEADY : distance;
	}
}
