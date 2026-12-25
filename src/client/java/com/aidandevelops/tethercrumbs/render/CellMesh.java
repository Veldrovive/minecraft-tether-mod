package com.aidandevelops.tethercrumbs.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.world.phys.AABB;

/** One cell's geometry on the GPU: a single buffer that is written once and drawn every frame. */
final class CellMesh implements AutoCloseable {
	private static final int INDICES_PER_QUAD = 6;

	final AABB bounds;
	final long lightSignature;
	final GpuBufferSlice origin;
	final GpuBufferSlice ribbons;
	final GpuBufferSlice poles;
	final int ribbonIndices;
	final int poleIndices;
	private final GpuBuffer buffer;

	CellMesh(CellGeometry geometry) {
		buffer = RenderSystem.getDevice().createBuffer(() -> "Tether Crumbs cell", GpuBuffer.USAGE_VERTEX,
				geometry.data);
		bounds = geometry.bounds;
		lightSignature = geometry.lightSignature;
		int ribbonBytes = geometry.ribbonVertices * RibbonShape.VERTEX_BYTES;
		int poleBytes = geometry.poleVertices * PoleShape.VERTEX_BYTES;
		origin = buffer.slice(0, CellGeometry.ORIGIN_BYTES);
		ribbons = buffer.slice(CellGeometry.ORIGIN_BYTES, ribbonBytes);
		poles = buffer.slice(CellGeometry.ORIGIN_BYTES + ribbonBytes, poleBytes);
		ribbonIndices = indices(geometry.ribbonVertices);
		poleIndices = indices(geometry.poleVertices);
	}

	/** How many indices of the game's shared quad index buffer draw this many vertices. */
	static int indices(int vertices) {
		return vertices / CellGeometry.VERTICES_PER_QUAD * INDICES_PER_QUAD;
	}

	long bytes() {
		return buffer.size();
	}

	/** Safe while a frame that uses the buffer is still being drawn: the device frees it after that frame. */
	@Override
	public void close() {
		buffer.close();
	}
}
