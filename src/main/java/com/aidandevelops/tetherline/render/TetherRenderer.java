package com.aidandevelops.tetherline.render;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderPassRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Draws all poles and ribbons. The world is divided into cells; each cell near the camera has a mesh on the GPU that
 * is built once, so a frame costs two draws per visible cell and nothing per tether. Render thread only.
 */
public final class TetherRenderer {
	private static final TetherRenderer INSTANCE = new TetherRenderer();
	/** Keeps the frame smooth when many cells come into range at once. */
	private static final int MAX_MESHES_PER_FRAME = 8;
	private static final int CELL_RANGE = Math.ceilDiv(TetherStyle.DRAW_DISTANCE, CellContents.SIZE);

	private static final class Cell {
		final long key;
		final CellContents contents;
		CellMesh mesh;

		Cell(long key, CellContents contents) {
			this.key = key;
			this.contents = contents;
		}

		double distanceSquared(Vec3 point) {
			double half = CellContents.SIZE / 2.0;
			return point.distanceToSqr(BlockPos.getX(key) * CellContents.SIZE + half,
					BlockPos.getY(key) * CellContents.SIZE + half, BlockPos.getZ(key) * CellContents.SIZE + half);
		}

		void closeMesh() {
			if (mesh != null) {
				mesh.close();
				mesh = null;
			}
		}
	}

	/**
	 * What the renderer holds and did in the last frame.
	 *
	 * @param buildNanos time spent building and uploading meshes since the last {@link #clear}
	 */
	public record Stats(int cells, int meshedCells, int visibleCells, int drawCalls, long meshBytes, long buildNanos) {
	}

	private final Long2ObjectMap<Cell> cells = new Long2ObjectOpenHashMap<>();
	private List<Cell> nearCells = new ArrayList<>();
	private final ArrayDeque<Cell> cellsToMesh = new ArrayDeque<>();
	private final List<CellMesh> visibleMeshes = new ArrayList<>();
	private long nearCentre;
	private boolean nearCellsStale;
	private FrameUniforms uniforms;
	private int drawCalls;
	private long buildNanos;

	private TetherRenderer() {
	}

	public static TetherRenderer get() {
		return INSTANCE;
	}

