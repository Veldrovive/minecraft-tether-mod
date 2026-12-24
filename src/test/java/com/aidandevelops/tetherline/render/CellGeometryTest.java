package com.aidandevelops.tetherline.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import net.minecraft.util.LightCoordsUtil;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.TestSets;
import com.aidandevelops.tetherline.core.TetherCell;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;

class CellGeometryTest {
	/** Block light that tells where it was asked for, along x. */
	private static final LightSource LIGHT = (x, y, z) -> LightCoordsUtil.smoothPack((int) x, 240);

	private final TetherSet set = new TetherSet();
	private final TetherlineConfig config = new TetherlineConfig();

	private void place(int x, int z, boolean anchor) {
		set.place(x, 64 * 16, z, anchor, TetherRules.DEFAULT, TestSets.CLEAR);
	}

	private CellGeometry build(long cell) {
		return CellGeometry.build(set, cell, config, LIGHT);
	}

	@Test
	void ribbonsRunFromHeadToHeadAndCarryThePathDistance() {
		place(-10, 0, true);
		place(-22, 0, false);
		try (CellGeometry geometry = build(TetherCell.containing(-10, 64 * 16, 0))) {
			assertEquals(RibbonShape.vertices(12), geometry.ribbonVertices);
			assertEquals(TetherStyle.GLOW.shape(true).vertices() + TetherStyle.GLOW.shape(false).vertices(),
					geometry.poleVertices);
			ByteBuffer data = geometry.data;
			assertEquals(-32, data.getInt(0));
			assertEquals(64, data.getInt(4));
			int last = ribbonVertex(geometry.ribbonVertices - 1);
			assertEquals(22.5F, data.getFloat(CellGeometry.ORIGIN_BYTES));
			assertEquals((float) TetherSet.HEAD_HEIGHT, data.getFloat(CellGeometry.ORIGIN_BYTES + 4));
			assertEquals(0, data.getFloat(CellGeometry.ORIGIN_BYTES + 16));
			assertEquals(10.5F, data.getFloat(last));
			assertEquals((float) TetherSet.HEAD_HEIGHT, data.getFloat(last + 4));
			assertEquals(12, data.getFloat(last + 16));
			assertEquals(64 + PoleShape.height(true), geometry.bounds.maxY, 1e-9);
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
			assertEquals(RibbonShape.vertices(10), lower.ribbonVertices);
			assertEquals(0, higher.ribbonVertices);
			assertTrue(lower.bounds.maxX >= 40.5);
		}
	}

	@Test
	void droopAndPoleColoursComeFromTheSettings() {
		place(0, 0, true);
		place(8, 0, false);
		config.droopPercent = 0;
		config.tetherColor = 0xFFFFFF;
		config.anchorColor = 0x102030;
		try (CellGeometry geometry = build(TetherCell.containing(0, 64 * 16, 0))) {
			for (int vertex = 0; vertex < geometry.ribbonVertices; vertex++) {
				int start = ribbonVertex(vertex);
				assertEquals((float) TetherSet.HEAD_HEIGHT, geometry.data.getFloat(start + 4));
			}
			// The poles of a cell come in no particular order.
			assertTrue(hasPoleVertexOf(geometry, 0x102030));
			assertTrue(hasPoleVertexOf(geometry, 0xFFFFFF));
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
			for (int vertex = 0; vertex < RibbonShape.vertices(12); vertex++) {
				double along = fraction(geometry.data, ribbonVertex(vertex) + 24)
						* fraction(geometry.data, ribbonVertex(vertex) + 26) * RibbonShape.MAX_LENGTH;
				assertTrue(along >= previous);
				// From one end of the link, in blocks; which end the vertices start at is all the same.
				assertEquals(Math.abs(geometry.data.getFloat(ribbonVertex(vertex))
						- geometry.data.getFloat(ribbonVertex(0))), along, 0.002);
				previous = along;
			}
			assertEquals(12, previous, 0.001);
		}
	}

