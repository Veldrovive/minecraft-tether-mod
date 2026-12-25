package com.aidandevelops.tethercrumbs.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.aidandevelops.tethercrumbs.core.LinkChanges;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.world.BlockSight;

/**
 * {@code /tethercrumbs clear <radius>}, {@code /tethercrumbs clear all} and {@code /tethercrumbs relink <radius>}, for this dimension, where
 * the tethers are this client's own. A server that keeps them has a command of the same name.
 */
public final class TetherCommand {
	private static final String RADIUS = "radius";
	private static final double EVERYWHERE = Double.POSITIVE_INFINITY;

	private record ClearRequest(ResourceKey<Level> dimension, double radius) {
	}

	private final TetherWorld world;
	private final Confirmation confirmation = new Confirmation();

	public TetherCommand(TetherWorld world) {
		this.world = world;
	}

	public void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(ClientCommands.literal("tethercrumbs")
				// Otherwise the game does not look for the command here and sends it to the server.
				.requires(source -> !world.keptByServer())
				.then(ClientCommands.literal("clear")
						.then(ClientCommands.literal("all")
								.executes(context -> clear(context.getSource(), EVERYWHERE)))
						.then(ClientCommands.argument(RADIUS, IntegerArgumentType.integer(1))
								.executes(context -> clear(context.getSource(),
										IntegerArgumentType.getInteger(context, RADIUS)))))
				.then(ClientCommands.literal("relink")
						.then(ClientCommands.argument(RADIUS, IntegerArgumentType.integer(1, TetherSet.MAX_RELINK_RADIUS))
								.executes(context -> relink(context.getSource(),
										IntegerArgumentType.getInteger(context, RADIUS))))));
	}

	/** @return how many links changed */
	private int relink(FabricClientCommandSource source, int radius) {
		Vec3 position = source.getPosition();
		LinkChanges changes = world.tethers() == null ? LinkChanges.NONE : world.tethers().relink(position.x, position.y,
				position.z, radius, world.rules(), new BlockSight(world.level()));
		source.sendFeedback(Component.translatable("tethercrumbs.command.relink", changes.removedCount(),
				changes.addedCount()));
		return changes.removedCount() + changes.addedCount();
	}

	/** @return how many tethers were removed */
	private int clear(FabricClientCommandSource source, double radius) {
		TetherSet tethers = world.tethers();
		Vec3 position = source.getPosition();
		IntList found = tethers == null ? IntList.of()
				: tethers.nearestPoles(position.x, position.y, position.z, radius, Integer.MAX_VALUE);
		if (found.isEmpty()) {
			source.sendError(Component.translatable("tethercrumbs.command.clear.none"));
			return 0;
		}
		if (!confirmation.confirm(new ClearRequest(source.getLevel().dimension(), radius), Util.getMillis())) {
			source.sendFeedback(Component.translatable("tethercrumbs.command.clear.confirm", found.size(),
					Confirmation.TIMEOUT_MILLIS / 1000));
			return 0;
		}
		if (radius == EVERYWHERE) {
			world.clear();
		} else {
			tethers.clear(position.x, position.y, position.z, radius, world.rules(), new BlockSight(world.level()));
		}
		source.sendFeedback(Component.translatable("tethercrumbs.command.clear.done", found.size()));
		return found.size();
	}
}
