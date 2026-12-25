package com.aidandevelops.tetherline.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.client.LookedAtPole;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.PoleHint;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.render.TetherRenderer;

/**
 * Development aid for checking the mod without anyone at the keyboard: started with
 * {@code -Dtetherline.selftest=<mode>}, the game runs a scripted check and quits. Does nothing without the property.
 */
public final class DevSelfTest {
	private static final String PROPERTY = "tetherline.selftest";

	private DevSelfTest() {
	}

	public static void registerIfRequested(TetherRenderer renderer, TetherWorld world, TetherActions actions,
			PlayerConnection connection, LookedAtPole lookedAt, PoleHint hint) {
		String mode = System.getProperty(PROPERTY);
		if (mode == null) {
			return;
		}
		ClientTickEvents.EndTick test = switch (mode) {
			case "config-screen" -> new ConfigScreenSelfTest();
			case "links" -> new LinksSelfTest(world, actions);
			case "look" -> new LookSelfTest(renderer, world, actions);
			case "marks" -> new MarksSelfTest(world, actions, lookedAt, hint);
			case "mounts" -> new MountsSelfTest(world, actions, connection, lookedAt);
			case "perf" -> new PerfSelfTest(renderer, world, connection, lookedAt, hint);
			case "pickaxe" -> new PickaxeSelfTest(world, actions, connection);
			case "play" -> new PlaySelfTest(world, actions, connection, lookedAt, hint);
			case "play-verify" -> new PlayVerifySelfTest(world);
			case "ribbon" -> new RibbonSelfTest(renderer, world, actions);
			case "settings" -> new SettingsSelfTest(renderer, world, actions, connection);
			case "stills" -> new StillsSelfTest(world, actions, connection);
			case "server" -> new ServerSelfTest(world, actions);
			case "server-without-mod" -> new ServerWithoutModSelfTest(world, actions);
			case "server-first-player" -> new TwoPlayersSelfTest(world, actions, true);
			case "server-second-player" -> new TwoPlayersSelfTest(world, actions, false);
			case "benchmark" -> new BenchmarkSelfTest(renderer);
			default -> null;
		};
		if (test == null) {
			Tetherline.LOGGER.error("Self-test: unknown mode '{}'", mode);
			return;
		}
		ClientTickEvents.END_CLIENT_TICK.register(test);
	}
}
