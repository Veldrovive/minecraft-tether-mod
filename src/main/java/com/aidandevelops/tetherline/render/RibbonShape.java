package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;

/** How a ribbon is written as quads, which {@code ribbon.vsh} turns to face the camera. */
final class RibbonShape {
	/** Position (3 floats), tangent and side (4 bytes), path distance (1 float). */
	static final int VERTEX_BYTES = 20;
	static final int MAX_VERTICES = TetherStyle.MAX_SEGMENTS * CellGeometry.VERTICES_PER_QUAD;

	private static final float SIGNED_BYTE_MAX = 127.0F;

	private RibbonShape() {
	}

	static int vertices(double length) {
		return RibbonCurve.segments(length) * CellGeometry.VERTICES_PER_QUAD;
	}

	/**
	 * Writes a ribbon between two points, given relative to the mesh's origin.
	 *
	 * @param fromDistance path distance at the first point, or {@code UNREACHABLE}
	 * @param toDistance path distance at the second point, or {@code UNREACHABLE}
	 * @param droopPercent as in the settings
	 */
	static void write(ByteBuffer out, double fromX, double fromY, double fromZ, double fromDistance,
			double toX, double toY, double toZ, double toDistance, int droopPercent) {
		double dx = toX - fromX;
		double dy = toY - fromY;
		double dz = toZ - fromZ;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double sag = RibbonCurve.sag(length, droopPercent);
		int segments = RibbonCurve.segments(length);
		// Both quads at a joint use the tangent of the curve there, so the strip has no gaps when it bends.
		for (int corner = 0; corner < segments * CellGeometry.VERTICES_PER_QUAD; corner++) {
			int cornerOfQuad = corner % CellGeometry.VERTICES_PER_QUAD;
			int joint = corner / CellGeometry.VERTICES_PER_QUAD + (cornerOfQuad >= 2 ? 1 : 0);
			int side = cornerOfQuad == 1 || cornerOfQuad == 2 ? 1 : -1;
			double t = (double) joint / segments;
			double slope = dy + RibbonCurve.slope(sag, t);
			double tangentLength = Math.sqrt(dx * dx + slope * slope + dz * dz);

			out.putFloat((float) (fromX + dx * t));
			out.putFloat((float) (fromY + dy * t + RibbonCurve.offset(sag, t)));
			out.putFloat((float) (fromZ + dz * t));
			out.put(signedByte(dx / tangentLength));
			out.put(signedByte(slope / tangentLength));
			out.put(signedByte(dz / tangentLength));
			out.put(signedByte(side));
			out.putFloat((float) RibbonWaves.pathDistance(fromDistance, toDistance, length, length * t));
		}
	}

	private static byte signedByte(double unit) {
		return (byte) Math.round(unit * SIGNED_BYTE_MAX);
	}
}
