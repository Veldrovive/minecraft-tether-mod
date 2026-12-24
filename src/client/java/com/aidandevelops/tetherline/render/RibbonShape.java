package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;
import java.util.function.DoubleToIntFunction;

/** How a ribbon is written as quads, which {@code ribbon.vsh} turns to face the camera. */
final class RibbonShape {
	/**
	 * Position (3 floats), tangent (3 bytes), side and freedom to wiggle (1 byte, see {@link #sideAndFreedom}), path
	 * distance (1 float), light (2 bytes), slope of the freedom (1 byte), direction of the path distance (1 byte), along
	 * (1 float).
	 */
	static final int VERTEX_BYTES = 28;
	static final int MAX_VERTICES = TetherLook.MAX_SEGMENTS * CellGeometry.VERTICES_PER_QUAD;

	private static final float SIGNED_BYTE_MAX = 127.0F;
	/** Of the freedom, in the middle of the shortest link; {@code ribbon.vsh} has the same. */
	private static final double MAX_FREEDOM_SLOPE = Math.PI;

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
	 * @param light packed light by {@code t} from 0 to 1 along the ribbon, as from a {@link LightSource}
	 */
	static void write(ByteBuffer out, double fromX, double fromY, double fromZ, double fromDistance,
			double toX, double toY, double toZ, double toDistance, int droopPercent,
			DoubleToIntFunction light) {
		double dx = toX - fromX;
		double dy = toY - fromY;
		double dz = toZ - fromZ;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double sag = RibbonCurve.sag(length, droopPercent);
		int segments = RibbonCurve.segments(length);
		int lightedJoint = -1;
		int lightAtJoint = 0;
		// Both quads at a joint use the tangent of the curve there, so the strip has no gaps when it bends.
		for (int corner = 0; corner < segments * CellGeometry.VERTICES_PER_QUAD; corner++) {
			int cornerOfQuad = corner % CellGeometry.VERTICES_PER_QUAD;
			int joint = corner / CellGeometry.VERTICES_PER_QUAD + (cornerOfQuad >= 2 ? 1 : 0);
			int side = cornerOfQuad == 1 || cornerOfQuad == 2 ? 1 : -1;
			double t = (double) joint / segments;
			double along = length * t;
			double slope = dy + RibbonCurve.slope(sag, t);
			double tangentLength = Math.sqrt(dx * dx + slope * slope + dz * dz);

			out.putFloat((float) (fromX + dx * t));
			out.putFloat((float) (fromY + dy * t + RibbonCurve.offset(sag, t)));
			out.putFloat((float) (fromZ + dz * t));
			out.put(signedByte(dx / tangentLength));
			out.put(signedByte(slope / tangentLength));
			out.put(signedByte(dz / tangentLength));
			out.put(sideAndFreedom(side, RibbonWaves.freedom(length, along)));
			out.putFloat((float) RibbonWaves.pathDistance(fromDistance, toDistance, length, along));
			if (joint != lightedJoint) {
				lightedJoint = joint;
				lightAtJoint = light.applyAsInt(t);
			}
			LightSource.writeBytes(out, lightAtJoint);
			// Per block of the drooping line, as its tangent is.
			double alongPerBlock = length / tangentLength;
			out.put(signedByte(RibbonWaves.freedomSlope(length, along) * alongPerBlock / MAX_FREEDOM_SLOPE));
			out.put(signedByte(RibbonWaves.pathDirection(fromDistance, toDistance, length, along) * alongPerBlock));
			// Unlike the path distance this only ever grows, so the pattern of a rope or a chain can go by it.
			out.putFloat((float) along);
		}
	}

	/** The sign is the side of the strip. The size is the freedom, from 1 for none, as 0 would have no sign, to 127. */
	private static byte sideAndFreedom(int side, double freedom) {
		return (byte) (side * Math.round(1.0 + freedom * (SIGNED_BYTE_MAX - 1.0)));
	}

	private static byte signedByte(double unit) {
		return (byte) Math.round(Math.clamp(unit, -1.0, 1.0) * SIGNED_BYTE_MAX);
	}
}
