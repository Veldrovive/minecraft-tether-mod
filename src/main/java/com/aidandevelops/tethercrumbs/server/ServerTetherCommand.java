package com.aidandevelops.tethercrumbs.server;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.phys.Vec3;

import com.aidandevelops.tethercrumbs.core.LinkChanges;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * {@code /tethercrumbs} on a server. Operators, the console and the player whose own world it is can clear, count,
 * relink and reload; every player can upload. Each answer is one line, because a remote console runs several together.
 */
final class ServerTetherCommand {
	private static final String RADIUS = "radius";
	private static final String DIMENSION = "dimension";
	/** Made by Fabric, because the game does not take a condition of one's own. */
	private static final Predicate<CommandSourceStack> OPERATORS = PermissionPredicates.custom(who ->
			who.permissionLevel().isEqualOrHigherThan(PermissionLevel.GAMEMASTERS)
					|| who.get(PermissionContext.ENTITY) instanceof ServerPlayer player && TetherServer.isOperator(player),
			false);

	private final TetherServer tethers;

	ServerTetherCommand(TetherServer tethers) {
		this.tethers = tethers;
	}

	void register(CommandDispatcher<CommandSourceStack> dispatcher, Commands.CommandSelection server) {
		dispatcher.register(Commands.literal("tethercrumbs")
				.then(Commands.literal("clear").requires(OPERATORS)
						.then(Commands.literal("all")
								.executes(context -> clearAll(context.getSource(), context.getSource().getLevel()))
								.then(Commands.argument(DIMENSION, DimensionArgument.dimension())
										.executes(context -> clearAll(context.getSource(),
												DimensionArgument.getDimension(context, DIMENSION)))))
						.then(Commands.argument(RADIUS, IntegerArgument.integer(1))
								.executes(context -> clear(context.getSource(),
										IntegerArgument.getInteger(context, RADIUS)))))
				.then(Commands.literal("count").requires(OPERATORS)
						.executes(context -> count(context.getSource())))
				.then(Commands.literal("reload").requires(OPERATORS)
						.executes(context -> server == Commands.CommandSelection.DEDICATED
								? reload(context.getSource()) : explainRules(context.getSource())))
				.then(Commands.literal("relink").requires(OPERATORS)
						.then(Commands.argument(RADIUS, IntegerArgument.integer(1, TetherSet.MAX_RELINK_RADIUS))
								.executes(context -> relink(context.getSource(),
										IntegerArgument.getInteger(context, RADIUS)))))
				.then(Commands.literal("upload")
						.executes(context -> upload(context.getSource()))));
	}

	private int clearAll(CommandSourceStack source, ServerLevel level) {
		return reportCleared(source, level, tethers.clearAll(level));
	}

	private int clear(CommandSourceStack source, int radius) {
		Vec3 position = source.getPosition();
		return reportCleared(source, source.getLevel(),
				tethers.clear(source.getLevel(), position.x, position.y, position.z, radius));
	}

	private static int reportCleared(CommandSourceStack source, ServerLevel level, TetherServer.Cleared cleared) {
		if (cleared.returning() > 0) {
			source.sendSuccess(() -> text("clear.done_but", nameOf(level), cleared.removed(), cleared.returning()), true);
		} else if (cleared.removed() > 0) {
			source.sendSuccess(() -> text("clear.done_in", nameOf(level), cleared.removed()), true);
		} else {
			source.sendFailure(text("clear.none"));
		}
		return cleared.removed();
	}

	private static int count(CommandSourceStack source) {
		int total = 0;
		List<Component> counts = new ArrayList<>();
		for (ServerLevel level : source.getServer().getAllLevels()) {
			int count = TetherData.of(level).tethers().poleCount();
			total += count;
			counts.add(text("count.dimension", nameOf(level), count));
		}
		source.sendSuccess(() -> text("count",
				ComponentUtils.formatList(counts, Component.literal(", "))), false);
		return total;
	}

	private int relink(CommandSourceStack source, int radius) {
		Vec3 position = source.getPosition();
		LinkChanges changes = tethers.relink(source.getLevel(), position.x, position.y, position.z, radius);
		source.sendSuccess(() -> text("relink", changes.removedCount(), changes.addedCount()), true);
		return changes.removedCount() + changes.addedCount();
	}

	private int reload(CommandSourceStack source) {
		tethers.reloadRules(source.getServer());
		source.sendSuccess(() -> text("reload", tethers.rules().toString()), true);
		return 1;
	}

	/** There is nothing to read again in a player's own world. */
	private static int explainRules(CommandSourceStack source) {
		source.sendFailure(text("reload.own_world"));
		return 0;
	}

	private int upload(CommandSourceStack source) throws CommandSyntaxException {
		if (tethers.askForUpload(source.getPlayerOrException())) {
			return 1;
		}
		source.sendFailure(text("upload.no_mod"));
		return 0;
	}

	/** With the English text beside the key, because an operator's client need not have the mod. */
	private static Component text(String name, Object... values) {
		String key = "tethercrumbs.command." + name;
		return Component.translatableWithFallback(key, Language.getInstance().getOrDefault(key), values);
	}

	private static Component nameOf(ServerLevel level) {
		return Component.literal(level.dimension().identifier().toString());
	}
}
