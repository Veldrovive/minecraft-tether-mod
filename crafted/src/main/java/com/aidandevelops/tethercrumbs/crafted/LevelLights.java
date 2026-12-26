package com.aidandevelops.tethercrumbs.crafted;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/**
 * The cells of a level, but none in a chunk that is not loaded: its lights are put right when it is.
 *
 * @param only the one chunk to look at, or null for all
 */
record LevelLights(ServerLevel level, @Nullable ChunkPos only) implements LightCells {
	/** Players see it and the light is worked out, but no neighbour is told, so nothing such as an observer reacts. */
	private static final int UPDATE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	/** @return null where nothing may be changed */
	private @Nullable BlockState state(BlockPos cell) {
		int chunkX = SectionPos.blockToSectionCoord(cell.getX());
		int chunkZ = SectionPos.blockToSectionCoord(cell.getZ());
		if (!level.isInValidBounds(cell) || only != null && (only.x() != chunkX || only.z() != chunkZ)) {
			return null;
		}
		LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
		return chunk == null ? null : chunk.getBlockState(cell);
	}

	@Override
	public boolean isLight(BlockPos cell) {
		BlockState state = state(cell);
		return state != null && state.is(CraftedBlocks.LINE_LIGHT);
	}

	@Override
	public boolean hasRoom(BlockPos cell) {
		BlockState state = state(cell);
		return state != null && (state.isAir() || state.is(CraftedBlocks.LINE_LIGHT));
	}

	@Override
	public void set(BlockPos cell, boolean light) {
		level.setBlock(cell, (light ? CraftedBlocks.LINE_LIGHT : Blocks.AIR).defaultBlockState(), UPDATE);
	}
}
