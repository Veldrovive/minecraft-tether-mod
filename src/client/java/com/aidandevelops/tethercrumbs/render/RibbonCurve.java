package com.aidandevelops.tethercrumbs.render;

/** The shape of a link: a parabola that droops below the straight line between its ends. */
final class RibbonCurve {
	private RibbonCurve() {
	}

	static int segments(double length) {
		return Math.clamp((long) Math.ceil(length / TetherLook.BLOCKS_PER_SEGMENT), TetherLook.MIN_SEGMENTS,
				TetherLook.MAX_SEGMENTS);
	}

	/** Droop at the middle of a link, in blocks. */
	static double sag(double length, int droopPercent) {
		return Math.min(length, TetherLook.MAX_DROOPING_LENGTH) * droopPercent / 100.0;
	}

	/** Height relative to the straight line, at {@code t} from 0 to 1 along the link. */
	static double offset(double sag, double t) {
		return -4.0 * sag * t * (1.0 - t);
	}

	/** Derivative of {@link #offset} with respect to {@code t}. */
	static double slope(double sag, double t) {
		return -4.0 * sag * (1.0 - 2.0 * t);
	}
}
