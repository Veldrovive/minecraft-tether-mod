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
	/** Position (3 floats), colour (4 bytes), light (2 shorts), place on the texture (2 shorts). */
	static final int VERTEX_BYTES = 24;
	/** No part of a pole is farther out than this. */
	public static final double MAX_RADIUS = 0.22;
	static final double POLE_HEIGHT = 0.875;
	/** Well below the eyes of someone who has just placed it where they stand. */
	static final double ANCHOR_HEIGHT = 1.195;
	/** On top of either, a torch tether has its coal and on that the flame, together about as large as the head of a torch. */
	private static final double COAL_HEIGHT = 0.09;
	private static final double COAL_RADIUS = 0.065;
	private static final double FLAME_HEIGHT = 0.09;
	private static final double FLAME_RADIUS = 0.045;
	/** No pole is taller. */
	public static final double MAX_HEIGHT = ANCHOR_HEIGHT + COAL_HEIGHT + FLAME_HEIGHT;
	/** What a part's texture is multiplied by: nothing, or the colour from the settings. */
	static final int PLAIN = 0xFFFFFF;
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

	/** Where on the texture of every style the parts are that all styles have. */
	private static final Patch MARK_BAND = new Patch(26, 0, 6, 8);
	private static final Patch MARK_END = new Patch(26, 9, 2, 5);
	private static final Patch FLAME = new Patch(26, 16, 3, 3);
	private static final Patch COAL = new Patch(26, 20, 4, 3);

	static final int FACES_PER_BOX = 6;
	private static final int UP = 0;
	private static final int DOWN = 1;
	private static final int NORTH = 2;
	private static final int SOUTH = 3;
	private static final int WEST = 4;
	private static final int EAST = 5;
	/** The corners of each face as they are written, from the outside: upper left, lower left, lower right, upper right. */
	private static final int[][] CORNERS = {{2, 6, 7, 3}, {4, 0, 1, 5}, {3, 1, 0, 2}, {6, 4, 5, 7}, {2, 0, 4, 6}, {7, 5, 1, 3}};
	/** Bits of a corner: on which side of the box it is on each axis. */
	private static final int CORNER_X = 1;
	private static final int CORNER_Y = 2;
	private static final int CORNER_Z = 4;
	/** Vanilla's fixed shading by the way a face points, so that flat colours still read as solid boxes. */
	private static final double[] SHADES = {1.0, 0.5, 0.8, 0.8, 0.6, 0.6};

	/** Of the post in the model of a pole that is a block. */
	static final double BLOCK_POST_RADIUS = 1.0 / 16.0;
	/** What a mark is tied around there. Never drawn: the game does that. */
	static final PoleShape BLOCK_POST = new PoleShape(post(0.0, POLE_HEIGHT, BLOCK_POST_RADIUS, PLAIN, MARK_BAND));

	/**
	 * A part's place on the texture, in texels of the {@value #SHEET_SIZE} by {@value #SHEET_SIZE} that the mod's own have. It
	 * is what each side of the box shows, as it stands on a floor. The top shows its first row and the underside its last.
	 */
	record Patch(int left, int top, int width, int height) {
		static final int SHEET_SIZE = 32;
		/** Kept off the edges, where rounding could reach the patch beside it. */
		private static final double INSET = 1.0 / 64.0;
		private static final double UNSIGNED_SHORT_MAX = 65535.0;

		/** @return the place on the texture that is so far to the right and down a face, from 0 to 1: across, and shifted by 16, down */
		private int at(int face, double right, double down) {
			double firstRow = face == DOWN ? top + height - 1 : top;
			double rows = face == UP || face == DOWN ? 1 : height;
			return packed(left, width, right) | packed(firstRow, rows, down) << 16;
		}

		private static int packed(double start, double length, double fraction) {
			return (int) Math.round((start + INSET + (length - 2 * INSET) * fraction) / SHEET_SIZE * UNSIGNED_SHORT_MAX);
		}
	}

	/**
	 * Coordinates are relative to the middle of the pole's foot.
	 *
	 * @param tint {@link #PLAIN} or {@link #ACCENT}
	 * @param glowing gives off light: the same brightness on every side, and as in full light wherever it stands
	 */
	record Box(double x0, double y0, double z0, double x1, double y1, double z1, int tint, boolean glowing, Patch patch) {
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
				case CEILING -> new Box(x0, -y1, -z1, x1, -y0, -z0, tint, glowing, patch);
				case NORTH -> new Box(x0, z0, -y1, x1, z1, -y0, tint, glowing, patch);
				case SOUTH -> new Box(x0, -z1, y0, x1, -z0, y1, tint, glowing, patch);
				case WEST -> new Box(-y1, x0, z0, -y0, x1, z1, tint, glowing, patch);
				case EAST -> new Box(y0, -x1, z0, y1, -x0, z1, tint, glowing, patch);
			};
		}
	}

	/** A point or a direction as it is on a mount, turned back to where it is on a floor: the reverse of {@link Box#turned}. */
	private static double[] onFloor(Mount mount, double x, double y, double z) {
		return switch (mount) {
			case FLOOR -> new double[] {x, y, z};
			case CEILING -> new double[] {x, -y, -z};
			case NORTH -> new double[] {x, -z, y};
			case SOUTH -> new double[] {x, z, -y};
			case WEST -> new double[] {y, -x, z};
			case EAST -> new double[] {-y, x, z};
		};
	}

	/** Which face of a box on a floor is this one on a mount. */
	private static int faceOnFloor(Mount mount, int face) {
		int toFront = facesUp(face) ? 1 : -1;
		int axis = axis(face);
		double[] front = onFloor(mount, axis == 0 ? toFront : 0, axis == 1 ? toFront : 0, axis == 2 ? toFront : 0);
		return front[1] != 0 ? front[1] > 0 ? UP : DOWN
				: front[2] != 0 ? front[2] < 0 ? NORTH : SOUTH : front[0] < 0 ? WEST : EAST;
	}

	/** The place on the texture of every corner of every face of a box, so that the picture turns with the pole. */
	private static int[] texturePlaces(Box standing, Mount mount) {
		Box box = standing.turned(mount);
		int[] places = new int[FACES_PER_BOX * CellGeometry.VERTICES_PER_QUAD];
		for (int face = 0; face < FACES_PER_BOX; face++) {
			int faceOnFloor = faceOnFloor(mount, face);
			for (int i = 0; i < CellGeometry.VERTICES_PER_QUAD; i++) {
				int corner = CORNERS[face][i];
				double[] point = onFloor(mount, (corner & CORNER_X) != 0 ? box.x1 : box.x0,
						(corner & CORNER_Y) != 0 ? box.y1 : box.y0, (corner & CORNER_Z) != 0 ? box.z1 : box.z0);
				double east = (point[0] - standing.x0) / (standing.x1 - standing.x0);
				double down = (standing.y1 - point[1]) / (standing.y1 - standing.y0);
				double south = (point[2] - standing.z0) / (standing.z1 - standing.z0);
				places[face * CellGeometry.VERTICES_PER_QUAD + i] = switch (faceOnFloor) {
					case UP -> standing.patch.at(UP, east, south);
					case DOWN -> standing.patch.at(DOWN, east, 1 - south);
					case NORTH -> standing.patch.at(NORTH, 1 - east, down);
					case SOUTH -> standing.patch.at(SOUTH, east, down);
					case WEST -> standing.patch.at(WEST, south, down);
					default -> standing.patch.at(EAST, 1 - south, down);
				};
			}
		}
		return places;
	}

	/** The boxes as they are on each mount, by its ordinal. */
	private final Box[][] boxes;
	/** Which faces of each of them can be seen: a bit for each, by its number. */
	private final int[][] visibleFaces;
	/** On each mount, for each box, what {@link #texturePlaces} gives. */
	private final int[][][] texturePlaces;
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
		texturePlaces = Stream.of(Mount.values()).map(mount -> Stream.of(boxes).map(box -> texturePlaces(box, mount))
				.toArray(int[][]::new)).toArray(int[][][]::new);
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

	static Box box(double x0, double y0, double z0, double x1, double y1, double z1, int tint, Patch patch) {
		return new Box(x0, y0, z0, x1, y1, z1, tint, false, patch);
	}

	/** A box around the middle of the pole. */
	static Box post(double bottom, double top, double radius, int tint, Patch patch) {
		return box(-radius, bottom, -radius, radius, top, radius, tint, patch);
	}

	static Box glowingPost(double bottom, double top, double radius, int tint, Patch patch) {
		return new Box(-radius, bottom, -radius, radius, top, radius, tint, true, patch);
	}

	/** What a torch tether has on top of a pole that ends at this height. */
	static Box[] torch(double bottom) {
		double flameBottom = bottom + COAL_HEIGHT;
		return new Box[] {
				post(bottom, flameBottom, COAL_RADIUS, PLAIN, COAL),
				glowingPost(flameBottom, flameBottom + FLAME_HEIGHT, FLAME_RADIUS, PLAIN, FLAME)};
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
				new Box(-radius, MARK_BOTTOM, -radius, radius, MARK_TOP, radius, ACCENT, glowing, MARK_BAND),
				new Box(postRadius, endBottom, -MARK_END_WIDTH / 2, endRadius, MARK_BOTTOM, MARK_END_WIDTH / 2, ACCENT, glowing,
						MARK_END),
				new Box(-endRadius, endBottom, -MARK_END_WIDTH / 2, -postRadius, MARK_BOTTOM, MARK_END_WIDTH / 2, ACCENT, glowing,
						MARK_END)};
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
		int[][] places = texturePlaces[mount.ordinal()];
		for (int i = 0; i < turned.length; i++) {
			Box box = turned[i];
			writeBox(out, x, y, z, box, faces[i], places[i], box.tint == ACCENT ? accent : box.tint,
					box.glowing ? LightCoordsUtil.withBlock(light, LightEngine.MAX_LEVEL) : light);
		}
	}

	private static void writeBox(ByteBuffer out, double x, double y, double z, Box box, int faces, int[] places, int tint,
			int light) {
		float x0 = (float) (x + box.x0);
		float x1 = (float) (x + box.x1);
		float y0 = (float) (y + box.y0);
		float y1 = (float) (y + box.y1);
		float z0 = (float) (z + box.z0);
		float z1 = (float) (z + box.z1);
		for (int face = 0; face < FACES_PER_BOX; face++) {
			if ((faces & 1 << face) == 0) {
				continue;
			}
			int color = box.glowing ? tint : shade(tint, SHADES[face]);
			for (int i = 0; i < CellGeometry.VERTICES_PER_QUAD; i++) {
				int corner = CORNERS[face][i];
				out.putFloat((corner & CORNER_X) != 0 ? x1 : x0);
				out.putFloat((corner & CORNER_Y) != 0 ? y1 : y0);
				out.putFloat((corner & CORNER_Z) != 0 ? z1 : z0);
				out.put((byte) (color >> 16)).put((byte) (color >> 8)).put((byte) color).put((byte) 0xFF);
				LightSource.write(out, light);
				int place = places[face * CellGeometry.VERTICES_PER_QUAD + i];
				out.putShort((short) place).putShort((short) (place >> 16));
			}
		}
	}

	private static int shade(int color, double factor) {
		int red = (int) ((color >> 16 & 0xFF) * factor);
		int green = (int) ((color >> 8 & 0xFF) * factor);
		int blue = (int) ((color & 0xFF) * factor);
		return red << 16 | green << 8 | blue;
	}
}
