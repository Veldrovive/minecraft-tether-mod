package com.aidandevelops.tetherline;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.dev.DevSelfTest;
import com.aidandevelops.tetherline.render.TetherRenderer;

public final class TetherlineClient implements ClientModInitializer {
	public static final String MOD_ID = "tetherline";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		TetherlineConfig config = TetherlineConfig.get();
		LOGGER.info("Tetherline loaded (poles cast light: {})", config.polesCastLight);
		TetherRenderer renderer = new TetherRenderer();
		renderer.register();
		TetherWorld world = new TetherWorld(renderer);
		ClientTickEvents.END_CLIENT_TICK.register(world::tick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> world.stop());
		DevSelfTest.registerIfRequested(renderer);
	}
}
