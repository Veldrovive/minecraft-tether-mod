package com.aidandevelops.tethercrumbs.client;

import java.io.IOException;
import java.nio.file.Path;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;
import com.aidandevelops.tethercrumbs.io.TetherFiles;
import com.aidandevelops.tethercrumbs.server.TetherData;

/**
 * Moves the tethers of single-player worlds from where the mod kept them before it had a server side, files in the game
 * folder, into the saves. Happens once for each dimension of a world, when the world is opened.
 */
public final class SingleplayerImport {
	private SingleplayerImport() {
	}

	/** Must run after the server side has registered itself, which reads the saves on the same event. */
	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			for (ServerLevel level : server.getAllLevels()) {
				importInto(server, level);
			}
		});
	}

	private static void importInto(MinecraftServer server, ServerLevel level) {
		if (TetherData.isSaved(level)) {
			return;
		}
		String dimension = level.dimension().identifier().toString();
		String save = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
		Path file = TetherFiles.resolve(FabricLoader.getInstance().getGameDir(), "singleplayer", save, dimension);
		TetherSnapshot own = TetherFiles.load(file);
		if (own.poleCount() == 0) {
			return;
		}
		TetherData.of(level).replace(new TetherSet(own.ownedBy(server.getSingleplayerProfile().id())));
		level.getDataStorage().saveAndJoin();
		if (!TetherData.isSaved(level)) {
			TetherCrumbs.LOGGER.error("Could not save the tethers from {} with the world; they stay where they are", file);
			return;
		}
		try {
			TetherFiles.retire(file);
			TetherCrumbs.LOGGER.info("Moved {} tethers in {} from {} into the save", own.poleCount(), dimension, file);
		} catch (IOException e) {
			TetherCrumbs.LOGGER.error("Could not rename {}", file, e);
		}
	}
}
