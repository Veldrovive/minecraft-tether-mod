package com.aidandevelops.tetherline.render;

import com.aidandevelops.tetherline.core.TetherSet;

/**
 * What the CPU works out for the waves, of dimming or of the wiggle: their clock, and the path distance at each point of a
 * ribbon. Where a wave is on the ribbon is worked out from the two in {@code waves.glsl}.
 */
public final class RibbonWaves {
	/** In place of a path distance: no anchor can be reached, so no waves. The shader takes any negative value so. */
	public static final double STEADY = -1.0;

	private static final double NANOS_PER_SECOND = 1.0e9;

	private RibbonWaves() {
	}

	/**
	 * Moves the pattern on. Its phase is how far it has come toward the anchor, as a fraction of the spacing. Going on
	 * from the phase before, rather than from a clock, keeps it from jumping when the speed or the spacing changes;
	 * wrapping it here, in double precision, keeps the motion smooth however long the game has been running.
	 *
	 * @param nanos the time since the phase before
	 * @return from 0 up to but not including 1
	 */
	public static double advance(double phase, long nanos, double speed, double spacing) {
		double moved = phase + nanos / NANOS_PER_SECOND * speed / spacing;
		return moved - Math.floor(moved);
	}

	/**
	 * Path distance at a point of a link: by way of whichever end is the shorter way to an anchor. Where the two ways
	 * are equally long the distance peaks, and the waves part there and run to both ends.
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

	/**
	 * Whether the path distance grows or shrinks on the way along a link.
	 *
	 * @return 1, -1, or 0 where it does neither: where it turns, which can be at an end, or if no anchor can be reached
	 */
	public static int pathDirection(double fromDistance, double toDistance, double length, double along) {
		return Double.compare(toDistance + length - along, fromDistance + along);
	}

	/**
	 * How much of the wiggle there is at a point of a link: none at the poles, which hold the line, all of it from
	 * {@link TetherLook#WIGGLE_FADE} on, with no bend where it gets there.
	 *
	 * @param along blocks from the first end
	 */
	public static double freedom(double length, double along) {
		return Math.sin(fadeAngle(length, along));
	}

	/** Derivative of {@link #freedom} with respect to {@code along}. */
	public static double freedomSlope(double length, double along) {
		double slope = Math.cos(fadeAngle(length, along)) * Math.PI / 2.0 / fadeLength(length);
		return along <= length / 2.0 ? slope : -slope;
	}

	/** From 0 at a pole to a right angle where the line is free. */
	private static double fadeAngle(double length, double along) {
		return Math.min(1.0, Math.min(along, length - along) / fadeLength(length)) * Math.PI / 2.0;
	}

	private static double fadeLength(double length) {
		return Math.min(TetherLook.WIGGLE_FADE, length / 2.0);
	}
}
