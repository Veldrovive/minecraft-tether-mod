package com.aidandevelops.tethercrumbs.client;

import net.fabricmc.loader.api.FabricLoader;

import com.aidandevelops.tethercrumbs.core.PoleKinds;

/**
 * Whether a pole is a block for this client, so that a click on it is the game's. Without the mod that has the blocks, those
 * left of it in a set are only drawn, as the server too sees it.
 */
public final class BlockPoles {
	/** The mod with the tethers that can be crafted. */
	public static final String CRAFTED_MOD_ID = "tethercrumbs_crafted";

	private static final boolean HAS_BLOCKS = FabricLoader.getInstance().isModLoaded(CRAFTED_MOD_ID);

	private BlockPoles() {
	}

	/** @param kind one of the {@link PoleKinds} */
	static boolean isBlock(int kind) {
		return isBlock(kind, HAS_BLOCKS);
	}

	static boolean isBlock(int kind, boolean hasBlocks) {
		return hasBlocks && PoleKinds.isBlock(kind);
	}
}
