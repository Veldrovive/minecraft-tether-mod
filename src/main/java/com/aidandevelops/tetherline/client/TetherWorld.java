package com.aidandevelops.tetherline.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.core.PathDistances;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.core.TetherSnapshot;
import com.aidandevelops.tetherline.io.TetherFiles;
import com.aidandevelops.tetherline.render.TetherRenderer;

/**
 * Owns the tethers of the dimension the player is in: loads them on entering it, saves them shortly after a change and
 * on leaving, and keeps their path distances current.
 *
 * <p>Game thread only. Files and long computations run on a thread of its own, one at a time and in order, so
 * a dimension that is left and entered again is saved before it is read. That thread only ever sees snapshots, and
 * a set it has just built and not yet handed over.
 */
public final class TetherWorld {
	private static final int SAVE_DELAY_TICKS = 40;
	private static final int STOP_TIMEOUT_SECONDS = 30;
	/** Matches no version of a set. */
	private static final long NEVER = -1;

	/** A dimension the player is in, and its tethers once they are loaded. */
	private static final class Dimension {
		final ClientLevel level;
		final Path file;
		@Nullable TetherSet tethers;
		/** The version of the set that was last read from the file or handed over to be written. */
		long savedVersion;
		/** The version of the set at the last tick. */
		long seenVersion;
		int ticksUntilSave;
		boolean recomputing;

		Dimension(ClientLevel level, Path file) {
			this.level = level;
			this.file = file;
		}
	}

	private final TetherRenderer renderer;
	private final ExecutorService worker = Executors.newSingleThreadExecutor(
			Thread.ofPlatform().name("Tetherline files").daemon().factory());
	private @Nullable Dimension current;

	public TetherWorld(TetherRenderer renderer) {
		this.renderer = renderer;
	}

	/** The tethers around the player, or null outside a world and in the moment before they are loaded. */
	public @Nullable TetherSet tethers() {
		return current == null ? null : current.tethers;
	}

	/** Takes away all tethers of this dimension at once. */
	public void clear() {
		if (current != null && current.tethers != null) {
			use(current, new TetherSet());
			current.savedVersion = NEVER;
			current.ticksUntilSave = SAVE_DELAY_TICKS;
		}
	}

	/** Notices by itself when the player has entered or left a dimension. Costs a few comparisons. */
	public void tick(Minecraft client) {
		// The player is set last on entering a world, and the server's address is known only through them.
		ClientLevel level = client.player == null ? null : client.level;
		if (level != (current == null ? null : current.level)) {
			leave();
			if (level != null) {
				enter(client, level);
			}
		}
		if (current != null && current.tethers != null) {
			keepUp(client, current, current.tethers);
		}
	}

	/** Saves what is unsaved and waits for it. Nothing can be used afterwards. */
	public void stop() {
		leave();
		worker.shutdown();
		try {
			if (!worker.awaitTermination(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
				TetherlineClient.LOGGER.error("Tethers were still being saved after {} s", STOP_TIMEOUT_SECONDS);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void enter(Minecraft client, ClientLevel level) {
		Dimension entered = new Dimension(level, fileOf(client, level));
		current = entered;
		worker.execute(() -> {
			TetherSnapshot saved = TetherFiles.load(entered.file);
			TetherSet loaded = new TetherSet(saved);
			loaded.applyDistances(PathDistances.compute(saved));
			client.execute(() -> {
				if (current == entered) {
					use(entered, loaded);
					TetherlineClient.LOGGER.info("Loaded {} tethers and {} links from {}", loaded.poleCount(),
							loaded.linkCount(), entered.file);
				}
			});
		});
	}

	private static Path fileOf(Minecraft client, ClientLevel level) {
		String kind;
		String name;
		IntegratedServer ownServer = client.getSingleplayerServer();
		if (ownServer != null) {
			kind = "singleplayer";
			name = ownServer.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
		} else {
			kind = "multiplayer";
			ServerData server = client.getCurrentServer();
			// The game always knows the address of a server it joined; the type just does not promise it.
			name = server == null ? "unknown" : server.ip;
		}
		return TetherFiles.resolve(FabricLoader.getInstance().getGameDir(), kind, name,
				level.dimension().identifier().toString());
	}

	private void leave() {
		if (current != null) {
			if (current.tethers != null && current.tethers.version() != current.savedVersion) {
				save(current, current.tethers);
			}
			current = null;
			renderer.show(new TetherSet());
		}
	}

	private void use(Dimension dimension, TetherSet tethers) {
		dimension.tethers = tethers;
		dimension.savedVersion = tethers.version();
		dimension.seenVersion = tethers.version();
		renderer.show(tethers);
	}

	private void keepUp(Minecraft client, Dimension dimension, TetherSet tethers) {
		if (tethers.version() != dimension.seenVersion) {
			dimension.seenVersion = tethers.version();
			dimension.ticksUntilSave = SAVE_DELAY_TICKS;
		} else if (tethers.version() != dimension.savedVersion && --dimension.ticksUntilSave <= 0) {
			save(dimension, tethers);
		}
		if (tethers.distancesStale() && !dimension.recomputing) {
			recomputeDistances(client, dimension, tethers);
		}
	}

	private void save(Dimension dimension, TetherSet tethers) {
		dimension.savedVersion = tethers.version();
		TetherSnapshot snapshot = tethers.snapshot();
		worker.execute(() -> {
			try {
				TetherFiles.save(dimension.file, snapshot);
			} catch (IOException e) {
				TetherlineClient.LOGGER.error("Could not save {} tethers to {}", snapshot.poleCount(), dimension.file, e);
			}
		});
	}

	/** If the set changes meanwhile, the result is refused and the distances stay stale, so the next tick tries again. */
	private void recomputeDistances(Minecraft client, Dimension dimension, TetherSet tethers) {
		dimension.recomputing = true;
		TetherSnapshot snapshot = tethers.snapshot();
		worker.execute(() -> {
			PathDistances computed = PathDistances.compute(snapshot);
			client.execute(() -> {
				dimension.recomputing = false;
				if (dimension.tethers == tethers) {
					tethers.applyDistances(computed);
				}
			});
		});
	}
}
