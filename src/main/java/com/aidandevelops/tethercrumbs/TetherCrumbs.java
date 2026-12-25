package com.aidandevelops.tethercrumbs;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aidandevelops.tethercrumbs.network.TetherPayloads;
import com.aidandevelops.tethercrumbs.server.TetherServer;

/** Starts what a server and a client share. It must not lead to a class that only a client has. */
public final class TetherCrumbs implements ModInitializer {
	public static final String MOD_ID = "tethercrumbs";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		TetherPayloads.register();
		TetherServer.get().register();
	}
}
