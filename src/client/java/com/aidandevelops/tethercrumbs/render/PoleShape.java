package com.aidandevelops.tethercrumbs.render;

import java.nio.ByteBuffer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.AABB;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;

/**
 * The boxes a pole of some {@link TetherStyle} is made of, and how they are written as quads. In every style poles of a
 * kind have the same height and lines are tied to them at the same height, so what a pole looks like changes nothing else.
 */
public final class PoleShape {
	/** Position (3 floats), colour (4 bytes), light (2 shorts). */
	static final int VERTEX_BYTES = 20;
	/** No part of a pole is farther out than this. */
	public static final double MAX_RADIUS = 0.22;
	static final double POLE_HEIGHT = 1.0;
	/** Well below the eyes of someone who has just placed it where they stand. */
	static final double ANCHOR_HEIGHT = 1.32;
	/** On top of either, a torch tether has its coal and on that the flame, together about as large as the head of a torch. */
	private static final double COAL_HEIGHT = 0.09;
	private static final double COAL_RADIUS = 0.065;
	private static final double FLAME_HEIGHT = 0.09;
	private static final double FLAME_RADIUS = 0.045;
	/** No pole is taller. */
	public static final double MAX_HEIGHT = ANCHOR_HEIGHT + COAL_HEIGHT + FLAME_HEIGHT;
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

	static final int FACES_PER_BOX = 6;
	private static final int UP = 0;
	private static final int DOWN = 1;
	private static final int NORTH = 2;
	private static final int SOUTH = 3;
	private static final int WEST = 4;
	private static final int EAST = 5;

	/**
	 * Coordinates are relative to the middle of the pole's foot.
	 *
	 * @param color 0xRRGGBB, or {@link #ACCENT}
	 * @param glowing gives off light: the same brightness on every side, and as in full light wherever it stands
	 */
	record Box(double x0, double y0, double z0, double x1, double y1, double z1, int color, boolean glowing) {
		private double low(int axis) {
			return axis == 0 ? x0 : axis == 1 ? y0 : z0;
		}

		private double high(int axis) {
			return axis == 0 ? x1 : axis == 1 ? y1 : z1;
		}

		/**
		 * Whether a face of another box is wholly inside this one, with what is right in front of it: then nobody can see it.
		 * One that only touches this box from outside is not, nor is one that lies in the plane of its side.
		 *
		 * @param face one of {@link #FACES_PER_BOX}, in the order they are written
		 */
		boolean hides(Box other, int face) {
			int axis = axis(face);
			for (int across = 0; across < 3; across++) {
				if (across != axis && (other.low(across) < low(across) || other.high(across) > high(across))) {
					return false;
				}
			}
			return facesUp(face) ? low(axis) <= other.high(axis) && other.high(axis) < high(axis)
					: low(axis) < other.low(axis) && other.low(axis) <= high(axis);
		}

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
	/** Which faces of each of them can be seen: a bit for each, by its number. */
	private final int[][] visibleFaces;
	private final int vertices;

	/** @param boxes as they are on a floor */
	PoleShape(Box... boxes) {
		this(boxes, new Box[0][]);
	}

	/**
	 * @param boxes as they are on a floor
	 * @param around the boxes of what this is always added to, one or another of them, as they are on a floor
	 */
	private PoleShape(Box[] boxes, Box[][] around) {
		this.boxes = Stream.of(Mount.values()).map(mount -> turned(boxes, mount)).toArray(Box[][]::new);
		visibleFaces = Stream.of(Mount.values()).map(mount -> visibleFaces(this.boxes[mount.ordinal()],
				Stream.of(around).map(one -> turned(one, mount)).toArray(Box[][]::new))).toArray(int[][]::new);
		vertices = IntStream.of(visibleFaces[Mount.FLOOR.ordinal()]).map(Integer::bitCount).sum()
				* CellGeometry.VERTICES_PER_QUAD;
	}