	public void register() {
		LevelRenderEvents.BEFORE_RENDER_PASS.register(this::prepare);
		// With the solid geometry, not the translucent: that part of the frame is the same in both of the game's
		// transparency modes, and water and glass in front of a ribbon then blend over it.
		LevelRenderEvents.AFTER_SOLID_FEATURES.register(this::draw);
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> clear());
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(this::clear));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> close());
	}

	/** Sets what a cell holds, replacing what it held. */
	public void setCell(long key, CellContents contents) {
		Cell previous = cells.put(key, new Cell(key, contents));
		if (previous != null) {
			previous.closeMesh();
		}
		nearCellsStale = true;
	}

	public void clear() {
		for (Cell cell : nearCells) {
			cell.closeMesh();
		}
		cells.clear();
		nearCells.clear();
		cellsToMesh.clear();
		visibleMeshes.clear();
		buildNanos = 0;
	}

	public Stats stats() {
		int meshed = 0;
		long bytes = 0;
		for (Cell cell : nearCells) {
			if (cell.mesh != null) {
				meshed++;
				bytes += cell.mesh.bytes();
			}
		}
		return new Stats(cells.size(), meshed, visibleMeshes.size(), drawCalls, bytes, buildNanos);
	}

	private void close() {
		clear();
		if (uniforms != null) {
			uniforms.close();
			uniforms = null;
		}
	}

	private void prepare(LevelTerrainRenderContext context) {
		visibleMeshes.clear();
		if (cells.isEmpty()) {
			return;
		}

		CameraRenderState camera = context.levelState().cameraRenderState;
		long centre = CellContents.keyAt(camera.pos.x, camera.pos.y, camera.pos.z);
		if (nearCellsStale || centre != nearCentre) {
			findNearCells(centre, camera.pos);
		}
		buildMeshes();
		findVisibleMeshes(camera.cullFrustum);
		if (visibleMeshes.isEmpty()) {
			return;
		}

		if (uniforms == null) {
			uniforms = new FrameUniforms();
		}
		uniforms.write(RenderSystem.getModelViewStack());
	}

	private void findNearCells(long centre, Vec3 camera) {
		List<Cell> found = new ArrayList<>();
		for (int x = -CELL_RANGE; x <= CELL_RANGE; x++) {
			for (int y = -CELL_RANGE; y <= CELL_RANGE; y++) {
				for (int z = -CELL_RANGE; z <= CELL_RANGE; z++) {
					Cell cell = cells.get(BlockPos.offset(centre, x, y, z));
					if (cell != null) {
						found.add(cell);
					}
				}
			}
		}
		found.sort(Comparator.comparingDouble(cell -> cell.distanceSquared(camera)));

		for (Cell cell : nearCells) {
			if (!isNear(cell.key, centre)) {
				cell.closeMesh();
			}
		}
		cellsToMesh.clear();
		for (Cell cell : found) {
			if (cell.mesh == null) {
				cellsToMesh.add(cell);
			}
		}
		nearCells = found;
		nearCentre = centre;
		nearCellsStale = false;
	}

	private static boolean isNear(long key, long centre) {
		return Math.abs(BlockPos.getX(key) - BlockPos.getX(centre)) <= CELL_RANGE
				&& Math.abs(BlockPos.getY(key) - BlockPos.getY(centre)) <= CELL_RANGE
				&& Math.abs(BlockPos.getZ(key) - BlockPos.getZ(centre)) <= CELL_RANGE;
	}

	private void buildMeshes() {
		if (cellsToMesh.isEmpty()) {
			return;
		}
		long start = System.nanoTime();
		for (int i = 0; i < MAX_MESHES_PER_FRAME && !cellsToMesh.isEmpty(); i++) {
			Cell cell = cellsToMesh.remove();
			try (CellGeometry geometry = CellGeometry.build(cell.key, cell.contents)) {
				cell.mesh = new CellMesh(geometry);
			}
		}
		buildNanos += System.nanoTime() - start;
	}

	private void findVisibleMeshes(Frustum frustum) {
		int maxIndices = 0;
		for (int i = 0; i < nearCells.size(); i++) {
			CellMesh mesh = nearCells.get(i).mesh;
			if (mesh != null && frustum.isVisible(mesh.bounds)) {
				visibleMeshes.add(mesh);
				maxIndices = Math.max(maxIndices, Math.max(mesh.ribbonIndices, mesh.poleIndices));
			}
		}
		if (maxIndices > 0) {
			// Grows the game's shared index buffer now if it must: that is not possible inside the render pass.
			RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(maxIndices);
		}
	}

	private void draw(LevelRenderPassRenderContext context) {
		drawCalls = 0;
		if (visibleMeshes.isEmpty()) {
			return;
		}

		RenderPass pass = context.renderPass();
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.pushDebugGroup(() -> "Tetherline");
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform(FrameUniforms.NAME, uniforms.slice());
		pass.setIndexBuffer(indices.getBuffer(), indices.type());

		pass.setPipeline(RenderSystem.getCompiledPipeline(TetherPipelines.POLE, pass.activeSubpass()));
		for (int i = 0; i < visibleMeshes.size(); i++) {
			CellMesh mesh = visibleMeshes.get(i);
			drawPart(pass, mesh, mesh.poles, mesh.poleIndices);
		}
		pass.setPipeline(RenderSystem.getCompiledPipeline(TetherPipelines.RIBBON, pass.activeSubpass()));
		for (int i = 0; i < visibleMeshes.size(); i++) {
			CellMesh mesh = visibleMeshes.get(i);
			drawPart(pass, mesh, mesh.ribbons, mesh.ribbonIndices);
		}
		pass.popDebugGroup();
	}

	private void drawPart(RenderPass pass, CellMesh mesh, GpuBufferSlice vertices, int indexCount) {
		if (indexCount == 0) {
			return;
		}
		pass.setVertexBuffer(TetherPipelines.VERTEX_BINDING, vertices);
		pass.setVertexBuffer(TetherPipelines.ORIGIN_BINDING, mesh.origin);
		pass.drawIndexed(indexCount, 1, 0, 0, 0);
		drawCalls++;
	}
}