	/** As {@code ribbon.vsh} works them out, to pin the line at both poles. */
	@Test
	void everyVertexTellsThePathDistancesOfBothEnds() {
		assertEndsAreTold(new double[] {20, 36}, 16, 20, 36);
		assertEndsAreTold(new double[] {33, 20}, 13, 33, 20);
		assertEndsAreTold(new double[] {10, 14}, 12, 10, 14);
		assertEndsAreTold(new double[] {0, 0}, 14.5, 0, 0);
		assertEndsAreTold(new double[] {1000, 1048}, 48, 1000, 1048);
		assertEndsAreTold(new double[] {7, TetherSet.UNREACHABLE}, 9, 7, 16);
		assertEndsAreTold(new double[] {TetherSet.UNREACHABLE, 7}, 9, 16, 7);
	}

	private static void assertEndsAreTold(double[] distances, double length, double atStart, double atEnd) {
		int vertices = RibbonShape.vertices(length);
		ByteBuffer data = ByteBuffer.allocate(vertices * RibbonShape.VERTEX_BYTES).order(ByteOrder.nativeOrder());
		RibbonShape.write(data, 0, 0, 0, distances[0], length, 0, 0, distances[1], 5, t -> 0);
		for (int vertex = 0; vertex < vertices; vertex++) {
			int start = vertex * RibbonShape.VERTEX_BYTES;
			float pathDistance = data.getFloat(start + 16);
			float fold = fraction(data, start + 22);
			float place = fraction(data, start + 24);
			double told = fraction(data, start + 26) * RibbonShape.MAX_LENGTH;
			assertEquals(length, told, 0.001);
			boolean grows = place < fold || fold == 1;
			double from = grows ? pathDistance - place * told : pathDistance + (place - 2 * fold) * told;
			assertEquals(atStart, from, 0.005);
			assertEquals(atEnd, from + (2 * fold - 1) * told, 0.005);
		}
		assertEquals(0, fraction(data, 24));
		assertEquals(1, fraction(data, (vertices - 1) * RibbonShape.VERTEX_BYTES + 24));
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
			assertEquals(0, geometry.data.getShort(ribbonVertex(0) + 20));
			assertEquals(0, geometry.data.getInt(ribbonVertex(geometry.ribbonVertices) + 16));
		}
		config.style = TetherStyle.ROPE;
		try (CellGeometry geometry = build(cell)) {
			assertEquals(33, geometry.data.get(ribbonVertex(0) + 20));
			assertEquals((byte) 240, geometry.data.get(ribbonVertex(0) + 21));
			assertEquals(45, geometry.data.get(ribbonVertex(geometry.ribbonVertices - 1) + 20));
			int pole = geometry.data.getShort(ribbonVertex(geometry.ribbonVertices) + 16);
			assertTrue(pole == 33 || pole == 45);
		}
	}

	@Test
	void polesOfEveryStyleHaveTheSameSizeAndShowAnAnchor() {
		for (TetherStyle style : TetherStyle.values()) {
			config.style = style;
			config.anchorColor = 0xFFFFFF;
			for (boolean anchor : new boolean[] {false, true}) {
				TetherSet single = new TetherSet();
				single.place(0, 0, 0, anchor, TetherRules.DEFAULT, TestSets.CLEAR);
				try (CellGeometry geometry = CellGeometry.build(single, TetherCell.containing(0, 0, 0), config, LIGHT)) {
					float top = 0;
					for (int vertex = 0; vertex < geometry.poleVertices; vertex++) {
						int start = CellGeometry.ORIGIN_BYTES + vertex * PoleShape.VERTEX_BYTES;
						assertEquals(0.5, geometry.data.getFloat(start), PoleShape.MAX_RADIUS + 1e-6, style.name());
						assertEquals(0.5, geometry.data.getFloat(start + 8), PoleShape.MAX_RADIUS + 1e-6, style.name());
						assertTrue(geometry.data.getFloat(start + 4) >= 0, style.name());
						top = Math.max(top, geometry.data.getFloat(start + 4));
					}
					assertEquals(PoleShape.height(anchor), top, 1e-6, style.name());
					assertEquals(anchor, hasPoleVertexOf(geometry, 0xFFFFFF), style.name());
				}
			}
		}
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
