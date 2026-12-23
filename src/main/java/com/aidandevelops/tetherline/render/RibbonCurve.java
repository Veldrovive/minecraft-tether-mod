package com.aidandevelops.tetherline.render;

/** The shape of a link: a parabola that droops below the straight line between its ends. */
public final class RibbonCurve {
	private RibbonCurve() {
	}

	public static int segments(double length) {
		return Math.clamp((long) Math.ceil(length / TetherStyle.BLOCKS_PER_SEGMENT), TetherStyle.MIN_SEGMENTS,
				TetherStyle.MAX_SEGMENTS);
	}

	/** Droop at the middle of a link, in blocks. */
	public static double sag(double length, int droopPercent) {
		return Math.min(length, TetherStyle.MAX_DROOPING_LENGTH) * droopPercent / 100.0;
	}

	/** Height relative to the straight line, at {@code t} from 0 to 1 along the link. */
	public static double offset(double sag, double t) {
		return -4.0 * sag * t * (1.0 - t);
	}

	/** Derivative of {@link #offset} with respect to {@code t}. */
	public static double slope(double sag, double t) {
		return -4.0 * sag * (1.0 - 2.0 * t);
	}
}
