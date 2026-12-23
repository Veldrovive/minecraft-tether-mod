package com.aidandevelops.tetherline.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.world.phys.AABB;

/** One cell's geometry on the GPU: a single buffer that is written once and drawn every frame. */
final class CellMesh implements AutoCloseable {
	private static final int INDICES_PER_QUAD = 6;
	private static final int VERTICES_PER_QUAD = 4;

	final AABB bounds;
	final GpuBufferSlice origin;
	final GpuBufferSlice ribbons;
	final GpuBufferSlice poles;
	final int ribbonIndices;
	final int poleIndices;
	private final GpuBuffer buffer;

	CellMesh(CellGeometry geometry) {
		buffer = RenderSystem.getDevice().createBuffer(() -> "Tetherline cell", GpuBuffer.USAGE_VERTEX, geometry.data);
		bounds = geometry.bounds;
		int ribbonBytes = geometry.ribbonVertices * CellGeometry.RIBBON_VERTEX_BYTES;
		int poleBytes = geometry.poleVertices * PoleShape.VERTEX_BYTES;
		origin = buffer.slice(0, CellGeometry.ORIGIN_BYTES);
		ribbons = buffer.slice(CellGeometry.ORIGIN_BYTES, ribbonBytes);
		poles = buffer.slice(CellGeometry.ORIGIN_BYTES + ribbonBytes, poleBytes);
		ribbonIndices = geometry.ribbonVertices / VERTICES_PER_QUAD * INDICES_PER_QUAD;
		poleIndices = geometry.poleVertices / VERTICES_PER_QUAD * INDICES_PER_QUAD;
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
