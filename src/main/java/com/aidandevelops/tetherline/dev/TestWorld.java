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
		command(client, "tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f".formatted(x, y, z, targetX, targetY, targetZ));
	}

	/** Height of the first free block, or {@code fallback} where the client has no chunk. */
	static double groundY(Level level, double x, double z, double fallback) {
		int blockX = (int) Math.floor(x);
		int blockZ = (int) Math.floor(z);
		if (!level.hasChunk(blockX >> 4, blockZ >> 4)) {
			return fallback;
		}
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
	}

	/** Whether the ground at a height from {@link #groundY} is loaded, dry and not under a tree. */
	static boolean isOpenGround(Level level, double x, double y, double z) {
		BlockPos pos = BlockPos.containing(x, y, z);
		return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
				&& level.getFluidState(pos.below()).isEmpty()
				&& level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) == pos.getY();
	}
}
