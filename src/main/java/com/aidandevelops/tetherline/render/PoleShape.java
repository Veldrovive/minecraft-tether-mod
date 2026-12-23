package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;

import com.aidandevelops.tetherline.core.TetherSet;

/** The boxes a pole is made of, and how they are written as position-and-colour quads. */
public final class PoleShape {
	/** Position (3 floats) and colour (4 bytes). */
	static final int VERTEX_BYTES = 16;
	public static final double MAX_RADIUS = 0.22;

	private static final int FACES_PER_BOX = 6;
	private static final double BAND_BOTTOM = TetherSet.HEAD_HEIGHT - 0.07;
	private static final double BAND_TOP = TetherSet.HEAD_HEIGHT + 0.07;
	private static final double POST_TOP = BAND_BOTTOM - 0.05;
	private static final double HEAD_TOP = BAND_TOP + 0.07;
	private static final double MAST_TOP = HEAD_TOP + 0.2;
	/** Well below the eyes of someone who has just placed it where they stand. */
	private static final double TIP_TOP = MAST_TOP + 0.12;

	/**
	 * @param color not used if glowing
	 * @param glowing the same brightness on every side, as if it gave off light, in the colour from the settings
	 */
	private record Box(double bottom, double top, double radius, int color, boolean glowing) {
		Box(double bottom, double top, double radius, int color) {
			this(bottom, top, radius, color, false);
		}

		static Box glowing(double bottom, double top, double radius) {
			return new Box(bottom, top, radius, 0, true);
		}
	}

	private static final Box POST = new Box(0.0, POST_TOP, 0.06, TetherStyle.POST_COLOR);
	private static final Box PLATE = new Box(POST_TOP, BAND_BOTTOM, MAX_RADIUS, TetherStyle.HEAD_COLOR);
	private static final Box BAND = Box.glowing(BAND_BOTTOM, BAND_TOP, 0.14);
	private static final Box CAP = new Box(BAND_TOP, HEAD_TOP, 0.16, TetherStyle.HEAD_COLOR);

	private static final Box[] POLE = {POST, PLATE, BAND, CAP};
	/** The same pole with a mast on top, so ribbons attach at the same height. */
	private static final Box[] ANCHOR = {
			POST, PLATE, BAND, CAP,
			new Box(HEAD_TOP, MAST_TOP, 0.04, TetherStyle.POST_COLOR),
			Box.glowing(MAST_TOP, TIP_TOP, 0.08),
	};

	private PoleShape() {
	}

	private static Box[] boxes(boolean anchor) {
		return anchor ? ANCHOR : POLE;
	}

	static int vertices(boolean anchor) {
		return boxes(anchor).length * FACES_PER_BOX * CellGeometry.VERTICES_PER_QUAD;
	}

	public static double height(boolean anchor) {
		return anchor ? TIP_TOP : HEAD_TOP;
	}

	/**
	 * Writes a pole whose foot is at the given position, relative to the mesh's origin.
	 *
	 * @param glowColor of the band, and of an anchor's tip
	 */
	static void write(ByteBuffer out, double x, double y, double z, boolean anchor, int glowColor) {
		for (Box box : boxes(anchor)) {
			writeBox(out, x, y, z, box, box.glowing ? glowColor : box.color);
		}
	}

	private static void writeBox(ByteBuffer out, double x, double y, double z, Box box, int color) {
		float x0 = (float) (x - box.radius);
		float x1 = (float) (x + box.radius);
		float y0 = (float) (y + box.bottom);
		float y1 = (float) (y + box.top);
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
