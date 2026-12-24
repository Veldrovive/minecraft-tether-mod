package com.aidandevelops.tetherline;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aidandevelops.tetherline.network.TetherPayloads;
import com.aidandevelops.tetherline.server.TetherServer;

/** Starts what a server and a client share. It must not lead to a class that only a client has. */
public final class Tetherline implements ModInitializer {
	public static final String MOD_ID = "tetherline";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		TetherPayloads.register();
		new TetherServer().register();
	}
}
