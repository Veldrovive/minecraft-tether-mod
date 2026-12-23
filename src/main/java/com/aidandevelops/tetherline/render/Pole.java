package com.aidandevelops.tetherline.render;

/** A pole to draw, by the centre of its foot. */
public record Pole(double x, double y, double z, boolean anchor) {
	/** Height at which ribbons attach. */
	public double headY() {
		return y + PoleShape.headHeight(anchor);
	}
}
