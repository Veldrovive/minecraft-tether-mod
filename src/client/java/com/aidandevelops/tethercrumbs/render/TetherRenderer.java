package com.aidandevelops.tethercrumbs.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderPassRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.core.SightTest;
import com.aidandevelops.tethercrumbs.core.TetherCell;
import com.aidandevelops.tethercrumbs.core.TetherListener;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * Draws a {@link TetherSet}. Each {@link TetherCell} near the camera has a mesh on the GPU that is built when
 * something in it changes, so a frame costs two draws per visible cell and one for the ribbon to the player, and
 * nothing per tether. Render thread only, which in the client is also the game thread that changes the set.
 */
public final class TetherRenderer {
	/** Keeps the frame smooth when many cells come into range or change at once. */
	private static final int MAX_MESHES_PER_FRAME = 8;
	/** When more poles than this change distance at once, finding their cells costs more than meshing all in range. */
	private static final int MAX_CHANGES_TO_LOCATE = 2_000;
	/** How often one cell gets new light, and how near the player it must be, in blocks. */
	private static final int TICKS_BETWEEN_LIGHT_UPDATES = 10;
	private static final double LIGHT_UPDATE_DISTANCE = 48.0;

	/** A cell in range that holds poles, or did when its mesh was built. */
	private static final class Cell {
		final long key;
		final AABB space;
		/** Stays in use while the cell is stale, until its replacement is built. Null before, and if that failed. */
		@Nullable CellMesh mesh;
		boolean stale;

		Cell(long key) {
			this.key = key;
			space = new AABB(0.0, 0.0, 0.0, TetherCell.SIZE, TetherCell.SIZE, TetherCell.SIZE).move(
					TetherCell.x(key) * TetherCell.SIZE, TetherCell.y(key) * TetherCell.SIZE,
					TetherCell.z(key) * TetherCell.SIZE);
		}

		void closeMesh() {
			if (mesh != null) {
				mesh.close();
				mesh = null;
			}
		}
	}

	/** Marks the cells a change touches: that of the pole, and that of each link, which is its lower pole's. */
	private final class StaleCellMarker implements TetherListener {
		@Override
		public void poleAdded(int id) {
			markStale(tethers.cellOf(id));
		}

		@Override
		public void poleRemoved(int id) {
			markStale(tethers.cellOf(id));
		}

		@Override
		public void linkAdded(int lowerId, int higherId) {
			markStale(tethers.cellOf(lowerId));
		}

		@Override
		public void linkRemoved(int lowerId, int higherId) {
			markStale(tethers.cellOf(lowerId));
		}

		@Override
		public void anchorChanged(int id, boolean anchor) {
			markStale(tethers.cellOf(id));
		}

		@Override
		public void markChanged(int id) {
			markStale(tethers.cellOf(id));
		}

		@Override
		public void distancesChanged(IntCollection ids) {
			if (ids.size() > MAX_CHANGES_TO_LOCATE) {
				cells.forEach(TetherRenderer.this::markStale);
				return;
			}
			ids.forEach(id -> {
				markStale(tethers.cellOf(id));
				tethers.forEachNeighbour(id, neighbour -> {
					if (neighbour < id) {
						markStale(tethers.cellOf(neighbour));
					}
				});
			});
		}
	}

	/**
	 * What the renderer holds and did in the last frame.
	 *
	 * @param cells cells with poles within the draw distance
	 * @param buildNanos time spent building and uploading meshes since the last {@link #show}
	 */
	public record Stats(int cells, int meshedCells, int visibleCells, int drawCalls, long meshBytes, long buildNanos) {
	}

	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final MeshGuard guard = new MeshGuard();
	private final WorldClock clock = new WorldClock();
	private TetherSet tethers = new TetherSet();
	/** The same cells twice: to look one up, and to go through them every frame without an iterator. */
	private final Long2ObjectMap<Cell> cellsByKey = new Long2ObjectOpenHashMap<>();
	private final List<Cell> cells = new ArrayList<>();
	private final List<Cell> staleCells = new ArrayList<>();
	private final List<CellMesh> visibleMeshes = new ArrayList<>();
	/** The cell the camera was in when {@link #cells} was last worked out. */
	private long centre;
	private boolean centreKnown;
	private int ticksSinceLightUpdate;
	/** Which of {@link #cells} last got new light. */
	private int lightedCell;
	private final CellLight cellLight = new CellLight();
	/** The light of the level that was last asked for it. */
	private @Nullable ClientLevel lightLevel;
	private LightSource levelLight = LightSource.NONE;
	/** How many cells away from the camera's, in every direction, are drawn. */
	private int cellRange = rangeInCells();
	/** Made when first needed, because there is no GPU device yet when mods load. */
	private @Nullable FrameUniforms uniforms;
	private @Nullable StyleTextures textures;
	private @Nullable PlayerRibbon playerRibbon;
	private int drawCalls;
	private long buildNanos;

