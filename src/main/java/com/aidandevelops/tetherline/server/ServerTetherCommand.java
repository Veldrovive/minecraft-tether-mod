package com.aidandevelops.tetherline.server;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /tetherline} on a server. Operators, the console and the player whose own world it is can clear, count and
 * reload; every player can upload. Each answer is one line, because a remote console runs several together.
 */
final class ServerTetherCommand {
	private static final String RADIUS = "radius";
	private static final String DIMENSION = "dimension";

	private final TetherServer tethers;

	ServerTetherCommand(TetherServer tethers) {
		this.tethers = tethers;
	}

	void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("tetherline")
				.then(Commands.literal("clear").requires(ServerTetherCommand::isOperator)
						.then(Commands.literal("all")
								.executes(context -> clearAll(context.getSource(), context.getSource().getLevel()))
								.then(Commands.argument(DIMENSION, DimensionArgument.dimension())
										.executes(context -> clearAll(context.getSource(),
												DimensionArgument.getDimension(context, DIMENSION)))))
						.then(Commands.argument(RADIUS, IntegerArgumentType.integer(1))
								.executes(context -> clear(context.getSource(),
										IntegerArgumentType.getInteger(context, RADIUS)))))
				.then(Commands.literal("count").requires(ServerTetherCommand::isOperator)
						.executes(context -> count(context.getSource())))
				.then(Commands.literal("reload").requires(ServerTetherCommand::isOperator)
						.executes(context -> reload(context.getSource())))
				.then(Commands.literal("upload").requires(CommandSourceStack::isPlayer)
						.executes(context -> upload(context.getSource()))));
	}

	private static boolean isOperator(CommandSourceStack source) {
		ServerPlayer player = source.getPlayer();
		return Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS).test(source)
				|| player != null && TetherServer.isOperator(player);
	}

	private int clearAll(CommandSourceStack source, ServerLevel level) {
		return reportCleared(source, level, tethers.clearAll(level));
	}

	private int clear(CommandSourceStack source, int radius) {
		Vec3 position = source.getPosition();
		return reportCleared(source, source.getLevel(),
				tethers.clear(source.getLevel(), position.x, position.y, position.z, radius));
	}

	private static int reportCleared(CommandSourceStack source, ServerLevel level, int count) {
		if (count == 0) {
			source.sendFailure(Component.translatable("tetherline.command.clear.none"));
		} else {
			source.sendSuccess(() -> Component.translatable("tetherline.command.clear.done_in", nameOf(level), count),
					true);
		}
		return count;
	}

	private static int count(CommandSourceStack source) {
		int total = 0;
		List<Component> counts = new ArrayList<>();
		for (ServerLevel level : source.getServer().getAllLevels()) {
			int count = TetherData.of(level).tethers().poleCount();
			total += count;
			counts.add(Component.translatable("tetherline.command.count.dimension", nameOf(level), count));
		}
		source.sendSuccess(() -> Component.translatable("tetherline.command.count",
				ComponentUtils.formatList(counts, Component.literal(", "))), false);
		return total;
	}

	private int reload(CommandSourceStack source) {
		tethers.reloadRules(source.getServer());
		source.sendSuccess(() -> Component.translatable("tetherline.command.reload", tethers.rules().toString()), true);
		return 1;
	}

	private int upload(CommandSourceStack source) throws CommandSyntaxException {
		if (tethers.askForUpload(source.getPlayerOrException())) {
			return 1;
		}
		source.sendFailure(Component.translatable("tetherline.command.upload.no_mod"));
		return 0;
	}

	private static Component nameOf(ServerLevel level) {
		return Component.literal(level.dimension().identifier().toString());
	}
}
