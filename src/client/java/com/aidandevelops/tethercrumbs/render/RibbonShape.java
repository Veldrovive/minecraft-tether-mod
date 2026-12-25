package com.aidandevelops.tethercrumbs.render;

import java.nio.BufferOverflowException;
import java.nio.ByteBuffer;
import java.util.function.DoubleToIntFunction;

/** How a ribbon is written as quads, which {@code ribbon.vsh} turns to face the camera. */
final class RibbonShape {
	/**
	 * Position (3 floats), tangent and side (4 bytes), path distance (1 float), hop distance (1 float), light (2 bytes), hop
	 * direction (1 short), place on the link as a fraction of its length (1 short), length (1 short, see {@link
	 * #MAX_LENGTH}).
	 */
	static final int VERTEX_BYTES = 32;
	static final int MAX_VERTICES = TetherLook.MAX_SEGMENTS * CellGeometry.VERTICES_PER_QUAD;

	private static final int SIDE_OFFSET = 15;
	private static final float SIGNED_BYTE_MAX = 127.0F;
	private static final byte LEFT = signedByte(-1);
	private static final byte RIGHT = signedByte(1);
	private static final float SIGNED_SHORT_MAX = 32767.0F;
	private static final float UNSIGNED_SHORT_MAX = 65535.0F;
	/**
	 * What the greatest short stands for as a length, in blocks; {@code ribbon.vsh} has the same. Twice the longest link,
	 * because the ribbon to the player can be longer for a moment.
	 */
	static final double MAX_LENGTH = 96.0;

	private RibbonShape() {
	}

	static int vertices(int segments) {
		return segments * CellGeometry.VERTICES_PER_QUAD;
	}

	/**
	 * Writes a ribbon between two points, given relative to the mesh's origin: as many vertices as {@link #vertices} says.
	 *
	 * @param segments from {@link RibbonCurve#segments}. Not worked out here, because whoever made room for the vertices has
	 *     counted them, and the length between points relative to an origin can differ from the one in the world by its last bit
	 * @param fromDistance path distance at the first point, or {@code UNREACHABLE}
	 * @param fromHops {@link RibbonWaves#hopDistance} at the first point; without meaning if the distance is {@code UNREACHABLE}
	 * @param toDistance path distance at the second point, or {@code UNREACHABLE}
	 * @param toHops as {@code fromHops}, at the second point
	 * @param droopPercent as in the settings
	 * @param light packed light by {@code t} from 0 to 1 along the ribbon, as from a {@link LightSource}
	 */
	static void write(ByteBuffer out, int segments, double fromX, double fromY, double fromZ, double fromDistance, double fromHops,
			double toX, double toY, double toZ, double toDistance, double toHops, int droopPercent,
			DoubleToIntFunction light) {
		double dx = toX - fromX;
		double dy = toY - fromY;
		double dz = toZ - fromZ;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double sag = RibbonCurve.sag(length, droopPercent);
		double fold = RibbonWaves.fold(fromDistance, toDistance, length);
		short shortLength = unsignedShort(length / MAX_LENGTH);
		if (out.remaining() < vertices(segments) * VERTEX_BYTES) {
			throw new BufferOverflowException();
		}
		int start = out.position();
		// Both quads at a joint use the tangent of the curve there, so the strip has no gaps when it bends: up to four
		// vertices that differ only in their side.
		for (int joint = 0; joint <= segments; joint++) {
			double t = (double) joint / segments;
			double slope = dy + RibbonCurve.slope(sag, t);
			double tangentLength = Math.sqrt(dx * dx + slope * slope + dz * dz);
			// The last corner of the quad before the joint, or the first of the one after it: these two are on the same side.
			int vertex = start + (joint * CellGeometry.VERTICES_PER_QUAD - (joint == 0 ? 0 : 1)) * VERTEX_BYTES;

			out.position(vertex);
			out.putFloat((float) (fromX + dx * t));
			out.putFloat((float) (fromY + dy * t + RibbonCurve.offset(sag, t)));
			out.putFloat((float) (fromZ + dz * t));
			out.put(signedByte(dx / tangentLength));
			out.put(signedByte(slope / tangentLength));
			out.put(signedByte(dz / tangentLength));
			out.put(LEFT);
			out.putFloat((float) RibbonWaves.pathDistance(fromDistance, toDistance, length, length * t));
			out.putFloat((float) RibbonWaves.hopDistance(fromHops, toHops, fold, t));
			LightSource.writeBytes(out, light.applyAsInt(t));
			out.putShort(signedShort(RibbonWaves.hopDirection(fold, t)));
			// Exactly 0 and 1 at the ends. Unlike the distances this only ever grows, so the pattern of a rope or a chain can go
			// by it.
			out.putShort(unsignedShort(t));
			out.putShort(shortLength);

			if (joint > 0) {
				copy(out, vertex, vertex - VERTEX_BYTES, RIGHT);
			}
			if (joint > 0 && joint < segments) {
				copy(out, vertex, vertex + VERTEX_BYTES, LEFT);
			}
			if (joint < segments) {
				int first = start + joint * CellGeometry.VERTICES_PER_QUAD * VERTEX_BYTES;
				copy(out, vertex, first + VERTEX_BYTES, RIGHT);
			}
		}
		out.position(start + vertices(segments) * VERTEX_BYTES);
	}

	/** Writes a vertex that is there already once more, for a side. */
	private static void copy(ByteBuffer out, int from, int to, byte side) {
		for (int offset = 0; offset < VERTEX_BYTES; offset += Long.BYTES) {
			out.putLong(to + offset, out.getLong(from + offset));
		}
		out.put(to + SIDE_OFFSET, side);
	}

	private static byte signedByte(double unit) {
		return (byte) Math.round(unit * SIGNED_BYTE_MAX);
	}

	private static short signedShort(double unit) {
		return (short) Math.round(unit * SIGNED_SHORT_MAX);
	}

	private static short unsignedShort(double fraction) {
		return (short) Math.round(Math.clamp(fraction, 0.0, 1.0) * UNSIGNED_SHORT_MAX);
	}
}
