package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;
import java.util.stream.Stream;

import net.minecraft.world.phys.AABB;

import com.aidandevelops.tetherline.core.Mount;
import com.aidandevelops.tetherline.core.PolePosition;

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

	/** On the middle of the post, where no style has anything else, and tall enough for its colour to be told from afar. */
	private static final double MARK_BOTTOM = 0.33;
	private static final double MARK_TOP = 0.57;
	/** How far the band of a mark stands out from the post. */
	private static final double MARK_THICKNESS = 0.03;
	private static final double MARK_END_LENGTH = 0.14;
	private static final double MARK_END_WIDTH = 0.06;
	/** Less than the band's, so that they come out from under it. */
	private static final double MARK_END_THICKNESS = 0.02;

	private static final int FACES_PER_BOX = 6;

	/**
	 * Coordinates are relative to the middle of the pole's foot.
	 *
	 * @param color 0xRRGGBB, or {@link #ACCENT}
	 * @param glowing the same brightness on every side, as if it gave off light
	 */
	record Box(double x0, double y0, double z0, double x1, double y1, double z1, int color, boolean glowing) {
		/** Turned with the pole, from standing on a floor to pointing the way it does on a mount. */
		Box turned(Mount mount) {
			return switch (mount) {
				case FLOOR -> this;
				case CEILING -> new Box(x0, -y1, -z1, x1, -y0, -z0, color, glowing);
				case NORTH -> new Box(x0, z0, -y1, x1, z1, -y0, color, glowing);
				case SOUTH -> new Box(x0, -z1, y0, x1, -z0, y1, color, glowing);
				case WEST -> new Box(-y1, x0, z0, -y0, x1, z1, color, glowing);
				case EAST -> new Box(y0, -x1, z0, y1, -x0, z1, color, glowing);
			};
		}
	}

	/** The boxes as they are on each mount, by its ordinal. */
	private final Box[][] boxes;

	/** @param boxes as they are on a floor */
	PoleShape(Box... boxes) {
		this.boxes = Stream.of(Mount.values())
				.map(mount -> Stream.of(boxes).map(box -> box.turned(mount)).toArray(Box[]::new)).toArray(Box[][]::new);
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

	/**
	 * A mark: a band tied around the post, with its two ends hanging down on opposite sides. The same from every side, so
	 * it needs no more than that to be seen from anywhere.
	 *
	 * @param postRadius of the post it is tied around
	 */
	static PoleShape mark(double postRadius, boolean glowing) {
		double radius = postRadius + MARK_THICKNESS;
		double endRadius = postRadius + MARK_END_THICKNESS;
		double endBottom = MARK_BOTTOM - MARK_END_LENGTH;
		return new PoleShape(
				new Box(-radius, MARK_BOTTOM, -radius, radius, MARK_TOP, radius, ACCENT, glowing),
				new Box(postRadius, endBottom, -MARK_END_WIDTH / 2, endRadius, MARK_BOTTOM, MARK_END_WIDTH / 2, ACCENT, glowing),
				new Box(-endRadius, endBottom, -MARK_END_WIDTH / 2, -postRadius, MARK_BOTTOM, MARK_END_WIDTH / 2, ACCENT, glowing));
	}

	/** The same with more boxes. */
	PoleShape with(Box... more) {
		return new PoleShape(Stream.of(boxes[Mount.FLOOR.ordinal()], more).flatMap(Stream::of).toArray(Box[]::new));
	}

	public static double height(boolean anchor) {
		return anchor ? ANCHOR_HEIGHT : POLE_HEIGHT;
	}

	/** The box a whole pole is in, with something around it sideways. */
	public static AABB bounds(PolePosition position, boolean anchor, double radius) {
		Mount mount = position.mount();
		double height = height(anchor);
		double endX = position.baseX() + mount.x * height;
		double endY = position.baseY() + mount.y * height;
		double endZ = position.baseZ() + mount.z * height;
		// The constructor puts the two corners in order.
		return new AABB(position.baseX(), position.baseY(), position.baseZ(), endX, endY, endZ).inflate(
				mount.x == 0 ? radius : 0.0, mount.y == 0 ? radius : 0.0, mount.z == 0 ? radius : 0.0);
	}

	int vertices() {
		return boxes[0].length * FACES_PER_BOX * CellGeometry.VERTICES_PER_QUAD;
	}

	/**
	 * Writes a pole whose foot is at the given position, relative to the mesh's origin.
	 *
	 * @param mount which way it points
	 * @param accent the colour from the settings
	 * @param light where the pole stands, as from a {@link LightSource}
	 */
	void write(ByteBuffer out, double x, double y, double z, Mount mount, int accent, int light) {
		for (Box box : boxes[mount.ordinal()]) {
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
