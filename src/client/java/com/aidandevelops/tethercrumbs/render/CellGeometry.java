package com.aidandevelops.tethercrumbs.render;

import java.nio.ByteBuffer;

import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import org.lwjgl.system.MemoryUtil;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherCell;
import com.aidandevelops.tethercrumbs.core.TetherSet;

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
	/** Of the light in it, as from {@link CellLight}. */
	final long lightSignature;

	private CellGeometry(ByteBuffer data, int ribbonVertices, int poleVertices, AABB bounds,
			long lightSignature) {
		this.data = data;
		this.ribbonVertices = ribbonVertices;
		this.poleVertices = poleVertices;
		this.bounds = bounds;
		this.lightSignature = lightSignature;
	}

	/**
	 * Reads a cell's poles and links straight from the set. The cell must hold at least one pole.
	 *
	 * @param hasBlocks whether poles of the kinds that are blocks are there as such, so that the game draws them
	 * @param light     only asked where the style is lit by the world
	 */
	public static CellGeometry build(TetherSet set, long cell, TetherCrumbsConfig config, boolean hasBlocks, LightSource light) {
		Builder builder = new Builder(set, cell, config, hasBlocks, light);
		set.forEachLinkIn(cell, builder::countLink);
		set.forEachPoleIn(cell, builder::countPole);
		builder.allocate();
		try {
			set.forEachLinkIn(cell, builder::addLink);
			builder.checkFilledTo(ORIGIN_BYTES + builder.ribbonVertices * RibbonShape.VERTEX_BYTES);
			set.forEachPoleIn(cell, builder::addPole);
			builder.checkFilledTo(builder.data.capacity());
			return builder.finish();
		} catch (RuntimeException e) {
			MemoryUtil.memFree(builder.data);
			throw e;
		}
	}

	private static final class Builder {
		/** The width and the wiggle are not in the mesh, and change without a new one: the bounds allow for the greatest. */
		private static final double MAX_WIGGLE = TetherCrumbsConfig.WIGGLE_HEIGHT_CM.max() / 100.0;
		private final double maxRibbonRadius;

		private final TetherSet set;
		private final TetherStyle style;
		private final boolean hasBlocks;
		private final LightSource light;
		private final int droopPercent;
		private final int bandColor;
		private final int anchorColor;
		private final int originX;
		private final int originY;
		private final int originZ;
		private int ribbonVertices;
		private int poleVertices;
		private ByteBuffer data;
		private long lightSignature;

		// Relative to the origin.
		private double minX = Double.POSITIVE_INFINITY;
		private double minY = Double.POSITIVE_INFINITY;
		private double minZ = Double.POSITIVE_INFINITY;
		private double maxX = Double.NEGATIVE_INFINITY;
		private double maxY = Double.NEGATIVE_INFINITY;
		private double maxZ = Double.NEGATIVE_INFINITY;

		Builder(TetherSet set, long cell, TetherCrumbsConfig config, boolean hasBlocks, LightSource light) {
			this.set = set;
			this.hasBlocks = hasBlocks;
			style = config.style;
			LightSource source = style.lit ? light : LightSource.NONE;
			this.light = (x, y, z) -> {
				int packed = source.at(x, y, z);
				lightSignature = CellLight.next(lightSignature, packed);
				return packed;
			};
			maxRibbonRadius = TetherCrumbsConfig.RIBBON_WIDTH.max() * style.lineWidth / 2.0;
			droopPercent = config.droopPercent;
			bandColor = ARGB.srgbLerp(TetherLook.BAND_WHITENESS, config.tetherColor, 0xFFFFFF);
			anchorColor = config.anchorColor;
			originX = TetherCell.x(cell) * TetherCell.SIZE;
			originY = TetherCell.y(cell) * TetherCell.SIZE;
			originZ = TetherCell.z(cell) * TetherCell.SIZE;
		}

		void countLink(int lowerId, int higherId) {
			ribbonVertices += RibbonShape.vertices(segments(lowerId, higherId));
		}

		/** The one place this comes from, for counting and for writing. */
		private int segments(int lowerId, int higherId) {
			return RibbonCurve.segments(set.length(lowerId, higherId));
		}

		void countPole(int id) {
			boolean isBlock = isBlock(id);
			if (!isBlock) {
				poleVertices += style.shape(set.kind(id), set.isAnchor(id)).vertices();
			}
			if (set.mark(id) != Marks.NONE) {
				poleVertices += style.mark(isBlock).vertices();
			}
		}

		private boolean isBlock(int id) {
			return BlockPoles.isBlock(set.kind(id), hasBlocks);
		}

		void allocate() {
			data = MemoryUtil.memAlloc(ORIGIN_BYTES + ribbonVertices * RibbonShape.VERTEX_BYTES
					+ poleVertices * PoleShape.VERTEX_BYTES);
			data.putInt(originX).putInt(originY).putInt(originZ);
		}

		/** Too much does not fit in the buffer, but too little would have the GPU draw what is not there. */
		void checkFilledTo(int bytes) {
			if (data.position() != bytes) {
				throw new IllegalStateException("Wrote " + data.position() + " bytes where " + bytes + " were counted");
			}
		}

		void addLink(int lowerId, int higherId) {
			PolePosition from = set.position(lowerId);
			PolePosition to = set.position(higherId);
			double fromX = from.headX() - originX;
			double fromY = from.headY() - originY;
			double fromZ = from.headZ() - originZ;
			double toX = to.headX() - originX;
			double toY = to.headY() - originY;
			double toZ = to.headZ() - originZ;
			RibbonShape.write(data, segments(lowerId, higherId), fromX, fromY, fromZ, set.distance(lowerId), set.hops(lowerId),
					toX, toY, toZ, set.distance(higherId), set.hops(higherId), droopPercent,
					t -> CellLight.onLink(light, originX, originY, originZ, fromX, fromY, fromZ, toX, toY, toZ, t));
			double sag = RibbonCurve.sag(set.length(lowerId, higherId), droopPercent);
			includeEnd(fromX, fromY, fromZ, sag);
			includeEnd(toX, toY, toZ, sag);
		}

		private void includeEnd(double x, double y, double z, double sag) {
			include(x - maxRibbonRadius, y - sag - MAX_WIGGLE, z - maxRibbonRadius,
					x + maxRibbonRadius, y + MAX_WIGGLE, z + maxRibbonRadius);
		}

		void addPole(int id) {
			PolePosition pole = set.position(id);
			int kind = set.kind(id);
			boolean anchor = set.isAnchor(id);
			double x = pole.baseX() - originX;
			double y = pole.baseY() - originY;
			double z = pole.baseZ() - originZ;
			int lightAtHead = light.at(pole.headX(), pole.headY(), pole.headZ());
			boolean isBlock = isBlock(id);
			if (!isBlock) {
				style.shape(kind, anchor).write(data, x, y, z, pole.mount(), anchor ? anchorColor : bandColor, lightAtHead);
			}
			int mark = set.mark(id);
			if (mark != Marks.NONE) {
				style.mark(isBlock).write(data, x, y, z, pole.mount(), MarkColors.rgb(mark), lightAtHead);
			}
			AABB box = PoleShape.bounds(pole, kind, anchor, PoleShape.MAX_RADIUS).move(-originX, -originY, -originZ);
			include(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
		}

		private void include(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
			minX = Math.min(minX, fromX);
			minY = Math.min(minY, fromY);
			minZ = Math.min(minZ, fromZ);
			maxX = Math.max(maxX, toX);
			maxY = Math.max(maxY, toY);
			maxZ = Math.max(maxZ, toZ);
		}

		CellGeometry finish() {
			AABB bounds = new AABB(minX, minY, minZ, maxX, maxY, maxZ).move(originX, originY, originZ);
			return new CellGeometry(data.flip(), ribbonVertices, poleVertices, bounds, lightSignature);
		}
	}

	@Override
	public void close() {
		MemoryUtil.memFree(data);
	}
}
