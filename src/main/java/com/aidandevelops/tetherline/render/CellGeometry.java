package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;

import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import org.lwjgl.system.MemoryUtil;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.TetherCell;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * The vertices of one cell in native memory, ready to be copied to the GPU: the cell's origin, then the ribbon
 * quads, then the pole quads. Needs no GPU, but reads the set, so it is built on the set's thread. Must be closed.
 */
public final class CellGeometry implements AutoCloseable {
	/** Block position of the cell's corner (3 ints), which vertex positions are relative to. */
	static final int ORIGIN_BYTES = 12;
	static final int VERTICES_PER_QUAD = 4;

	final ByteBuffer data;
	final int ribbonVertices;
	final int poleVertices;
	final AABB bounds;

	private CellGeometry(ByteBuffer data, int ribbonVertices, int poleVertices, AABB bounds) {
		this.data = data;
		this.ribbonVertices = ribbonVertices;
		this.poleVertices = poleVertices;
		this.bounds = bounds;
	}

	/** Reads a cell's poles and links straight from the set. The cell must hold at least one pole. */
	public static CellGeometry build(TetherSet set, long cell, TetherlineConfig config) {
		Builder builder = new Builder(set, cell, config);
		set.forEachLinkIn(cell, builder::countLink);
		set.forEachPoleIn(cell, builder::countPole);
		builder.allocate();
		set.forEachLinkIn(cell, builder::addLink);
		set.forEachPoleIn(cell, builder::addPole);
		return builder.finish();
	}

	private static final class Builder {
		/** The width is not in the mesh and can change without a new one, so the bounds allow for the greatest. */
		private static final double MAX_RIBBON_RADIUS = TetherlineConfig.RIBBON_WIDTH.max() / 2.0;

		private final TetherSet set;
		private final int droopPercent;
		private final int bandColor;
		private final int anchorColor;
		private final int originX;
		private final int originY;
		private final int originZ;
		private int ribbonVertices;
		private int poleVertices;
		private ByteBuffer data;

		// Relative to the origin.
		private double minX = Double.POSITIVE_INFINITY;
		private double minY = Double.POSITIVE_INFINITY;
		private double minZ = Double.POSITIVE_INFINITY;
		private double maxX = Double.NEGATIVE_INFINITY;
		private double maxY = Double.NEGATIVE_INFINITY;
		private double maxZ = Double.NEGATIVE_INFINITY;

		Builder(TetherSet set, long cell, TetherlineConfig config) {
			this.set = set;
			droopPercent = config.droopPercent;
			bandColor = ARGB.srgbLerp(TetherStyle.BAND_WHITENESS, config.tetherColor, 0xFFFFFF);
			anchorColor = config.anchorColor;
			originX = TetherCell.x(cell) * TetherCell.SIZE;
			originY = TetherCell.y(cell) * TetherCell.SIZE;
			originZ = TetherCell.z(cell) * TetherCell.SIZE;
		}

		void countLink(int lowerId, int higherId) {
			ribbonVertices += RibbonShape.vertices(set.length(lowerId, higherId));
		}

		void countPole(int id) {
			poleVertices += PoleShape.vertices(set.isAnchor(id));
		}

		void allocate() {
			data = MemoryUtil.memAlloc(ORIGIN_BYTES + ribbonVertices * RibbonShape.VERTEX_BYTES
					+ poleVertices * PoleShape.VERTEX_BYTES);
			data.putInt(originX).putInt(originY).putInt(originZ);
		}

		void addLink(int lowerId, int higherId) {
			double fromX = x(lowerId);
			double fromY = y(lowerId) + TetherSet.HEAD_HEIGHT;
			double fromZ = z(lowerId);
			double toX = x(higherId);
			double toY = y(higherId) + TetherSet.HEAD_HEIGHT;
			double toZ = z(higherId);
			RibbonShape.write(data, fromX, fromY, fromZ, set.distance(lowerId), toX, toY, toZ, set.distance(higherId),
					droopPercent);
			double sag = RibbonCurve.sag(set.length(lowerId, higherId), droopPercent);
			include(fromX, fromY - sag, fromY, fromZ, MAX_RIBBON_RADIUS);
			include(toX, toY - sag, toY, toZ, MAX_RIBBON_RADIUS);
		}

		void addPole(int id) {
			boolean anchor = set.isAnchor(id);
			PoleShape.write(data, x(id), y(id), z(id), anchor, anchor ? anchorColor : bandColor);
			include(x(id), y(id), y(id) + PoleShape.height(anchor), z(id), PoleShape.MAX_RADIUS);
		}

		private double x(int id) {
			return set.blockX(id) + 0.5 - originX;
		}

		private double y(int id) {
			return set.ySixteenths(id) / 16.0 - originY;
		}

		private double z(int id) {
			return set.blockZ(id) + 0.5 - originZ;
		}

		private void include(double x, double bottom, double top, double z, double radius) {
			minX = Math.min(minX, x - radius);
			minY = Math.min(minY, bottom);
			minZ = Math.min(minZ, z - radius);
			maxX = Math.max(maxX, x + radius);
			maxY = Math.max(maxY, top);
			maxZ = Math.max(maxZ, z + radius);
		}

		CellGeometry finish() {
			AABB bounds = new AABB(minX, minY, minZ, maxX, maxY, maxZ).move(originX, originY, originZ);
			return new CellGeometry(data.flip(), ribbonVertices, poleVertices, bounds);
		}
	}

	@Override
	public void close() {
		MemoryUtil.memFree(data);
	}
}
