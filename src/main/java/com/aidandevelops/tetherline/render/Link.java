package com.aidandevelops.tetherline.render;

/**
 * A ribbon to draw between the heads of two poles.
 *
 * @param fromDistance path distance from {@code from} to the anchor, in blocks
 * @param toDistance path distance from {@code to} to the anchor, in blocks
 */
public record Link(Pole from, Pole to, double fromDistance, double toDistance) {
	public double length() {
		double dx = to.x() - from.x();
		double dy = to.headY() - from.headY();
		double dz = to.z() - from.z();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
