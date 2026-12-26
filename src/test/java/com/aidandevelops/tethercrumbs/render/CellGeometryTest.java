package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherCell;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class CellGeometryTest {
	/** Block light that tells where it was asked for, along x. */
	private static final LightSource LIGHT = (x, y, z) -> LightCoordsUtil.smoothPack((int) x, 240);

	private static final PoleShape.Patch PATCH = new PoleShape.Patch(4, 8, 2, 6);

	private final TetherSet set = new TetherSet();
	private final TetherCrumbsConfig config = new TetherCrumbsConfig();

	@BeforeEach
	void chooseStyle() {
		config.style = TetherStyle.GLOW;
	}

	private void place(int x, int z, boolean anchor) {
		set.place(PolePosition.onFloor(x, 64 * 16, z), anchor, TetherRules.DEFAULT, TestSets.CLEAR);
	}

	private CellGeometry build(long cell) {
		return CellGeometry.build(set, cell, config, false, LIGHT);
	}

	@Test
	void ribbonsRunFromHeadToHeadAndCarryThePathDistance() {
		place(-10, 0, true);
		place(-22, 0, false);
		try (CellGeometry geometry = build(TetherCell.containing(-10, 64 * 16, 0))) {
			assertEquals(RibbonShape.vertices(RibbonCurve.segments(12)), geometry.ribbonVertices);
			assertEquals(TetherStyle.GLOW.shape(PoleKinds.DRAWN, true).vertices()
							+ TetherStyle.GLOW.shape(PoleKinds.DRAWN, false).vertices(),
					geometry.poleVertices);
			ByteBuffer data = geometry.data;
			assertEquals(-32, data.getInt(0));
			assertEquals(64, data.getInt(4));
			int last = ribbonVertex(geometry.ribbonVertices - 1);
			assertEquals(22.5F, data.getFloat(CellGeometry.ORIGIN_BYTES));
			assertEquals((float) PolePosition.HEAD_HEIGHT, data.getFloat(CellGeometry.ORIGIN_BYTES + 4));
			assertEquals(0, data.getFloat(CellGeometry.ORIGIN_BYTES + 16));
			assertEquals(10.5F, data.getFloat(last));
			assertEquals((float) PolePosition.HEAD_HEIGHT, data.getFloat(last + 4));
			assertEquals(12, data.getFloat(last + 16));
			assertEquals(64 + PoleShape.height(PoleKinds.DRAWN, true), geometry.bounds.maxY, 1e-9);
		}
	}

	@Test
	void noVertexIsEverInfinite() {
		place(0, 0, false);
		place(8, 0, false);
		place(8, 8, false);
		try (CellGeometry geometry = build(TetherCell.containing(0, 64 * 16, 0))) {
			assertTrue(geometry.ribbonVertices > 0);
			for (int vertex = 0; vertex < geometry.ribbonVertices; vertex++) {
				int start = ribbonVertex(vertex);
				assertEquals((float) RibbonWaves.STEADY, geometry.data.getFloat(start + 16));
			}
		}
	}

	@Test
	void aLinkIsMeshedOnceInTheCellOfItsLowerPole() {
		place(30, 0, false);
		place(40, 0, false);
		try (CellGeometry lower = build(TetherCell.containing(30, 64 * 16, 0));
				CellGeometry higher = build(TetherCell.containing(40, 64 * 16, 0))) {
			assertEquals(RibbonShape.vertices(RibbonCurve.segments(10)), lower.ribbonVertices);
			assertEquals(0, higher.ribbonVertices);
			assertTrue(lower.bounds.maxX >= 40.5);
		}
	}

	@Test
	void droopAndPoleColoursComeFromTheSettings() {
		place(0, 0, true);
		place(8, 0, false);
		config.droopPercent = 0;
		config.tetherColor = 0x405060;
		config.anchorColor = 0x102030;
		try (CellGeometry geometry = build(TetherCell.containing(0, 64 * 16, 0))) {
			for (int vertex = 0; vertex < geometry.ribbonVertices; vertex++) {
				int start = ribbonVertex(vertex);
				assertEquals((float) PolePosition.HEAD_HEIGHT, geometry.data.getFloat(start + 4));
			}
			// The poles of a cell come in no particular order.
			assertTrue(hasPoleVertexOf(geometry, 0x102030));
			assertTrue(hasPoleVertexOf(geometry, ARGB.srgbLerp(TetherLook.BAND_WHITENESS, 0x405060, 0xFFFFFF)));
			assertFalse(hasPoleVertexOf(geometry, TetherLook.DEFAULT_ANCHOR_COLOR));
		}
	}

	@Test
	void theWayAlongALinkOnlyGrowsWhereThePathDistanceTurns() {
		place(0, 0, true);
		place(12, 0, false);
		place(24, 0, true);
		try (CellGeometry geometry = build(TetherCell.containing(0, 64 * 16, 0))) {
			double previous = 0;
			for (int vertex = 0; vertex < RibbonShape.vertices(RibbonCurve.segments(12)); vertex++) {
				double along = fraction(geometry.data, ribbonVertex(vertex) + 28)
						* fraction(geometry.data, ribbonVertex(vertex) + 30) * RibbonShape.MAX_LENGTH;
				assertTrue(along >= previous);
				// From one end of the link, in blocks; which end the vertices start at is all the same.
				assertEquals(Math.abs(geometry.data.getFloat(ribbonVertex(vertex))
						- geometry.data.getFloat(ribbonVertex(0))), along, 0.002);
				previous = along;
			}
			assertEquals(12, previous, 0.001);
		}
	}

	@Test
	void everyVertexTellsWhatTheWiggleGoesBy() {
		int length = 16;
		int vertices = RibbonShape.vertices(RibbonCurve.segments(length));
		ByteBuffer data = ByteBuffer.allocate(vertices * RibbonShape.VERTEX_BYTES).order(ByteOrder.nativeOrder());
		RibbonShape.write(data, RibbonCurve.segments(length), 0, 0, 0, 57, 5, length, 0, 0, 41, 4, 5, t -> 0);
		for (int vertex = 0; vertex < vertices; vertex++) {
			int start = vertex * RibbonShape.VERTEX_BYTES;
			float place = fraction(data, start + 28);
			assertEquals(data.getFloat(start) / length, place, 1e-4);
			assertEquals(5 - place, data.getFloat(start + 20), 1e-4);
			assertEquals(-Short.MAX_VALUE, data.getShort(start + 26));
			assertEquals(length, fraction(data, start + 30) * RibbonShape.MAX_LENGTH, 0.001);
		}
		assertEquals(0, fraction(data, 28));
		assertEquals(1, fraction(data, (vertices - 1) * RibbonShape.VERTEX_BYTES + 28));
	}

	@Test
	void hopsAreThoseOfTheSet() {
		place(0, 0, true);
		place(12, 0, false);
		place(24, 0, false);
		try (CellGeometry geometry = build(TetherCell.containing(0, 64 * 16, 0))) {
			for (int vertex = 0; vertex < geometry.ribbonVertices; vertex++) {
				float x = geometry.data.getFloat(ribbonVertex(vertex));
				assertEquals((x - 0.5) / 12, geometry.data.getFloat(ribbonVertex(vertex) + 20), 1e-4);
			}
		}
	}

	private static float fraction(ByteBuffer data, int index) {
		return Short.toUnsignedInt(data.getShort(index)) / 65535.0F;
	}

	@Test
	void onlyALitStyleTakesTheLightOfTheWorld() {
		place(33, 0, true);
		place(45, 0, false);
		long cell = TetherCell.containing(33, 64 * 16, 0);
		try (CellGeometry geometry = build(cell)) {
			assertEquals(0, geometry.data.getShort(ribbonVertex(0) + 24));
			assertEquals(0, geometry.data.getInt(ribbonVertex(geometry.ribbonVertices) + 16));
		}
		config.style = TetherStyle.ROPE;
		try (CellGeometry geometry = build(cell)) {
			assertEquals(33, geometry.data.get(ribbonVertex(0) + 24));
			assertEquals((byte) 240, geometry.data.get(ribbonVertex(0) + 25));
			assertEquals(45, geometry.data.get(ribbonVertex(geometry.ribbonVertices - 1) + 24));
			int pole = geometry.data.getShort(ribbonVertex(geometry.ribbonVertices) + 16);
			assertTrue(pole == 33 || pole == 45);
		}
	}

	@Test
	void polesOfEveryStyleHaveTheSameSizeAndShowAnAnchor() {
		for (int kind : new int[] {PoleKinds.DRAWN, PoleKinds.TETHER, PoleKinds.TORCH_TETHER}) {
			for (TetherStyle style : TetherStyle.values()) {
				checkSizeAndAnchor(style, kind);
			}
		}
	}

	private void checkSizeAndAnchor(TetherStyle style, int kind) {
		config.style = style;
		config.anchorColor = 0x102030;
		for (boolean anchor : new boolean[] {false, true}) {
			TetherSet single = single(PolePosition.onFloor(0, 0, 0), kind, anchor);
			try (CellGeometry geometry = CellGeometry.build(single, TetherCell.containing(0, 0, 0), config, false, LIGHT)) {
				float top = 0;
				for (int vertex = 0; vertex < geometry.poleVertices; vertex++) {
					int start = CellGeometry.ORIGIN_BYTES + vertex * PoleShape.VERTEX_BYTES;
					assertEquals(0.5, geometry.data.getFloat(start), PoleShape.MAX_RADIUS + 1e-6, style.name());
					assertEquals(0.5, geometry.data.getFloat(start + 8), PoleShape.MAX_RADIUS + 1e-6, style.name());
					assertTrue(geometry.data.getFloat(start + 4) >= 0, style.name());
					top = Math.max(top, geometry.data.getFloat(start + 4));
				}
				assertEquals(PoleShape.height(kind, anchor), top, 1e-6, style.name());
				assertEquals(anchor, hasPoleVertexOf(geometry, 0x102030), style.name());
			}
		}
	}

	private static TetherSet single(PolePosition position, int kind, boolean anchor) {
		TetherSet single = new TetherSet();
		single.place(position, kind, anchor, null, TetherRules.DEFAULT, TestSets.CLEAR);
		return single;
	}

	/** Two boxes more than another pole, of which only the flame is in full light however dark it is around it. */
	@Test
	void aTorchTetherHasALitTip() {
		LightSource dark = (x, y, z) -> LightCoordsUtil.pack(2, 7);
		for (TetherStyle style : TetherStyle.values()) {
			config.style = style;
			for (boolean anchor : new boolean[] {false, true}) {
				for (Mount mount : Mount.values()) {
					String what = style + " " + mount;
					PolePosition pole = new PolePosition(5, 70, 6, mount, 0);
					assertEquals(style.shape(PoleKinds.DRAWN, anchor), style.shape(PoleKinds.TETHER, anchor), what);
					TetherSet torch = single(pole, PoleKinds.TORCH_TETHER, anchor);
					try (CellGeometry geometry = CellGeometry.build(torch, torch.cellOf(0), config, false, dark)) {
						assertEquals(style.shape(PoleKinds.TORCH_TETHER, anchor).vertices(), geometry.poleVertices, what);
						// The flame is the last box, without its underside.
						int flame = geometry.poleVertices - 5 * CellGeometry.VERTICES_PER_QUAD;
						for (int vertex = 0; vertex < geometry.poleVertices; vertex++) {
							int start = CellGeometry.ORIGIN_BYTES + vertex * PoleShape.VERTEX_BYTES;
							if (vertex >= flame) {
								// Not shaded on any side.
								assertEquals((byte) 0xFF, geometry.data.get(start + 13), what);
								assertEquals(15 << 4, geometry.data.getShort(start + 16), what);
							} else if (style.lit) {
								assertEquals(2 << 4, geometry.data.getShort(start + 16), what);
							}
							assertEquals(style.lit ? 7 << 4 : 0, geometry.data.getShort(start + 18), what);
						}
					}
				}
			}
		}
	}

	@Test
	void aTurnedPoleGoesOutFromItsSurfaceInEveryStyle() {
		for (TetherStyle style : TetherStyle.values()) {
			config.style = style;
			for (int kind : new int[] {PoleKinds.DRAWN, PoleKinds.TORCH_TETHER}) {
				for (boolean anchor : new boolean[] {false, true}) {
					for (Mount mount : Mount.values()) {
						PolePosition pole = new PolePosition(5, 70, 6, mount, mount.isWall() ? 7 : 0);
						AABB box = poleBox(pole, kind, anchor);
						double height = PoleShape.height(kind, anchor);
						String what = style + " " + mount;
						assertSpans(pole.baseX(), mount.x, height, box.minX, box.maxX, what);
						assertSpans(pole.baseY(), mount.y, height, box.minY, box.maxY, what);
						assertSpans(pole.baseZ(), mount.z, height, box.minZ, box.maxZ, what);
					}
				}
			}
		}
	}

	/** On one axis: the whole height one way from the base, or on the axes across, no farther than the radius. */
	private static void assertSpans(double base, int direction, double height, double min, double max, String what) {
		double end = base + direction * height;
		double tolerance = direction == 0 ? PoleShape.MAX_RADIUS + 1e-6 : 1e-6;
		assertEquals(Math.min(base, end), min, tolerance, what);
		assertEquals(Math.max(base, end), max, tolerance, what);
	}

	/** The box around all vertices of the only pole there is. */
	private AABB poleBox(PolePosition position, int kind, boolean anchor) {
		TetherSet single = single(position, kind, anchor);
		AABB box = null;
		try (CellGeometry geometry = CellGeometry.build(single, single.cellOf(0), config, false, LIGHT)) {
			for (int vertex = 0; vertex < geometry.poleVertices; vertex++) {
				int start = CellGeometry.ORIGIN_BYTES + vertex * PoleShape.VERTEX_BYTES;
				float x = geometry.data.getFloat(start);
				float y = geometry.data.getFloat(start + 4);
				float z = geometry.data.getFloat(start + 8);
				AABB point = new AABB(x, y, z, x, y, z);
				box = box == null ? point : box.minmax(point);
				assertTrue(geometry.bounds.inflate(1e-6).contains(x, y, z));
			}
		}
		return box;
	}

	/** One box, so that its corners can be told by hand: 0.1 to 0.2, 0.7 to 1 up, 0.3 to 0.4. */
	@Test
	void aBoxIsTurnedWithThePoleAndNotMirrored() {
		PoleShape shape = new PoleShape(PoleShape.box(0.1, 0.7, 0.3, 0.2, 1, 0.4, PoleShape.PLAIN, PATCH));
		assertCorners(shape, Mount.FLOOR, 0.1, 0.7, 0.3, 0.2, 1, 0.4);
		assertCorners(shape, Mount.CEILING, 0.1, -1, -0.4, 0.2, -0.7, -0.3);
		assertCorners(shape, Mount.NORTH, 0.1, 0.3, -1, 0.2, 0.4, -0.7);
		assertCorners(shape, Mount.SOUTH, 0.1, -0.4, 0.7, 0.2, -0.3, 1);
		assertCorners(shape, Mount.WEST, -1, 0.1, 0.3, -0.7, 0.2, 0.4);
		assertCorners(shape, Mount.EAST, 0.7, -0.2, 0.3, 1, -0.1, 0.4);
	}

	private static void assertCorners(PoleShape shape, Mount mount, double minX, double minY, double minZ, double maxX,
			double maxY, double maxZ) {
		ByteBuffer data = ByteBuffer.allocate(shape.vertices() * PoleShape.VERTEX_BYTES).order(ByteOrder.nativeOrder());
		shape.write(data, 0, 0, 0, mount, 0, 0);
		assertEquals(0, data.remaining());
		// The first vertex is the upper north-west corner, and two after it the south-east one.
		assertEquals((float) minX, data.getFloat(0), mount.name());
		assertEquals((float) maxY, data.getFloat(4), mount.name());
		assertEquals((float) minZ, data.getFloat(8), mount.name());
		int southEast = 2 * PoleShape.VERTEX_BYTES;
		assertEquals((float) maxX, data.getFloat(southEast), mount.name());
		assertEquals((float) maxZ, data.getFloat(southEast + 8), mount.name());
		// Of the lower side, whose vertices come next.
		assertEquals((float) minY, data.getFloat(4 * PoleShape.VERTEX_BYTES + 4), mount.name());
	}

	@Test
	void aRibbonMeetsTheHeadsOfTurnedPoles() {
		// Heads at 9.14, 1, 0.5 and 0.5, 4.14, 0.5.
		set.place(new PolePosition(10, 16, 0, Mount.WEST, 0), true, TetherRules.DEFAULT, TestSets.CLEAR);
		set.place(new PolePosition(0, 80, 0, Mount.CEILING, 0), false, TetherRules.DEFAULT, TestSets.CLEAR);
		try (CellGeometry geometry = build(0)) {
			int first = ribbonVertex(0);
			int last = ribbonVertex(geometry.ribbonVertices - 1);
			assertEquals(9.14F, geometry.data.getFloat(first), 1e-5);
			assertEquals(1, geometry.data.getFloat(first + 4), 1e-5);
			assertEquals(0.5F, geometry.data.getFloat(first + 8), 1e-5);
			assertEquals(0.5F, geometry.data.getFloat(last), 1e-5);
			assertEquals(4.14F, geometry.data.getFloat(last + 4), 1e-5);
			assertEquals(0.5F, geometry.data.getFloat(last + 8), 1e-5);
		}
	}

	/** The game draws those that are blocks. */
	@Test
	void ofAPoleThatIsABlockOnlyTheMarkIsDrawn() {
		for (TetherStyle style : TetherStyle.values()) {
			config.style = style;
			for (int kind : new int[] {PoleKinds.TETHER, PoleKinds.TORCH_TETHER}) {
				TetherSet single = single(PolePosition.onFloor(0, 0, 0), kind, true);
				assertPoleVertices(0, single, true);
				assertPoleVertices(style.shape(kind, true).vertices(), single, false);
				single.setMark(0, MarkColors.markOf(DyeColor.LIME));
				assertPoleVertices(style.mark(true).vertices(), single, true);
			}
			TetherSet drawn = single(PolePosition.onFloor(0, 0, 0), PoleKinds.DRAWN, false);
			assertPoleVertices(style.shape(PoleKinds.DRAWN, false).vertices(), drawn, true);
		}
	}

	private void assertPoleVertices(int expected, TetherSet single, boolean hasBlocks) {
		try (CellGeometry geometry = CellGeometry.build(single, single.cellOf(0), config, hasBlocks, LIGHT)) {
			assertEquals(expected, geometry.poleVertices);
			assertTrue(geometry.bounds.getYsize() >= 1);
			assertEquals(CellGeometry.ORIGIN_BYTES + expected * PoleShape.VERTEX_BYTES, geometry.data.limit());
		}
	}

	/** Upright and not mirrored on every side, with the top of the picture at the tip of the pole. */
	@Test
	void theTextureTurnsWithThePole() {
		PoleShape shape = new PoleShape(PoleShape.box(0.1, 0.7, 0.3, 0.2, 1, 0.4, PoleShape.PLAIN, PATCH));
		for (Mount mount : Mount.values()) {
			ByteBuffer data = ByteBuffer.allocate(shape.vertices() * PoleShape.VERTEX_BYTES).order(ByteOrder.nativeOrder());
			shape.write(data, 0, 0, 0, mount, 0, 0);
			for (int quad = 0; quad < shape.vertices(); quad += 4) {
				boolean isEnd = height(data, mount, quad) == height(data, mount, quad + 1)
						&& height(data, mount, quad) == height(data, mount, quad + 2);
				for (int vertex = quad; vertex < quad + 4; vertex++) {
					float right = fraction(data, vertex * PoleShape.VERTEX_BYTES + 20) * PoleShape.Patch.SHEET_SIZE;
					float down = fraction(data, vertex * PoleShape.VERTEX_BYTES + 22) * PoleShape.Patch.SHEET_SIZE;
					assertTrue(right > 4 && right < 6 && down > 8 && down < 14, mount.name());
					if (!isEnd) {
						assertEquals(height(data, mount, vertex) == 1 ? 8 : 14, down, 0.02, mount.name());
					}
				}
				// Two sides of the quad, on the texture: they turn the same way as the corners do seen from outside.
				float ax = place(data, quad + 1, 20) - place(data, quad, 20);
				float ay = place(data, quad + 1, 22) - place(data, quad, 22);
				float bx = place(data, quad + 2, 20) - place(data, quad + 1, 20);
				float by = place(data, quad + 2, 22) - place(data, quad + 1, 22);
				assertTrue(ax * by - ay * bx < 0, mount + ", quad " + quad);
			}
		}
	}

	private static float place(ByteBuffer data, int vertex, int offset) {
		return fraction(data, vertex * PoleShape.VERTEX_BYTES + offset);
	}

	/** How far from its base along the pole a vertex is. */
	private static float height(ByteBuffer data, Mount mount, int vertex) {
		int start = vertex * PoleShape.VERTEX_BYTES;
		return data.getFloat(start) * mount.x + data.getFloat(start + 4) * mount.y + data.getFloat(start + 8) * mount.z;
	}

	/** For both kinds of pole on every mount: below the head, in the mark's colour, lit as the style is. */
	@Test
	void aMarkedPoleHasABandOfItsColour() {
		int color = MarkColors.rgb(MarkColors.markOf(DyeColor.MAGENTA));
		for (TetherStyle style : TetherStyle.values()) {
			config.style = style;
			for (boolean anchor : new boolean[] {false, true}) {
				for (Mount mount : Mount.values()) {
					String what = style + " " + mount;
					PolePosition pole = new PolePosition(5, 70, 6, mount, 0);
					TetherSet single = new TetherSet();
					single.place(pole, anchor, TetherRules.DEFAULT, TestSets.CLEAR);
					single.setMark(0, MarkColors.markOf(DyeColor.MAGENTA));
					try (CellGeometry geometry = CellGeometry.build(single, single.cellOf(0), config, false, LIGHT)) {
						int plain = style.shape(PoleKinds.DRAWN, anchor).vertices();
						assertEquals(plain + style.mark(false).vertices(), geometry.poleVertices, what);
						int brightest = 0;
						double farthest = 0;
						for (int vertex = plain; vertex < geometry.poleVertices; vertex++) {
							int start = CellGeometry.ORIGIN_BYTES + vertex * PoleShape.VERTEX_BYTES;
							double x = geometry.data.getFloat(start) - pole.baseX();
							double y = geometry.data.getFloat(start + 4) - pole.baseY();
							double z = geometry.data.getFloat(start + 8) - pole.baseZ();
							double up = x * mount.x + y * mount.y + z * mount.z;
							assertTrue(up > 0.15 && up < 0.6, what);
							// Across the post only, on whichever two axes those are.
							farthest = Math.max(farthest, Math.max(Math.max(mount.x == 0 ? Math.abs(x) : 0,
									mount.y == 0 ? Math.abs(y) : 0), mount.z == 0 ? Math.abs(z) : 0));
							assertTrue(geometry.bounds.inflate(1e-6).contains(x + pole.baseX(), y + pole.baseY(),
									z + pole.baseZ()), what);
							brightest = Math.max(brightest, geometry.data.get(start + 12) & 0xFF);
							// Full where it glows, though no shader looks at it there.
							assertEquals(style.lit ? (int) pole.headX() : 15 << 4, geometry.data.getShort(start + 16), what);
						}
						assertEquals(color >> 16, brightest, what);
						assertEquals(0.09, farthest, 0.021, what);
					}
					single.setMark(0, Marks.NONE);
					try (CellGeometry geometry = CellGeometry.build(single, single.cellOf(0), config, false, LIGHT)) {
						assertEquals(style.shape(PoleKinds.DRAWN, anchor).vertices(), geometry.poleVertices, what);
					}
				}
			}
		}
	}

	/** From all four sides and along the post, whichever way the pole points. */
	@Test
	void aMarkFacesEveryDirection() {
		for (TetherStyle style : TetherStyle.values()) {
			for (Mount mount : Mount.values()) {
				checkMarkFacesEveryDirection(style.mark(false), mount, style + " " + mount);
				checkMarkFacesEveryDirection(style.mark(true), mount, style + " on a block " + mount);
			}
		}
	}

	private static void checkMarkFacesEveryDirection(PoleShape mark, Mount mount, String what) {
		int vertices = mark.vertices();
		ByteBuffer data = ByteBuffer.allocate(vertices * PoleShape.VERTEX_BYTES).order(ByteOrder.nativeOrder());
		mark.write(data, 0, 0, 0, mount, 0, 0);
		double[][] area = new double[3][2];
		for (int quad = 0; quad < vertices; quad += 4) {
			for (int axis = 0; axis < 3; axis++) {
				int next = (axis + 1) % 3;
				int last = (axis + 2) % 3;
				// The part along this axis of the cross product of two sides, which points to the front.
				double toFront = side(data, quad, 0, next) * side(data, quad, 1, last)
						- side(data, quad, 0, last) * side(data, quad, 1, next);
				area[axis][toFront > 0 ? 0 : 1] += Math.abs(toFront);
			}
		}
		for (double[] both : area) {
			assertTrue(Math.min(both[0], both[1]) > 0.02, what);
		}
	}

	/** One coordinate of the way from a corner of a quad to the next. */
	private static double side(ByteBuffer data, int quad, int corner, int axis) {
		int start = (quad + corner) * PoleShape.VERTEX_BYTES + axis * Float.BYTES;
		return data.getFloat(start + PoleShape.VERTEX_BYTES) - data.getFloat(start);
	}

	@Test
	void everyMarkIsADyeOfItsOwn() {
		for (DyeColor dye : DyeColor.VALUES) {
			int mark = MarkColors.markOf(dye);
			assertTrue(mark != Marks.NONE && Marks.isMark(mark));
		}
		assertEquals(Marks.COLORS, DyeColor.VALUES.size());
		assertEquals(Marks.COLORS, DyeColor.VALUES.stream().mapToInt(MarkColors::markOf).map(MarkColors::rgb).distinct()
				.count());
	}

	private static int ribbonVertex(int vertex) {
		return CellGeometry.ORIGIN_BYTES + vertex * RibbonShape.VERTEX_BYTES;
	}

	private static boolean hasPoleVertexOf(CellGeometry geometry, int color) {
		int poles = ribbonVertex(geometry.ribbonVertices);
		for (int vertex = 0; vertex < geometry.poleVertices; vertex++) {
			int start = poles + vertex * PoleShape.VERTEX_BYTES + 12;
			if (geometry.data.get(start) == (byte) (color >> 16) && geometry.data.get(start + 1) == (byte) (color >> 8)
					&& geometry.data.get(start + 2) == (byte) color) {
				return true;
			}
		}
		return false;
	}
}
