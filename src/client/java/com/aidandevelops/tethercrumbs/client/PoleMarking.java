package com.aidandevelops.tethercrumbs.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.render.MarkColors;

/** Marks poles with a colour, by a menu or with the last one used. Game thread only. */
public final class PoleMarking {
	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final TetherWorld world;
	private final LookedAtPole lookedAt;
	private final TetherActions actions;

	public PoleMarking(TetherWorld world, LookedAtPole lookedAt, TetherActions actions) {
		this.world = world;
		this.lookedAt = lookedAt;
		this.actions = actions;
	}

	/**
	 * What the key does.
	 *
	 * @param key does the same as with {@code atOnce} when it is pressed again in the menu
	 * @param atOnce marks with the last colour used, or takes that mark away, without the menu. If no colour was used
	 *               yet the menu comes all the same
	 */
	void markLookedAt(LocalPlayer player, KeyMapping key, boolean atOnce) {
		TetherSet tethers = world.tethers();
		if (tethers == null) {
			return;
		}
		int pole = lookedAt.id();
		DyeColor last = config.lastMarkColor;
		if (pole == TetherSet.NO_POLE) {
			player.sendOverlayMessage(Component.translatable("tethercrumbs.message.look_at_pole"));
		} else if (atOnce && last != null) {
			actions.mark(pole, afterRepeat(tethers.mark(pole), last));
		} else {
			Minecraft.getInstance().gui.setScreen(
					new MarkScreen(tethers.mark(pole), last, key, color -> choose(pole, color)));
		}
	}

	/** The mark a pole gets from the last colour used: none if it has just that. */
	static int afterRepeat(int mark, DyeColor last) {
		return mark == MarkColors.markOf(last) ? Marks.NONE : MarkColors.markOf(last);
	}

	/** @param color null for no mark, which does not count as the last colour used */
	private void choose(int pole, @Nullable DyeColor color) {
		if (color != null) {
			config.rememberMarkColor(color);
		}
		actions.mark(pole, color == null ? Marks.NONE : MarkColors.markOf(color));
	}
}
