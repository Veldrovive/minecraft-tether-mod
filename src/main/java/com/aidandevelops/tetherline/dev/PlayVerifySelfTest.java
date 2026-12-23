package com.aidandevelops.tetherline.dev;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.client.TetherWorld;

/**
 * Started on the save that {@link PlaySelfTest} left: checks that the same tethers are there again, clears them all with
 * the command and quits.
 */
final class PlayVerifySelfTest implements ClientTickEvents.EndTick {
	private static final int TICKS_FOR_CHUNKS = 200;

	private final Script script = new Script();

	PlayVerifySelfTest(TetherWorld world) {
		Minecraft client = Minecraft.getInstance();
		script.waitFor("the tethers are loaded", () -> world.tethers() != null).run(() -> {
			String loaded = TetherDump.of(world.tethers());
			TetherlineClient.LOGGER.info("Self-test: loaded {} poles, {} links\n{}", world.tethers().poleCount(),
					world.tethers().linkCount(), loaded);
			Script.check("poles, links, anchors and distances are those of the first run",
					!loaded.isEmpty() && loaded.equals(readDump(client)));
		}).waitTicks(TICKS_FOR_CHUNKS).screenshot("play-verify-01-loaded").run(() -> {
			int poles = world.tethers().poleCount();
			client.player.connection.sendCommand("tetherline clear all");
			Script.check("clear all first asks for confirmation", world.tethers().poleCount() == poles);
			client.player.connection.sendCommand("tetherline clear all");
			Script.check("and then removes everything", world.tethers().poleCount() == 0);
		}).waitTicks(TICKS_FOR_CHUNKS).screenshot("play-verify-02-cleared").run(client::stop);
	}

	private static String readDump(Minecraft client) {
		try {
			return Files.readString(client.gameDirectory.toPath().resolve(TetherDump.FILE));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (TestWorld.isReady(client)) {
			script.tick();
		}
	}
}
