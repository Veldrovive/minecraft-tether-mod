package com.aidandevelops.tetherline.dev;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.core.TetherSnapshot;
import com.aidandevelops.tetherline.io.TetherFiles;

/**
 * Started on the save that {@link PlaySelfTest}, {@link MountsSelfTest} or {@link MarksSelfTest} left: checks that the
 * same tethers are there again, clears them all with the command and quits. If there is a file of tethers for the save's
 * Nether from before the mod had a server side, also checks that they were moved into the save.
 */
final class PlayVerifySelfTest implements ClientTickEvents.EndTick {
	private static final int TICKS_FOR_CHUNKS = 200;

	private final Script script = new Script();

	PlayVerifySelfTest(TetherWorld world) {
		Minecraft client = Minecraft.getInstance();
		script.waitFor("the tethers are loaded", () -> world.tethers() != null && !world.tethers().distancesStale()).run(() -> {
			String loaded = TetherDump.of(world.tethers());
			Tetherline.LOGGER.info("Self-test: loaded {} poles, {} links\n{}", world.tethers().poleCount(),
					world.tethers().linkCount(), loaded);
			Script.check("poles, links, anchors, marks and distances are those of the first run",
					!loaded.isEmpty() && loaded.equals(readDump(client)));
		}).waitTicks(TICKS_FOR_CHUNKS).screenshot("play-verify-01-loaded").run(() -> {
			client.player.connection.sendCommand("tetherline clear all");
		}).waitFor("clear all removes everything", () -> world.tethers().poleCount() == 0).waitTicks(TICKS_FOR_CHUNKS)
				.screenshot("play-verify-02-cleared")
				.run(() -> TestWorld.command(client, "execute in minecraft:the_nether run tp @s 0.5 100 0.5"))
				.waitFor("in the nether", () -> client.level.dimension() == Level.NETHER && world.tethers() != null
						&& !world.tethers().distancesStale()).waitTicks(TestTrail.TICKS_TO_SHOW)
				.run(() -> checkImport(client, world.tethers())).run(client::stop);
	}

	private static void checkImport(Minecraft client, TetherSet tethers) {
		Path old = TetherFiles.resolve(client.gameDirectory.toPath(), "singleplayer", client.getSingleplayerServer()
				.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString(), "minecraft:the_nether");
		Path renamed = old.resolveSibling(old.getFileName() + ".imported");
		if (!Files.exists(renamed)) {
			Tetherline.LOGGER.info("Self-test: there was no old file of tethers to move into the save");
			return;
		}
		TetherSnapshot before = TetherFiles.load(renamed);
		TetherSet expected = new TetherSet(before);
		expected.recomputeDistances();
		Script.check("the old file's tethers are in the save", before.poleCount() > 0
				&& TetherDump.of(tethers).equals(TetherDump.of(expected)));
		Script.check("they belong to the player", tethers.countOwnedBy(client.player.getUUID()) == before.poleCount());
		Script.check("the old file is out of the way", !Files.exists(old));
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
