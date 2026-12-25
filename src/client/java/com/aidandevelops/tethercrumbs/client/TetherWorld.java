package com.aidandevelops.tethercrumbs.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.core.PathDistances;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;
import com.aidandevelops.tethercrumbs.io.TetherFiles;
import com.aidandevelops.tethercrumbs.render.TetherRenderer;

/**
 * Owns the tethers of the dimension the player is in and keeps their path distances current. On a server with the mod,
 * which the world of a single player has too, they are a copy of what the server keeps and change only when it says so.
 * On any other server they are this player's own: loaded from a file on entering the dimension, and saved shortly after
 * a change and on leaving.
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
		/** Null if the server keeps the tethers. */
		final @Nullable Path file;
		@Nullable TetherSet tethers;
		/** The version of the set that was last read from the file or handed over to be written. */
		long savedVersion;
		/** The version of the set at the last tick. */
		long seenVersion;
		int ticksUntilSave;
		boolean recomputing;

		Dimension(ClientLevel level, @Nullable Path file) {
			this.level = level;
			this.file = file;
		}
	}

	private final TetherRenderer renderer;
	private final ExecutorService worker = Executors.newSingleThreadExecutor(
			Thread.ofPlatform().name("Tether Crumbs files").daemon().factory());
	private final NearbyPoles nearby = new NearbyPoles();
	private @Nullable Dimension current;
	private boolean keptByServer;
	/** Null if the server keeps no tethers, has not said its rules yet or has another version of the mod. */
	private @Nullable ServerRules serverRules;

	public TetherWorld(TetherRenderer renderer) {
		this.renderer = renderer;
	}

	/** The tethers around the player, or null outside a world and in the moment before they are loaded. */
	public @Nullable TetherSet tethers() {
		return current == null ? null : current.tethers;
	}

	/** The level these tethers are in. Only to be asked for if there are any. */
	public ClientLevel level() {
		return current.level;
	}

	/** Whether the tethers can only be changed by asking the server. */
	public boolean keptByServer() {
		return keptByServer;
	}

	public @Nullable ServerRules serverRules() {
		return serverRules;
	}

	/** Whether a pole is anywhere near the player. If not, nothing of this mod has anything to do around them. */
	public boolean hasPolesNear(Player player) {
		TetherSet tethers = tethers();
		return tethers != null && nearby.around(tethers, player.getX(), player.getY(), player.getZ(),
				linkDistance());
	}

	/** That of the {@link #rules}, in blocks. */
	int linkDistance() {
		return serverRules == null ? TetherCrumbsConfig.get().linkDistance : serverRules.linkDistance();
	}

	/** What a pole placed now goes by. */
	public TetherRules rules() {
		return serverRules == null ? TetherCrumbsConfig.get().rules() : serverRules.placing();
	}

	/**
	 * The server has the mod, so what this client has of its own for it is left alone.
	 *
	 * @param rules null if this client does not understand the server: then there are no tethers here
	 */
	void leaveToServer(Minecraft client, @Nullable ServerRules rules) {
		keptByServer = true;
		serverRules = rules;
		if (current != null && current.file != null) {
			leave();
		}
		follow(client);
	}

	/** Shows what the server has for the dimension the player is in, in place of what was shown before. */
	void showServerSet(Minecraft client, TetherSnapshot tethers) {
		// This can come before the first tick in a new dimension.
		follow(client);
		if (current != null) {
			use(current, new TetherSet(tethers));
		}
	}

	/** Takes away all tethers of this dimension at once, if they are this client's own. */
	void clear() {
		if (current != null && current.file != null && current.tethers != null) {
			use(current, current.tethers.emptied());
			current.savedVersion = NEVER;
			current.ticksUntilSave = SAVE_DELAY_TICKS;
		}
	}

	/** Notices by itself when the player has entered or left a dimension. Costs a few comparisons. */
	public void tick(Minecraft client) {
		if (client.level == null) {
			keptByServer = false;
			serverRules = null;
		}
		follow(client);
		if (current != null && current.tethers != null) {
			keepUp(client, current, current.tethers);
		}
	}

	private void follow(Minecraft client) {
		// The player is set last on entering a world, and the server's address is known only through them.
		ClientLevel level = client.player == null ? null : client.level;
		if (level != (current == null ? null : current.level)) {
			leave();
			if (level != null) {
				enter(client, level);
			}
		}
	}

	/** Saves what is unsaved and waits for it. Nothing can be used afterwards. */
	public void stop() {
		leave();
		worker.shutdown();
		try {
			if (!worker.awaitTermination(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
				TetherCrumbs.LOGGER.error("Tethers were still being saved after {} s", STOP_TIMEOUT_SECONDS);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void enter(Minecraft client, ClientLevel level) {
		if (client.getSingleplayerServer() != null) {
			// Known before it has said so.
			keptByServer = true;
		}
		Dimension entered = new Dimension(level, keptByServer ? null : fileOf(client, level));
		current = entered;
		if (entered.file == null) {
			return;
		}
		worker.execute(() -> {
			TetherSnapshot saved = TetherFiles.load(entered.file);
			TetherSet loaded = new TetherSet(saved);
			loaded.applyDistances(PathDistances.compute(saved));
			client.execute(() -> {
				if (current == entered) {
					use(entered, loaded);
					TetherCrumbs.LOGGER.info("Loaded {} tethers and {} links from {}", loaded.poleCount(),
							loaded.linkCount(), entered.file);
				}
			});
		});
	}

	/**
	 * Reads what this client has of its own for the dimension the player is in, from before the server had the mod.
	 *
	 * @param then called on the game thread, unless the player has left the dimension by then
	 */
	void readOwn(Minecraft client, Consumer<TetherSnapshot> then) {
		ClientLevel level = client.level;
		Path file = fileOf(client, level);
		worker.execute(() -> {
			TetherSnapshot own = TetherFiles.load(file);
			client.execute(() -> {
				if (client.level == level) {
					then.accept(own);
				}
			});
		});
	}

	private static Path fileOf(Minecraft client, ClientLevel level) {
		ServerData server = client.getCurrentServer();
		// The game always knows the address of a server it joined; the type just does not promise it.
		return TetherFiles.resolve(FabricLoader.getInstance().getGameDir(), "multiplayer",
				server == null ? "unknown" : server.ip, level.dimension().identifier().toString());
	}

	private void leave() {
		if (current != null) {
			if (current.file != null && current.tethers != null && current.tethers.version() != current.savedVersion) {
				save(current, current.tethers);
			}
			current = null;
			nearby.forget();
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
		if (dimension.file != null) {
			saveSoon(dimension, tethers);
		}
		if (tethers.distancesStale() && !dimension.recomputing) {
			recomputeDistances(client, dimension, tethers);
		}
	}

	private void saveSoon(Dimension dimension, TetherSet tethers) {
		if (tethers.version() != dimension.seenVersion) {
			dimension.seenVersion = tethers.version();
			dimension.ticksUntilSave = SAVE_DELAY_TICKS;
		} else if (tethers.version() != dimension.savedVersion && --dimension.ticksUntilSave <= 0) {
			save(dimension, tethers);
		}
	}

	private void save(Dimension dimension, TetherSet tethers) {
		dimension.savedVersion = tethers.version();
		TetherSnapshot snapshot = tethers.snapshot();
		worker.execute(() -> {
			try {
				TetherFiles.save(dimension.file, snapshot);
			} catch (IOException e) {
				TetherCrumbs.LOGGER.error("Could not save {} tethers to {}", snapshot.poleCount(), dimension.file, e);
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
