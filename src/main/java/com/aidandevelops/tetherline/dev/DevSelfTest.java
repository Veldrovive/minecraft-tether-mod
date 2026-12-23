package com.aidandevelops.tetherline.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.render.TetherRenderer;

/**
 * Development aid for checking the mod without anyone at the keyboard: started with
 * {@code -Dtetherline.selftest=<mode>}, the game runs a scripted check and quits. Does nothing without the property.
 */
public final class DevSelfTest {
	private static final String PROPERTY = "tetherline.selftest";

	private DevSelfTest() {
	}

	public static void registerIfRequested(TetherRenderer renderer) {
		String mode = System.getProperty(PROPERTY);
		if (mode == null) {
			return;
		}
		ClientTickEvents.EndTick test = switch (mode) {
			case "config-screen" -> new ConfigScreenSelfTest();
			case "look" -> new LookSelfTest(renderer);
			case "benchmark" -> new BenchmarkSelfTest(renderer);
			default -> null;
		};
		if (test == null) {
			TetherlineClient.LOGGER.error("Self-test: unknown mode '{}'", mode);
			return;
		}
		ClientTickEvents.END_CLIENT_TICK.register(test);
	}
}