	public void register() {
		LevelRenderEvents.BEFORE_RENDER_PASS.register(this::prepare);
		// With the solid geometry, not the translucent: that part of the frame is the same in both of the game's
		// transparency modes, and water and glass in front of a ribbon then blend over it.
		LevelRenderEvents.AFTER_SOLID_FEATURES.register(this::draw);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			clock.tick(client.isPaused(), client.level != null && !client.level.tickRateManager().runsNormally());
			updateLight(client);
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> close());
		config.onChange(this::applySettings);
	}

	private int rangeInCells() {
		return Math.ceilDiv(config.drawDistance, TetherCell.SIZE);
	}

	/**
	 * Works out anew which cells are in range and has all of them meshed again, because the shapes and colours
	 * of poles, their light and the droop are in the meshes. The old meshes are drawn until then, for a few frames, so
	 * nothing disappears; those of a style that is not lit are dark in one that is. All else is read from the settings
	 * every frame.
	 */
	private void applySettings() {
		cellRange = rangeInCells();
		centreKnown = false;
		cells.forEach(this::markStale);
	}

	/** Draws this set from now on, and keeps up with its changes, in place of the one before. */
	public void show(TetherSet shown) {
		dropCells();
		disconnectPlayer();
		tethers = shown;
		tethers.setListener(new StaleCellMarker());
		buildNanos = 0;
	}

	/**
	 * Draws a ribbon to the player from now on, from the nearest point of the lines that leave a pole, or from the pole. It
	 * stays with this pole until told otherwise. Meant to be called a few times a second, even if the pole is the same.
	 *
	 * @param sight tells whether a point of a line is in sight; asked now, at most {@code rays} times
	 * @return whether it takes another call before the ribbon believes that a line is hidden, or in sight again
	 */
	public boolean connectPlayer(int poleId, LocalPlayer player, SightTest sight, int rays) {
		if (playerRibbon == null) {
			playerRibbon = new PlayerRibbon(guard);
		}
		return playerRibbon.connect(tethers, poleId, player, sight, rays, lightSource());
	}

	public void disconnectPlayer() {
		if (playerRibbon != null) {
			playerRibbon.disconnect();
		}
	}

	/** Where the ribbon to the player met a line or a pole in the last frame, or null if there was none. */
	public @Nullable Vec3 playerRibbonEnd() {
		return playerRibbon == null ? null : playerRibbon.end();
	}

	public Stats stats() {
		int meshed = 0;
		long bytes = 0;
		for (Cell cell : cells) {
			if (cell.mesh != null) {
				meshed++;
				bytes += cell.mesh.bytes();
			}
		}
		return new Stats(cells.size(), meshed, visibleMeshes.size(), drawCalls, bytes, buildNanos);
	}

	private void dropCells() {
		cells.forEach(Cell::closeMesh);
		cells.clear();
		cellsByKey.clear();
		staleCells.clear();
		visibleMeshes.clear();
		centreKnown = false;
		lightLevel = null;
		levelLight = LightSource.NONE;
	}

	private void close() {
		dropCells();
		if (uniforms != null) {
			uniforms.close();
			uniforms = null;
		}
		if (playerRibbon != null) {
			playerRibbon.close();
			playerRibbon = null;
		}
	}

	private void prepare(LevelTerrainRenderContext context) {
		visibleMeshes.clear();
		boolean connected = playerRibbon != null && playerRibbon.isConnected();
		if (cells.isEmpty() && tethers.poleCount() == 0 && !connected) {
			return;
		}
		CameraRenderState camera = context.levelState().cameraRenderState;
		long cameraCell = TetherCell.containing(Mth.floor(camera.pos.x), Mth.floor(camera.pos.y),
				Mth.floor(camera.pos.z));
		if (!centreKnown || cameraCell != centre) {
			moveCentre(cameraCell);
		}
		if (cells.isEmpty() && !connected) {
			return;
		}
		buildMeshes(camera.pos);
		int maxIndices = findVisibleMeshes(camera.cullFrustum);
		if (uniforms == null) {
			uniforms = new FrameUniforms();
			textures = new StyleTextures();
		}
		DeltaTracker tracker = Minecraft.getInstance().getDeltaTracker();
		uniforms.advanceWaves(clock.seconds(tracker));
		if (connected) {
			playerRibbon.write(uniforms.wiggleHeight(), uniforms.wigglePhase(), clock.playerNanos(tracker));
			maxIndices = Math.max(maxIndices, playerRibbon.indices);
		}
		if (maxIndices == 0) {
			return;
		}

		// Grows the game's shared index buffer now if it must: that is not possible inside the render pass.
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(maxIndices);
		uniforms.write(RenderSystem.getModelViewStack());
		// Uploads them when they are first needed, which is not possible inside the render pass either.
		textures.select(config.style);
	}

	/** Lets go of the cells that are now out of range and takes in those that are new. */
	private void moveCentre(long newCentre) {
		// All cells with poles that are within range of the old centre are known already.
		int oldRange = centreKnown ? cellRange : CellBox.NOTHING;
		long oldCentre = centre;
		centre = newCentre;
		centreKnown = true;
		staleCells.removeIf(cell -> !isInRange(cell.key));
		cells.removeIf(cell -> {
			if (isInRange(cell.key)) {
				return false;
			}
			cell.closeMesh();
			cellsByKey.remove(cell.key);
			return true;
		});
		int side = 2 * cellRange + 1;
		if (tethers.cellCount() < side * side) {
			// Looking at every cell with poles is less work than looking at every one that has come into range.
			tethers.forEachCell(this::takeIn);
		} else {
			CellBox.forEachNew(centre, cellRange, oldCentre, oldRange, key -> {
				if (tethers.hasPoles(key)) {
					takeIn(key);
				}
			});
		}
	}

	/** Has a cell with poles meshed if it is in range and new. */
	private void takeIn(long key) {
		if (!cellsByKey.containsKey(key)) {
			markStale(key);
		}
	}

	private boolean isInRange(long key) {
		return CellBox.contains(centre, cellRange, key);
	}

	/** Has a cell's mesh rebuilt. One out of range is built when it comes into range, so nothing is noted for it. */
	private void markStale(long key) {
		if (!centreKnown || !isInRange(key)) {
			return;
		}
		Cell cell = cellsByKey.get(key);
		if (cell == null) {
			cell = new Cell(key);
			cellsByKey.put(key, cell);
			cells.add(cell);
		}
		markStale(cell);
	}

	private void markStale(Cell cell) {
		if (!cell.stale) {
			cell.stale = true;
			staleCells.add(cell);
		}
	}

	private void buildMeshes(Vec3 camera) {
		if (staleCells.isEmpty()) {
			return;
		}
		long start = System.nanoTime();
		staleCells.sort(Comparator.comparingDouble(cell -> cell.space.distanceToSqr(camera)));
		List<Cell> nearest = staleCells.subList(0, Math.min(MAX_MESHES_PER_FRAME, staleCells.size()));
		nearest.forEach(this::rebuild);
		nearest.clear();
		buildNanos += System.nanoTime() - start;
	}

	private void rebuild(Cell cell) {
		cell.stale = false;
		cell.closeMesh();
		if (!tethers.hasPoles(cell.key)) {
			cells.remove(cell);
			cellsByKey.remove(cell.key);
			return;
		}
		try (CellGeometry geometry = guard.build(cell.key,
				() -> CellGeometry.build(tethers, cell.key, config, BlockPoles.hasBlocks(), lightSource()))) {
			if (geometry != null) {
				cell.mesh = new CellMesh(geometry);
			}
		}
	}

	private LightSource lightSource() {
		ClientLevel level = Minecraft.getInstance().level;
		if (!config.style.lit || level == null) {
			return LightSource.NONE;
		}
		if (level != lightLevel) {
			lightLevel = level;
			levelLight = LightSource.of(level);
		}
		return levelLight;
	}

	/**
	 * The light is in the meshes, so a torch placed or broken does not show in them by itself. The game does not say where
	 * light changed, so the cells near the player take turns to be looked at, and are meshed again if theirs did.
	 */
	private void updateLight(Minecraft client) {
		if (cells.isEmpty() || !config.style.lit || client.player == null || ++ticksSinceLightUpdate < TICKS_BETWEEN_LIGHT_UPDATES) {
			return;
		}
		ticksSinceLightUpdate = 0;
		Vec3 player = client.player.position();
		for (int i = 0; i < cells.size(); i++) {
			lightedCell = (lightedCell + 1) % cells.size();
			Cell cell = cells.get(lightedCell);
			if (cell.space.distanceToSqr(player) <= LIGHT_UPDATE_DISTANCE * LIGHT_UPDATE_DISTANCE) {
				if (cell.mesh == null || cellLight.signature(tethers, cell.key, lightSource()) != cell.mesh.lightSignature) {
					markStale(cell);
				}
				return;
			}
		}
	}

	/**
	 * Leaves out a mesh with nothing in it, as of a cell whose only pole is a block that the game draws: with only such
	 * in view nothing is got ready, so nothing must be drawn.
	 *
	 * @return the most indices any draw of these meshes needs
	 */
	private int findVisibleMeshes(Frustum frustum) {
		int maxIndices = 0;
		for (int i = 0; i < cells.size(); i++) {
			CellMesh mesh = cells.get(i).mesh;
			if (mesh != null && Math.max(mesh.ribbonIndices, mesh.poleIndices) > 0 && frustum.isVisible(mesh.bounds)) {
				visibleMeshes.add(mesh);
				maxIndices = Math.max(maxIndices, Math.max(mesh.ribbonIndices, mesh.poleIndices));
			}
		}
		return maxIndices;
	}

	private void draw(LevelRenderPassRenderContext context) {
		drawCalls = 0;
		boolean drawPlayerRibbon = playerRibbon != null && playerRibbon.indices > 0;
		if (visibleMeshes.isEmpty() && !drawPlayerRibbon) {
			return;
		}

		RenderPass pass = context.renderPass();
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.pushDebugGroup(() -> "Tether Crumbs");
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform(FrameUniforms.NAME, uniforms.slice());
		pass.setIndexBuffer(indices.getBuffer(), indices.type());

		TetherStyle style = config.style;
		if (style.lit) {
			pass.setUniform(TetherPipelines.LIGHTMAP, Minecraft.getInstance().gameRenderer.levelLightmap(),
					RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		}

		textures.bindPole(pass);
		pass.setPipeline(RenderSystem.getCompiledPipeline(TetherPipelines.pole(style), pass.activeSubpass()));
		for (int i = 0; i < visibleMeshes.size(); i++) {
			CellMesh mesh = visibleMeshes.get(i);
			drawQuads(pass, mesh.origin, mesh.poles, mesh.poleIndices);
		}
		textures.bindLine(pass);
		pass.setPipeline(RenderSystem.getCompiledPipeline(TetherPipelines.line(style), pass.activeSubpass()));
		for (int i = 0; i < visibleMeshes.size(); i++) {
			CellMesh mesh = visibleMeshes.get(i);
			drawQuads(pass, mesh.origin, mesh.ribbons, mesh.ribbonIndices);
		}
		if (drawPlayerRibbon) {
			drawQuads(pass, playerRibbon.origin, playerRibbon.vertices, playerRibbon.indices);
		}
		pass.popDebugGroup();
	}

	private void drawQuads(RenderPass pass, GpuBufferSlice origin, GpuBufferSlice vertices, int indexCount) {
		if (indexCount == 0) {
			return;
		}
		pass.setVertexBuffer(TetherPipelines.VERTEX_BINDING, vertices);
		pass.setVertexBuffer(TetherPipelines.ORIGIN_BINDING, origin);
		pass.drawIndexed(indexCount, 1, 0, 0, 0);
		drawCalls++;
	}
}
