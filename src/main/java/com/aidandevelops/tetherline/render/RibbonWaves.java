package com.aidandevelops.tetherline.render;

/** The clock of the dimming bands. Where a band is on a ribbon is worked out in {@code ribbon.fsh}. */
public final class RibbonWaves {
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
}