	private static Box[] turned(Box[] boxes, Mount mount) {
		return Stream.of(boxes).map(box -> box.turned(mount)).toArray(Box[]::new);
	}

	private static int[] visibleFaces(Box[] boxes, Box[][] around) {
		int[] visible = new int[boxes.length];
		for (int i = 0; i < boxes.length; i++) {
			for (int face = 0; face < FACES_PER_BOX; face++) {
				if (!isHidden(boxes[i], face, boxes, around)) {
					visible[i] |= 1 << face;
				}
			}
		}
		return visible;
	}

	private static boolean isHidden(Box box, int face, Box[] boxes, Box[][] around) {
		return isHidden(box, face, boxes)
				|| around.length > 0 && Stream.of(around).allMatch(one -> isHidden(box, face, one));
	}

	private static boolean isHidden(Box box, int face, Box[] boxes) {
		return Stream.of(boxes).anyMatch(other -> other != box && other.hides(box, face));
	}

	/** The faces go up, down, north, south, west and east. */
	private static int axis(int face) {
		return face < 2 ? 1 : face < 4 ? 2 : 0;
	}

	/** Whether a face is on the side of its axis where the coordinates are greater. */
	private static boolean facesUp(int face) {
		return face == UP || face == SOUTH || face == EAST;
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

	/** What a torch tether has on top of a pole that ends at this height. */
	static Box[] torch(double bottom) {
		double flameBottom = bottom + COAL_HEIGHT;
		return new Box[] {
				post(bottom, flameBottom, COAL_RADIUS, TetherLook.COAL_COLOR),
				glowingPost(flameBottom, flameBottom + FLAME_HEIGHT, FLAME_RADIUS, TetherLook.FLAME_COLOR)};
	}

	/**
	 * A mark: a band tied around the post, with its two ends hanging down on opposite sides. The same from every side, so
	 * it needs no more than that to be seen from anywhere.
	 *
	 * @param postRadius of the post it is tied around
	 * @param poles what it can be tied around
	 */
	static PoleShape mark(double postRadius, boolean glowing, PoleShape... poles) {
		double radius = postRadius + MARK_THICKNESS;
		double endRadius = postRadius + MARK_END_THICKNESS;
		double endBottom = MARK_BOTTOM - MARK_END_LENGTH;
		Box[] parts = {
				new Box(-radius, MARK_BOTTOM, -radius, radius, MARK_TOP, radius, ACCENT, glowing),
				new Box(postRadius, endBottom, -MARK_END_WIDTH / 2, endRadius, MARK_BOTTOM, MARK_END_WIDTH / 2, ACCENT, glowing),
				new Box(-endRadius, endBottom, -MARK_END_WIDTH / 2, -postRadius, MARK_BOTTOM, MARK_END_WIDTH / 2, ACCENT, glowing)};
		return new PoleShape(parts, Stream.of(poles).map(PoleShape::boxesOnFloor).toArray(Box[][]::new));
	}

	private Box[] boxesOnFloor() {
		return boxes[Mount.FLOOR.ordinal()];
	}

	/** The same with more boxes. */
	PoleShape with(Box... more) {
		return new PoleShape(Stream.of(boxesOnFloor(), more).flatMap(Stream::of).toArray(Box[]::new));
	}

	/** @param kind one of the {@link PoleKinds} */
	static double height(int kind, boolean anchor) {
		double height = anchor ? ANCHOR_HEIGHT : POLE_HEIGHT;
		return kind == PoleKinds.TORCH_TETHER ? height + COAL_HEIGHT + FLAME_HEIGHT : height;
	}

	/**
	 * The box a whole pole is in, with something around it sideways.
	 *
	 * @param kind one of the {@link PoleKinds}
	 */
	public static AABB bounds(PolePosition position, int kind, boolean anchor, double radius) {
		Mount mount = position.mount();
		double height = height(kind, anchor);
		double endX = position.baseX() + mount.x * height;
		double endY = position.baseY() + mount.y * height;
		double endZ = position.baseZ() + mount.z * height;
		// The constructor puts the two corners in order.
		return new AABB(position.baseX(), position.baseY(), position.baseZ(), endX, endY, endZ).inflate(
				mount.x == 0 ? radius : 0.0, mount.y == 0 ? radius : 0.0, mount.z == 0 ? radius : 0.0);
	}

	int vertices() {
		return vertices;
	}

	/** For a test: the boxes on a mount, and which faces of each are written. */
	Box[] boxes(Mount mount) {
		return boxes[mount.ordinal()].clone();
	}

	boolean isWritten(Mount mount, int box, int face) {
		return (visibleFaces[mount.ordinal()][box] & 1 << face) != 0;
	}

	/**
	 * Writes a pole whose foot is at the given position, relative to the mesh's origin.
	 *
	 * @param mount which way it points
	 * @param accent the colour from the settings
	 * @param light where the pole stands, as from a {@link LightSource}
	 */
	void write(ByteBuffer out, double x, double y, double z, Mount mount, int accent, int light) {
		Box[] turned = boxes[mount.ordinal()];
		int[] faces = visibleFaces[mount.ordinal()];
		for (int i = 0; i < turned.length; i++) {
			Box box = turned[i];
			writeBox(out, x, y, z, box, faces[i], box.color == ACCENT ? accent : box.color,
					box.glowing ? LightCoordsUtil.withBlock(light, LightEngine.MAX_LEVEL) : light);
		}
	}

	private static void writeBox(ByteBuffer out, double x, double y, double z, Box box, int faces, int color,
			int light) {
		float x0 = (float) (x + box.x0);
		float x1 = (float) (x + box.x1);
		float y0 = (float) (y + box.y0);
		float y1 = (float) (y + box.y1);
		float z0 = (float) (z + box.z0);
		float z1 = (float) (z + box.z1);

		// Vanilla's fixed shading per face direction, so the flat colours still read as solid boxes.
		if ((faces & 1 << UP) != 0) {
			vertex(out, x0, y1, z0, color, light);
			vertex(out, x0, y1, z1, color, light);
			vertex(out, x1, y1, z1, color, light);
			vertex(out, x1, y1, z0, color, light);
		}
		if ((faces & 1 << DOWN) != 0) {
			int down = box.glowing ? color : shade(color, 0.5);
			vertex(out, x0, y0, z1, down, light);
			vertex(out, x0, y0, z0, down, light);
			vertex(out, x1, y0, z0, down, light);
			vertex(out, x1, y0, z1, down, light);
		}
		int northSouth = box.glowing ? color : shade(color, 0.8);
		if ((faces & 1 << NORTH) != 0) {
			vertex(out, x1, y1, z0, northSouth, light);
			vertex(out, x1, y0, z0, northSouth, light);
			vertex(out, x0, y0, z0, northSouth, light);
			vertex(out, x0, y1, z0, northSouth, light);
		}
		if ((faces & 1 << SOUTH) != 0) {
			vertex(out, x0, y1, z1, northSouth, light);
			vertex(out, x0, y0, z1, northSouth, light);
			vertex(out, x1, y0, z1, northSouth, light);
			vertex(out, x1, y1, z1, northSouth, light);
		}
		int eastWest = box.glowing ? color : shade(color, 0.6);
		if ((faces & 1 << WEST) != 0) {
			vertex(out, x0, y1, z0, eastWest, light);
			vertex(out, x0, y0, z0, eastWest, light);
			vertex(out, x0, y0, z1, eastWest, light);
			vertex(out, x0, y1, z1, eastWest, light);
		}
		if ((faces & 1 << EAST) != 0) {
			vertex(out, x1, y1, z1, eastWest, light);
			vertex(out, x1, y0, z1, eastWest, light);
			vertex(out, x1, y0, z0, eastWest, light);
			vertex(out, x1, y1, z0, eastWest, light);
		}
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
