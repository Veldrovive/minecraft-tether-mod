package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.lwjgl.system.MemoryUtil;

/**
 * The vertices of one cell in native memory, ready to be copied to the GPU: the cell's origin, then the ribbon
 * quads, then the pole quads. Needs no GPU, so it can be built on any thread. Must be closed.
 */
public final class CellGeometry implements AutoCloseable {
	/** Position (3 floats), tangent and side (4 bytes), path distance (1 float). */
	static final int RIBBON_VERTEX_BYTES = 20;
	/** Block position of the cell's corner (3 ints), which vertex positions are relative to. */
	static final int ORIGIN_BYTES = 12;

	private static final int VERTICES_PER_QUAD = 4;
	private static final float SIGNED_BYTE_MAX = 127.0F;

	private static final class Bounds {
		private double minX = Double.POSITIVE_INFINITY;
		private double minY = Double.POSITIVE_INFINITY;
		private double minZ = Double.POSITIVE_INFINITY;
		private double maxX = Double.NEGATIVE_INFINITY;
		private double maxY = Double.NEGATIVE_INFINITY;
		private double maxZ = Double.NEGATIVE_INFINITY;

		void include(double x, double y, double z) {
			minX = Math.min(minX, x);
			minY = Math.min(minY, y);
			minZ = Math.min(minZ, z);
			maxX = Math.max(maxX, x);
			maxY = Math.max(maxY, y);
			maxZ = Math.max(maxZ, z);
		}

		AABB toBox() {
			return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
		}
	}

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

	public static CellGeometry build(long cellKey, CellContents contents) {
		int ribbonVertices = 0;
		for (Link link : contents.links()) {
			ribbonVertices += RibbonCurve.segments(link.length()) * VERTICES_PER_QUAD;
		}
		int poleVertices = contents.poles().size() * PoleShape.VERTICES;

		int originX = BlockPos.getX(cellKey) * CellContents.SIZE;
		int originY = BlockPos.getY(cellKey) * CellContents.SIZE;
		int originZ = BlockPos.getZ(cellKey) * CellContents.SIZE;
		Bounds bounds = new Bounds();
		ByteBuffer data = MemoryUtil.memAlloc(ORIGIN_BYTES + ribbonVertices * RIBBON_VERTEX_BYTES
				+ poleVertices * PoleShape.VERTEX_BYTES);
		data.putInt(originX).putInt(originY).putInt(originZ);
		for (Link link : contents.links()) {
			writeRibbon(data, link, originX, originY, originZ);
			includeHead(bounds, link.from());
			includeHead(bounds, link.to());
		}
		for (Pole pole : contents.poles()) {
			PoleShape.write(data, pole.x() - originX, pole.y() - originY, pole.z() - originZ, pole.anchor());
			includePole(bounds, pole);
		}
		return new CellGeometry(data.flip(), ribbonVertices, poleVertices, bounds.toBox());
	}

	private static void writeRibbon(ByteBuffer out, Link link, int originX, int originY, int originZ) {
		double length = link.length();
		double sag = RibbonCurve.sag(length);
		int segments = RibbonCurve.segments(length);
		// Both quads at a joint use the tangent of the curve there, so the strip has no gaps when it bends.
		for (int segment = 0; segment < segments; segment++) {
			double start = (double) segment / segments;
			double end = (double) (segment + 1) / segments;
			writeRibbonVertex(out, link, originX, originY, originZ, sag, start, -1);
			writeRibbonVertex(out, link, originX, originY, originZ, sag, start, 1);
			writeRibbonVertex(out, link, originX, originY, originZ, sag, end, 1);
			writeRibbonVertex(out, link, originX, originY, originZ, sag, end, -1);
		}
	}

	private static void writeRibbonVertex(ByteBuffer out, Link link, int originX, int originY, int originZ,
			double sag, double t, int side) {
		Pole from = link.from();
		double dx = link.to().x() - from.x();
		double dy = link.to().headY() - from.headY();
		double dz = link.to().z() - from.z();
		double slope = dy + RibbonCurve.slope(sag, t);
		double tangentLength = Math.sqrt(dx * dx + slope * slope + dz * dz);

		out.putFloat((float) (from.x() + dx * t - originX));
		out.putFloat((float) (from.headY() + dy * t + RibbonCurve.offset(sag, t) - originY));
		out.putFloat((float) (from.z() + dz * t - originZ));
		out.put(signedByte(dx / tangentLength));
		out.put(signedByte(slope / tangentLength));
		out.put(signedByte(dz / tangentLength));
		out.put(signedByte(side));
		out.putFloat((float) (link.fromDistance() + (link.toDistance() - link.fromDistance()) * t));
	}

	private static byte signedByte(double unit) {
		return (byte) Math.round(unit * SIGNED_BYTE_MAX);
	}

	private static void includeHead(Bounds bounds, Pole pole) {
		bounds.include(pole.x(), pole.headY() - TetherStyle.MAX_SAG, pole.z());
		bounds.include(pole.x(), pole.headY(), pole.z());
	}

	private static void includePole(Bounds bounds, Pole pole) {
		double radius = PoleShape.MAX_RADIUS;
		bounds.include(pole.x() - radius, pole.y(), pole.z() - radius);
		bounds.include(pole.x() + radius, pole.y() + PoleShape.height(pole.anchor()), pole.z() + radius);
	}

	@Override
	public void close() {
		MemoryUtil.memFree(data);
	}
}
