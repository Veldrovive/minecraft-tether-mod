package com.aidandevelops.tetherline.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** What the in-world self-tests need from a single-player test save, which they change freely. */
final class TestWorld {
	private TestWorld() {
	}

	static boolean isReady(Minecraft client) {
		return client.level != null && client.player != null && client.gui.overlay() == null
				&& client.getSingleplayerServer() != null;
	}

	/** A floating camera, a fixed bright noon and no weather, so that runs are comparable. */
	static void prepare(Minecraft client) {
		if (!client.gui.hud.isHidden()) {
			client.gui.hud.toggle();
		}
		command(client, "gamemode spectator @a");
		fixConditions(client);
	}

	/** Noon, no weather, and no chat messages from the commands used here. */
	static void fixConditions(Minecraft client) {
		command(client, "gamerule send_command_feedback false");
		command(client, "gamerule advance_time false");
		command(client, "gamerule advance_weather false");
		command(client, "weather clear");
		command(client, "time set noon");
	}

	static void command(Minecraft client, String command) {
		IntegratedServer server = client.getSingleplayerServer();
		server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}

	static void lookFrom(Minecraft client, double x, double y, double z, double targetX, double targetY,
			double targetZ) {
		// Without "anchored eyes" the direction would be the one from the feet.
		command(client, "execute anchored eyes run tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f".formatted(x, y, z, targetX, targetY, targetZ));
	}

	/** Height of the first free block, or {@code fallback} where the client has no chunk. */
	static double groundY(Level level, int blockX, int blockZ, double fallback) {
		if (!hasChunkAt(level, blockX, blockZ)) {
			return fallback;
		}
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
	}

	/** Whether the ground at a height from {@link #groundY} is loaded, dry and not under a tree. */
	static boolean isOpenGround(Level level, int blockX, double y, int blockZ) {
		return hasChunkAt(level, blockX, blockZ)
				&& level.getFluidState(BlockPos.containing(blockX, y - 1.0, blockZ)).isEmpty()
				&& level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ) == Math.floor(y);
	}

	/** Asks the chunk source, because {@code ClientLevel.hasChunk} is true everywhere. */
	private static boolean hasChunkAt(Level level, int blockX, int blockZ) {
		return level.getChunkSource().hasChunk(blockX >> 4, blockZ >> 4);
	}
}
