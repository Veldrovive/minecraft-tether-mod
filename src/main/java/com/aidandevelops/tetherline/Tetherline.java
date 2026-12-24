package com.aidandevelops.tetherline;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What a server and a client share. It must not lead to a class that only a client has. */
public final class Tetherline implements ModInitializer {
	public static final String MOD_ID = "tetherline";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Tetherline loaded");
	}
}
