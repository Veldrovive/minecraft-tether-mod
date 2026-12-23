package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;

/** The boxes a pole is made of, and how they are written as position-and-colour quads. */
final class PoleShape {
	/** Position (3 floats) and colour (4 bytes). */
	static final int VERTEX_BYTES = 16;
	static final double MAX_RADIUS = 0.22;

	private static final int FACES_PER_BOX = 6;
	private static final int VERTICES_PER_FACE = 4;
	private static final double ANCHOR_EXTRA_HEIGHT = 0.6;
	private static final double POST_TOP = 0.74;
	private static final double BAND_BOTTOM = 0.79;
	private static final double BAND_TOP = 0.93;

	/**
	 * Heights are for an ordinary pole. An anchor's post is longer and carries the rest higher.
	 *
	 * @param glowing the same brightness on every side, as if it gave off light
	 */
	private record Box(double bottom, double top, double radius, int color, int anchorColor, boolean glowing) {
		static Box dark(double bottom, double top, double radius, int color) {
			return new Box(bottom, top, radius, color, color, false);
		}
	}

	private static final Box POST = Box.dark(0.0, POST_TOP, 0.06, TetherStyle.POST_COLOR);
	private static final Box[] HEAD = {
			Box.dark(POST_TOP, BAND_BOTTOM, MAX_RADIUS, TetherStyle.HEAD_COLOR),
			new Box(BAND_BOTTOM, BAND_TOP, 0.14, TetherStyle.BAND_COLOR, TetherStyle.ANCHOR_BAND_COLOR, true),
			Box.dark(BAND_TOP, 1.0, 0.16, TetherStyle.HEAD_COLOR),
	};

	static final int VERTICES = (1 + HEAD.length) * FACES_PER_BOX * VERTICES_PER_FACE;

	private PoleShape() {
	}

	static double headHeight(boolean anchor) {
		return (BAND_BOTTOM + BAND_TOP) / 2.0 + extraHeight(anchor);
	}

	static double height(boolean anchor) {
		return 1.0 + extraHeight(anchor);
	}

	private static double extraHeight(boolean anchor) {
		return anchor ? ANCHOR_EXTRA_HEIGHT : 0.0;
	}

	/** Writes a pole whose foot is at the given position, relative to the mesh's origin. */
	static void write(ByteBuffer out, double x, double y, double z, boolean anchor) {
		double extra = extraHeight(anchor);
		writeBox(out, x, y, z, POST.bottom, POST.top + extra, POST, anchor);
		for (Box box : HEAD) {
			writeBox(out, x, y, z, box.bottom + extra, box.top + extra, box, anchor);
		}
	}

	private static void writeBox(ByteBuffer out, double x, double y, double z, double bottom, double top, Box box,
			boolean anchor) {
		int color = anchor ? box.anchorColor : box.color;
		float x0 = (float) (x - box.radius);
		float x1 = (float) (x + box.radius);
		float y0 = (float) (y + bottom);
		float y1 = (float) (y + top);
		float z0 = (float) (z - box.radius);
		float z1 = (float) (z + box.radius);

		// Vanilla's fixed shading per face direction, so the flat colours still read as solid boxes.
		vertex(out, x0, y1, z0, color);
		vertex(out, x0, y1, z1, color);
		vertex(out, x1, y1, z1, color);
		vertex(out, x1, y1, z0, color);
		int down = box.glowing ? color : shade(color, 0.5);
		vertex(out, x0, y0, z1, down);
		vertex(out, x0, y0, z0, down);
		vertex(out, x1, y0, z0, down);
		vertex(out, x1, y0, z1, down);
		int northSouth = box.glowing ? color : shade(color, 0.8);
		vertex(out, x1, y1, z0, northSouth);
		vertex(out, x1, y0, z0, northSouth);
		vertex(out, x0, y0, z0, northSouth);
		vertex(out, x0, y1, z0, northSouth);
		vertex(out, x0, y1, z1, northSouth);
		vertex(out, x0, y0, z1, northSouth);
		vertex(out, x1, y0, z1, northSouth);
		vertex(out, x1, y1, z1, northSouth);
		int eastWest = box.glowing ? color : shade(color, 0.6);
		vertex(out, x0, y1, z0, eastWest);
		vertex(out, x0, y0, z0, eastWest);
		vertex(out, x0, y0, z1, eastWest);
		vertex(out, x0, y1, z1, eastWest);
		vertex(out, x1, y1, z1, eastWest);
		vertex(out, x1, y0, z1, eastWest);
		vertex(out, x1, y0, z0, eastWest);
		vertex(out, x1, y1, z0, eastWest);
	}

	private static int shade(int color, double factor) {
		int red = (int) ((color >> 16 & 0xFF) * factor);
		int green = (int) ((color >> 8 & 0xFF) * factor);
		int blue = (int) ((color & 0xFF) * factor);
		return red << 16 | green << 8 | blue;
	}

	private static void vertex(ByteBuffer out, float x, float y, float z, int color) {
		out.putFloat(x).putFloat(y).putFloat(z);
		out.put((byte) (color >> 16)).put((byte) (color >> 8)).put((byte) color).put((byte) 0xFF);
	}
}
