package com.aidandevelops.tethercrumbs.crafted;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;

/** Placed as any block is; only the pole remembers who did it. */
final class PoleItem extends BlockItem {
	PoleItem(PoleBlock block, Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult place(BlockPlaceContext context) {
		Player player = context.getPlayer();
		if (player == null || context.getLevel().isClientSide()) {
			return super.place(context);
		}
		return new Placer(player.getUUID(), false).during(() -> super.place(context));
	}
}
