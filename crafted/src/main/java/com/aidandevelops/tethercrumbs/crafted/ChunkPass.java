package com.aidandevelops.tethercrumbs.crafted;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.server.TetherData;
import com.aidandevelops.tethercrumbs.server.TetherServer;

/**
 * Brings the set of tethers and the lights of lines into line with the blocks of a chunk that was loaded. The blocks tell of
 * most changes themselves; this is for what they cannot see, such as a crash between two saves, a region put back from a
 * backup, an editor, or a line that changed while the chunk was not loaded.
 */
final class ChunkPass {
	private ChunkPass() {
	}

	static void register() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			ChunkPos position = chunk.getPos();
			MinecraftServer server = level.getServer();
			// The game does not hand the chunk out before this event is over. Not execute(), which would run it at once.
			server.schedule(server.wrapRunnable(() -> run(level, position)));
		});
	}

	private static void run(ServerLevel level, ChunkPos position) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(position.x(), position.z());
		if (chunk == null) {
			return;
		}
		List<BlockPos> poles = new ArrayList<>();
		List<BlockPos> lights = new ArrayList<>();
		find(chunk, poles, lights);
		TetherSet tethers = TetherData.of(level).tethers();
		removePolesWithoutBlock(level, chunk, tethers);
		addPolesOfBlocks(level, chunk, tethers, poles);
		LineLights.correct(LitLines.nearChunk(tethers, position.x(), position.z(), TetherServer.get().rules().linkDistance()),
				lights, new LevelLights(level, position));
	}

	private static boolean isOurs(BlockState state) {
		return state.getBlock() instanceof PoleBlock || state.is(CraftedBlocks.LINE_LIGHT);
	}

	/** Looks only through the sections whose list of blocks has one of ours. */
	private static void find(LevelChunk chunk, List<BlockPos> poles, List<BlockPos> lights) {
		LevelChunkSection[] sections = chunk.getSections();
		for (int i = 0; i < sections.length; i++) {
			if (sections[i].hasOnlyAir() || !sections[i].maybeHas(ChunkPass::isOurs)) {
				continue;
			}
			BlockPos corner = SectionPos.of(chunk.getPos(), chunk.getSectionYFromSectionIndex(i)).origin();
			for (BlockPos cell : BlockPos.betweenClosed(corner, corner.offset(15, 15, 15))) {
				BlockState state = chunk.getBlockState(cell);
				if (isOurs(state)) {
					(state.is(CraftedBlocks.LINE_LIGHT) ? lights : poles).add(cell.immutable());
				}
			}
		}
	}

	private static void removePolesWithoutBlock(ServerLevel level, LevelChunk chunk, TetherSet tethers) {
		tethers.blockPolesInChunk(chunk.getPos().x(), chunk.getPos().z(), 0).forEach((int pole) -> {
			PolePosition position = tethers.position(pole);
			BlockPos cell = Facings.cell(position);
			if (!isPoleOf(tethers, pole, chunk.getBlockState(cell), cell)) {
				TetherServer.get().bodyRemoved(level, position);
			}
		});
	}

	/** Adds those that the set does not have, and has the others be anchors where their blocks are. */
	private static void addPolesOfBlocks(ServerLevel level, LevelChunk chunk, TetherSet tethers, List<BlockPos> poles) {
		for (BlockPos cell : poles) {
			BlockState state = chunk.getBlockState(cell);
			int pole = tethers.poleInCell(cell.getX(), cell.getY(), cell.getZ());
			if (!(state.getBlock() instanceof PoleBlock block)) {
				continue;
			}
			PolePosition position = PoleBlock.position(state, cell);
			boolean anchor = state.getValue(PoleBlock.ANCHOR);
			if (pole == TetherSet.NO_POLE || !isPoleOf(tethers, pole, state, cell)) {
				TetherServer.get().bodyPlaced(level, position, block.kind, null, anchor);
			} else {
				TetherServer.get().bodyAnchor(level, position, anchor);
			}
		}
	}

	/** Whether a block is that of a pole: of the same kind, and pointing the same way. It may differ in being an anchor. */
	private static boolean isPoleOf(TetherSet tethers, int pole, BlockState state, BlockPos cell) {
		return state.getBlock() instanceof PoleBlock block && block.kind == tethers.kind(pole)
				&& PoleBlock.position(state, cell).equals(tethers.position(pole));
	}
}
