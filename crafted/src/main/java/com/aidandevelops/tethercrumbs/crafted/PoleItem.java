package com.aidandevelops.tethercrumbs.crafted;

import java.util.Map;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Placed as any block is; only the pole remembers who did it. There are two for each block: one places it as an anchor. */
final class PoleItem extends BlockItem {
	final boolean isAnchor;

	PoleItem(PoleBlock block, boolean isAnchor, Properties properties) {
		super(block, properties);
		this.isAnchor = isAnchor;
	}

	@Override
	public InteractionResult place(BlockPlaceContext context) {
		Player player = context.getPlayer();
		if (player == null || context.getLevel().isClientSide()) {
			return super.place(context);
		}
		return new Placer(player.getUUID()).during(() -> super.place(context));
	}

	@Override
	protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
		BlockState state = super.getPlacementState(context);
		return state == null ? null : state.setValue(PoleBlock.ANCHOR, isAnchor);
	}

	/** A block has one item that stands for it, which is that of the plain pole. */
	@Override
	public void registerBlocks(Map<Block, Item> items, Item item) {
		if (!isAnchor) {
			super.registerBlocks(items, item);
		}
	}
}
