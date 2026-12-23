package com.aidandevelops.tetherline.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.TestSets;
import com.aidandevelops.tetherline.core.TetherCell;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;

class CellGeometryTest {
	private final TetherSet set = new TetherSet();
	private final TetherlineConfig config = new TetherlineConfig();

	private void place(int x, int z, boolean anchor) {
		set.place(x, 64 * 16, z, anchor, TetherRules.DEFAULT, TestSets.CLEAR);
	}

	private CellGeometry build(long cell) {
		return CellGeometry.build(set, cell, config);
	}

	@Test
	void ribbonsRunFromHeadToHeadAndCarryThePathDistance() {
		place(-10, 0, true);
		place(-22, 0, false);
		try (CellGeometry geometry = build(TetherCell.containing(-10, 64 * 16, 0))) {
			assertEquals(RibbonShape.vertices(12), geometry.ribbonVertices);
			assertEquals(PoleShape.vertices(true) + PoleShape.vertices(false), geometry.poleVertices);
			ByteBuffer data = geometry.data;
			assertEquals(-32, data.getInt(0));
			assertEquals(64, data.getInt(4));
			int last = CellGeometry.ORIGIN_BYTES + (geometry.ribbonVertices - 1) * RibbonShape.VERTEX_BYTES;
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
				int start = CellGeometry.ORIGIN_BYTES + vertex * RibbonShape.VERTEX_BYTES;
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
				int start = CellGeometry.ORIGIN_BYTES + vertex * RibbonShape.VERTEX_BYTES;
				assertEquals((float) TetherSet.HEAD_HEIGHT, geometry.data.getFloat(start + 4));
			}
			// The poles of a cell come in no particular order.
			assertTrue(hasPoleVertexOf(geometry, 0x102030));
			assertTrue(hasPoleVertexOf(geometry, 0xFFFFFF));
			assertFalse(hasPoleVertexOf(geometry, TetherStyle.DEFAULT_ANCHOR_COLOR));
		}
	}

	private static boolean hasPoleVertexOf(CellGeometry geometry, int color) {
		int poles = CellGeometry.ORIGIN_BYTES + geometry.ribbonVertices * RibbonShape.VERTEX_BYTES;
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
