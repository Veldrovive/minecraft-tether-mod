package com.aidandevelops.tethercrumbs.crafted;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.network.Refusal;
import com.aidandevelops.tethercrumbs.server.LineChanges;
import com.aidandevelops.tethercrumbs.server.PoleBodies;
import com.aidandevelops.tethercrumbs.server.TetherServer;

/** Places and breaks the blocks of poles for the keys and commands of the first mod. */
final class CraftedBodies implements PoleBodies {
	@Override
	public @Nullable Refusal place(ServerPlayer player, PolePosition position, boolean anchor) {
		if (!position.isOnGrid()) {
			return Refusal.NO_ROOM;
		}
		ServerLevel level = player.level();
		BlockPos cell = Facings.cell(position);
		Direction facing = Facings.facing(position.mount());
		ItemStack carried = firstTether(player.getMainHandItem(), player.getOffhandItem(),
				player.getInventory().getNonEquipmentItems(), stack -> stack.getItem() instanceof PoleItem);
		// The game asks about the block that is clicked, which here is the one the pole is fixed to.
		if (player.isSpectator() || !level.mayInteract(player, cell.relative(facing.getOpposite()))
				|| !player.mayUseItemAt(cell, facing, carried == null ? ItemStack.EMPTY : carried)) {
			return Refusal.NOT_ALLOWED;
		}
		if (carried == null && !player.hasInfiniteMaterials()) {
			return Refusal.NO_TETHERS;
		}
		ItemStack tethers = carried == null ? new ItemStack(CraftedBlocks.TETHER) : carried;
		return place(player, level, cell, facing, tethers, anchor);
	}

	private static @Nullable Refusal place(ServerPlayer player, ServerLevel level, BlockPos cell, Direction facing,
			ItemStack tethers, boolean anchor) {
		if (level.getBlockState(cell).getBlock() instanceof PoleBlock) {
			return Refusal.TOO_CLOSE;
		}
		// As if the cell itself were clicked, so that the blocks decide as they do for the item.
		BlockPlaceContext context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, tethers,
				new BlockHitResult(Vec3.atCenterOf(cell), facing, cell, false));
		BlockState plain = context.replacingClickedOnBlock()
				? Block.byItem(tethers.getItem()).getStateForPlacement(context) : null;
		if (plain == null) {
			return Refusal.NO_ROOM;
		}
		// By the key that was pressed, whichever item it takes.
		BlockState state = plain.setValue(PoleBlock.ANCHOR, anchor);
		if (!new Placer(player.getUUID()).during(() -> level.setBlock(cell, state, Block.UPDATE_ALL_IMMEDIATE))) {
			return Refusal.NO_ROOM;
		}
		BlockSoundSet sounds = state.getSounds(level);
		sounds.placeSound().ifPresent(sound -> level.playSound(null, cell, sound, SoundSource.BLOCKS,
				(sounds.volume() + 1.0F) / 2.0F, sounds.pitch() * 0.8F));
		level.gameEvent(GameEvent.BLOCK_PLACE, cell, GameEvent.Context.of(player, state));
		tethers.consume(1, player);
		return null;
	}

	/** The one that is used up first: the hands come before the rest, which holds the main hand's once more. */
	static <T> @Nullable T firstTether(T mainHand, T offHand, List<T> inventory, Predicate<T> isTether) {
		if (isTether.test(mainHand)) {
			return mainHand;
		}
		if (isTether.test(offHand)) {
			return offHand;
		}
		for (T stack : inventory) {
			if (isTether.test(stack)) {
				return stack;
			}
		}
		return null;
	}

	@Override
	public @Nullable Refusal setAnchor(ServerLevel level, PolePosition position, boolean anchor) {
		BlockPos cell = Facings.cell(position);
		BlockState state = level.getBlockState(cell);
		if (!(state.getBlock() instanceof PoleBlock)) {
			return Refusal.GONE;
		}
		level.setBlock(cell, state.setValue(PoleBlock.ANCHOR, anchor), Block.UPDATE_CLIENTS);
		return null;
	}

	@Override
	public @Nullable Refusal breakPole(ServerLevel level, PolePosition position, @Nullable ServerPlayer by) {
		BlockPos cell = Facings.cell(position);
		BlockState state = level.getBlockState(cell);
		if (!(state.getBlock() instanceof PoleBlock)) {
			return Refusal.GONE;
		}
		if (by == null) {
			level.destroyBlock(cell, true);
			return null;
		}
		if (!level.mayInteract(by, cell) || !by.gameMode.destroyBlock(cell)) {
			return Refusal.NOT_ALLOWED;
		}
		// The game leaves out whoever breaks a block, whose own client has shown it already. For a key it has not.
		by.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, cell,
				Block.getId(state), false));
		return null;
	}

	@Override
	public boolean takeOut(ServerLevel level, PolePosition position) {
		BlockPos cell = Facings.cell(position);
		if (level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(cell.getX()),
				SectionPos.blockToSectionCoord(cell.getZ())) == null) {
			return false;
		}
		if (level.getBlockState(cell).getBlock() instanceof PoleBlock) {
			// Leaves the water that it may stand in.
			level.removeBlock(cell, false);
		}
		return true;
	}

	@Override
	public void changed(ServerLevel level, TetherSet tethers, LineChanges lines, @Nullable PolePosition pole) {
		LineLights.change(lines, removed -> LitLines.near(tethers, removed, TetherServer.get().rules().linkDistance()),
				new LevelLights(level, null));
	}
}
