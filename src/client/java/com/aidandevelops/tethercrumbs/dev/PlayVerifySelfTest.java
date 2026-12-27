package com.aidandevelops.tethercrumbs.dev;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

import net.minecraft.client.Minecraft;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.TetherWorld;

/**
 * Started on the save that {@link PlaySelfTest}, {@link MountsSelfTest}, {@link MarksSelfTest} or
 * {@link CraftedSelfTest} left: checks that the same tethers are there again, clears them all with the command and quits.
 */
final class PlayVerifySelfTest extends ScriptedSelfTest {
	private static final int TICKS_FOR_CHUNKS = 200;

	PlayVerifySelfTest(TetherWorld world) {
		super(true);
		script.waitFor("the tethers are loaded", () -> world.tethers() != null && !world.tethers().distancesStale()).run(() -> {
			String loaded = TetherDump.of(world.tethers());
			TetherCrumbs.LOGGER.info("Self-test: loaded {} poles, {} links\n{}", world.tethers().poleCount(),
					world.tethers().linkCount(), loaded);
			Script.check("poles, kinds, links, anchors, marks and distances are those of the first run",
					!loaded.isEmpty() && loaded.equals(readDump(client)));
		}).waitTicks(TICKS_FOR_CHUNKS).screenshot("play-verify-01-loaded").run(() -> {
			client.player.connection.sendCommand("tethercrumbs clear all");
		}).waitFor("clear all removes everything", () -> world.tethers().poleCount() == 0).waitTicks(TICKS_FOR_CHUNKS)
				.screenshot("play-verify-02-cleared").run(client::stop);
	}

	private static String readDump(Minecraft client) {
		try {
			return Files.readString(client.gameDirectory.toPath().resolve(TetherDump.FILE));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
