package com.aidandevelops.tethercrumbs.crafted;

import net.fabricmc.api.ModInitializer;

import com.aidandevelops.tethercrumbs.server.TetherServer;

/** Adds the tethers that are blocks and crafted. Links, drawing and everything else is the first mod's. */
public final class TetherCrumbsCrafted implements ModInitializer {
	@Override
	public void onInitialize() {
		CraftedBlocks.register();
		TetherServer.get().setBodies(new CraftedBodies());
		ChunkPass.register();
	}
}
