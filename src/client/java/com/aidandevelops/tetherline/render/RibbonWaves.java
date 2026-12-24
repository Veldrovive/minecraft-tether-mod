package com.aidandevelops.tetherline.render;

import com.aidandevelops.tetherline.core.TetherSet;

/**
 * What the CPU works out for the waves, of dimming or of the wiggle: the distance to the anchor at each point of a
 * ribbon, in blocks for the dimming and in links for the wiggle. Their clock is {@link WaveClock}. Where
 * a wave is on the ribbon is worked out from them in {@code waves.glsl} and {@code ribbon.vsh}.
 */
public final class RibbonWaves {
	/** In place of a path distance: no anchor can be reached, so no waves. The shader takes any negative value so. */
	public static final double STEADY = -1.0;

	/** How far to each side of a fold the hop distance is rounded off, as a fraction of the link: the line has no corner there. */
	private static final double FOLD_ROUNDING = 0.25;
	/** In blocks. A link at least this long wiggles by the full height; {@code ribbon.vsh} has the same. */
	private static final double FULL_HEIGHT_LENGTH = 12.0;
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
	 * Where on a link the path distance stops growing and starts to shrink, as a fraction of its length from the first end.
	 *
	 * @return 1 if the distance only grows, 0 if it only shrinks or no anchor can be reached
	 */
	public static double fold(double fromDistance, double toDistance, double length) {
		if (fromDistance == TetherSet.UNREACHABLE) {
			return 0.0;
		}
		return Math.clamp((toDistance - fromDistance + length) / 2.0 / length, 0.0, 1.0);
	}

	/**
	 * Distance to the nearest anchor at a point of a link, counted in links: a whole number at a pole, that of its hops, and
	 * a fraction on the way to the next. Every link counts for 1, however long it is, so waves that go by this pass from
	 * one link into the next. Where the path distance folds, this does too. The two ends may then not agree on the
	 * height of the peak; the higher one counts, which puts the lower end off its pole's whole number.
	 *
	 * @param fromHops as {@link TetherSet#hops}, at one end; only counts if an anchor can be reached from there
	 * @param toHops the same at the other end
	 * @param fold as {@link #fold}
	 * @param place from 0 at the first end to 1 at the other
	 */
	public static double hopDistance(double fromHops, double toHops, double fold, double place) {
		double peak = Math.max(fromHops + fold, toHops + 1 - fold);
		double fromFold = Math.abs(place - fold);
		double rounding = foldRounding(fold);
		// Within the rounding a parabola that meets the straight lines with their slope.
		return peak - (fromFold < rounding ? (fromFold * fromFold / rounding + rounding) / 2.0 : fromFold);
	}

	/** How fast the hop distance grows with the place: 1, or -1 where it shrinks, and in between where it is rounded. */
	public static double hopDirection(double fold, double place) {
		double pastFold = place - fold;
		double rounding = foldRounding(fold);
		return Math.abs(pastFold) < rounding ? -pastFold / rounding : pastFold < 0.0 ? 1.0 : -1.0;
	}

	/**
	 * How far the wiggle lifts a point of a link, in blocks: the same as {@code wiggle()} in {@code ribbon.vsh}, for what is
	 * fastened to a line. A test runs the shader's text and compares.
	 *
	 * @param length of the link, in blocks
	 * @param height the greatest lift of a long link, in blocks
	 * @param waveLength in links
	 * @param phase as from {@link #advance}
	 */
	public static double lift(double place, double length, double hopDistance, double height, double waveLength,
			double phase) {
		return height * Math.min(length / FULL_HEIGHT_LENGTH, 1.0) * Math.sin(Math.PI * place)
				* Math.sin(2.0 * Math.PI * (hopDistance / waveLength + phase));
	}

	/** Never past an end of the link, so that nothing is rounded if there is no fold between them. */
	private static double foldRounding(double fold) {
		return Math.min(FOLD_ROUNDING, Math.min(fold, 1.0 - fold));
	}
}
