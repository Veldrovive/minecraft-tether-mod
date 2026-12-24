package com.aidandevelops.tetherline.render;

/** How a line shows the direction to the nearest anchor. */
public enum WaveAnimation {
	/** Whichever suits the style. */
	AUTO,
	/** Darker bands run along a line that keeps still. */
	DIMMING,
	/** A line that keeps its brightness sways up and down, in long waves that run along it. */
	WIGGLE;

	/** @return what this choice comes to with a style: never {@link #AUTO} */
	public WaveAnimation inForce(TetherStyle style) {
		if (this != AUTO) {
			return this;
		}
		// A line that gives off light can dim. One of rope or iron can only move.
		return style.lit ? WIGGLE : DIMMING;
	}
}
