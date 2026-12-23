package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;
import java.util.stream.Stream;

/**
 * The boxes a pole of some {@link TetherStyle} is made of, and how they are written as quads. In every style poles have
 * the same height and lines are tied to them at the same height, so what a pole looks like changes nothing else.
 */
public final class PoleShape {
	/** Position (3 floats), colour (4 bytes), light (2 shorts). */
	static final int VERTEX_BYTES = 20;
	/** No part of a pole is farther out than this. */
	public static final double MAX_RADIUS = 0.22;
	static final double POLE_HEIGHT = 1.0;
	/** Well below the eyes of someone who has just placed it where they stand. */
	static final double ANCHOR_HEIGHT = 1.32;
	/** In place of a colour: the one from the settings. */
	static final int ACCENT = -1;

	private static final int FACES_PER_BOX = 6;

	/**
	 * Coordinates are relative to the middle of the pole's foot.
	 *
	 * @param color 0xRRGGBB, or {@link #ACCENT}
	 * @param glowing the same brightness on every side, as if it gave off light
	 */
	record Box(double x0, double y0, double z0, double x1, double y1, double z1, int color, boolean glowing) {
	}

	private final Box[] boxes;

	PoleShape(Box... boxes) {
		this.boxes = boxes;
	}

	static Box box(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
		return new Box(x0, y0, z0, x1, y1, z1, color, false);
	}

	/** A box around the middle of the pole. */
	static Box post(double bottom, double top, double radius, int color) {
		return box(-radius, bottom, -radius, radius, top, radius, color);
	}

	static Box glowingPost(double bottom, double top, double radius, int color) {
		return new Box(-radius, bottom, -radius, radius, top, radius, color, true);
	}

	/** The same with more boxes. */
	PoleShape with(Box... more) {
		return new PoleShape(Stream.of(boxes, more).flatMap(Stream::of).toArray(Box[]::new));
	}

	public static double height(boolean anchor) {
		return anchor ? ANCHOR_HEIGHT : POLE_HEIGHT;
	}

	int vertices() {
		return boxes.length * FACES_PER_BOX * CellGeometry.VERTICES_PER_QUAD;
	}

	/**
	 * Writes a pole whose foot is at the given position, relative to the mesh's origin.
	 *
	 * @param accent the colour from the settings
	 * @param light where the pole stands, as from a {@link LightSource}
	 */
	void write(ByteBuffer out, double x, double y, double z, int accent, int light) {
		for (Box box : boxes) {
			writeBox(out, x, y, z, box, box.color == ACCENT ? accent : box.color, light);
		}
	}

	private static void writeBox(ByteBuffer out, double x, double y, double z, Box box, int color,
			int light) {
		float x0 = (float) (x + box.x0);
		float x1 = (float) (x + box.x1);
		float y0 = (float) (y + box.y0);
		float y1 = (float) (y + box.y1);
		float z0 = (float) (z + box.z0);
		float z1 = (float) (z + box.z1);

		// Vanilla's fixed shading per face direction, so the flat colours still read as solid boxes.
		vertex(out, x0, y1, z0, color, light);
		vertex(out, x0, y1, z1, color, light);
		vertex(out, x1, y1, z1, color, light);
		vertex(out, x1, y1, z0, color, light);
		int down = box.glowing ? color : shade(color, 0.5);
		vertex(out, x0, y0, z1, down, light);
		vertex(out, x0, y0, z0, down, light);
		vertex(out, x1, y0, z0, down, light);
		vertex(out, x1, y0, z1, down, light);
		int northSouth = box.glowing ? color : shade(color, 0.8);
		vertex(out, x1, y1, z0, northSouth, light);
		vertex(out, x1, y0, z0, northSouth, light);
		vertex(out, x0, y0, z0, northSouth, light);
		vertex(out, x0, y1, z0, northSouth, light);
		vertex(out, x0, y1, z1, northSouth, light);
		vertex(out, x0, y0, z1, northSouth, light);
		vertex(out, x1, y0, z1, northSouth, light);
		vertex(out, x1, y1, z1, northSouth, light);
		int eastWest = box.glowing ? color : shade(color, 0.6);
		vertex(out, x0, y1, z0, eastWest, light);
		vertex(out, x0, y0, z0, eastWest, light);
		vertex(out, x0, y0, z1, eastWest, light);
		vertex(out, x0, y1, z1, eastWest, light);
		vertex(out, x1, y1, z1, eastWest, light);
		vertex(out, x1, y0, z1, eastWest, light);
		vertex(out, x1, y0, z0, eastWest, light);
		vertex(out, x1, y1, z0, eastWest, light);
	}

	private static int shade(int color, double factor) {
		int red = (int) ((color >> 16 & 0xFF) * factor);
		int green = (int) ((color >> 8 & 0xFF) * factor);
		int blue = (int) ((color & 0xFF) * factor);
		return red << 16 | green << 8 | blue;
	}

	private static void vertex(ByteBuffer out, float x, float y, float z, int color, int light) {
		out.putFloat(x).putFloat(y).putFloat(z);
		out.put((byte) (color >> 16)).put((byte) (color >> 8)).put((byte) color).put((byte) 0xFF);
		LightSource.write(out, light);
	}
}
