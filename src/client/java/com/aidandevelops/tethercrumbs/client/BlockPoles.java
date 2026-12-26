package com.aidandevelops.tethercrumbs.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.core.PoleKinds;

/**
 * What is different for this client with the mod that has tethers as blocks and items. All that the first mod knows of it is
 * here. Without it, the blocks left of it in a set are only drawn, as the server too sees it.
 */
public final class BlockPoles {
	/** The mod with the tethers that can be crafted. */
	public static final String CRAFTED_MOD_ID = "tethercrumbs_crafted";

	/** The items that place a pole, as that mod names them. */
	public static final TagKey<Item> TETHERS = TagKey.create(Registries.ITEM,
			Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "tethers"));

	private static final boolean HAS_BLOCKS = FabricLoader.getInstance().isModLoaded(CRAFTED_MOD_ID);

	private BlockPoles() {
	}

	/** Whether the mod with the tethers that can be crafted is there. */
	public static boolean hasBlocks() {
		return HAS_BLOCKS;
	}

	/**
	 * Whether a pole is a block, so that a click on it is the game's.
	 *
	 * @param kind one of the {@link PoleKinds}
	 */
	static boolean isBlock(int kind) {
		return isBlock(kind, HAS_BLOCKS);
	}

	static boolean isBlock(int kind, boolean hasBlocks) {
		return hasBlocks && PoleKinds.isBlock(kind);
	}

	/** Whether an item that places a pole is in either hand. */
	static boolean holdsTether(LivingEntity player) {
		return HAS_BLOCKS && (player.getMainHandItem().is(TETHERS) || player.getOffhandItem().is(TETHERS));
	}
}
