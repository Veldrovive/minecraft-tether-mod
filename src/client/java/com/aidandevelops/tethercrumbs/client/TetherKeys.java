package com.aidandevelops.tethercrumbs.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

/**
 * The mod's keys, in a category of their own on the Controls screen. Each does something else
 * with Shift held: the first two place a pole on the block looked at, the third marks with the last colour used.
 * A setting stops them from placing and removing; then the first does nothing and the second only switches the pole looked at.
 */
public final class TetherKeys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
			Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "tethers"));

	/** Notes whether Shift is down when the key goes down, because it can be up again when the next tick asks. */
	private static final class ShiftableKey extends KeyMapping {
		private boolean withShift;

		ShiftableKey(String name, int key, int order) {
			super("key." + TetherCrumbs.MOD_ID + "." + name, InputConstants.Type.KEYBOARD, key, CATEGORY, order);
		}

		@Override
		public void setDown(boolean down) {
			super.setDown(down);
			if (down) {
				withShift = Minecraft.getInstance().hasShiftDown();
			}
		}
	}

	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final TetherActions actions;
	private final PoleMarking marking;
	private final ShiftableKey placeTether = register("place_tether", InputConstants.KEY_J, 0);
	private final ShiftableKey placeAnchor = register("place_anchor", InputConstants.KEY_K, 1);
	private final ShiftableKey mark = register("mark", InputConstants.KEY_U, 2);

	public TetherKeys(TetherActions actions, PoleMarking marking) {
		this.actions = actions;
		this.marking = marking;
	}

	/** @param order the key's place in the category */
	private static ShiftableKey register(String name, int key, int order) {
		ShiftableKey mapping = new ShiftableKey(name, key, order);
		KeyMappingHelper.registerKeyMapping(mapping);
		return mapping;
	}

	/** What the player knows a key by, or null if it is not bound to any. */
	static @Nullable Component nameOf(KeyMapping key) {
		return key.isUnbound() ? null : key.getTranslatedKeyMessage();
	}

	/** Null also if the settings leave the key without anything to do. */
	@Nullable Component tetherKeyName() {
		return config.keysPlacePoles ? nameOf(placeTether) : null;
	}

	@Nullable Component anchorKeyName() {
		return nameOf(placeAnchor);
	}

	@Nullable Component markKeyName() {
		return nameOf(mark);
	}

	/** Null if the settings leave it without anything to do. */
	InputConstants.@Nullable Key tetherKey() {
		return config.keysPlacePoles ? KeyMappingHelper.getBoundKeyOf(placeTether) : null;
	}

	InputConstants.Key anchorKey() {
		return KeyMappingHelper.getBoundKeyOf(placeAnchor);
	}

	InputConstants.Key markKey() {
		return KeyMappingHelper.getBoundKeyOf(mark);
	}

	public void tick(Minecraft client) {
		if (client.player == null) {
			return;
		}
		while (placeTether.consumeClick()) {
			if (!config.keysPlacePoles) {
				continue;
			}
			if (placeTether.withShift) {
				actions.placeOnSurface(client.player, false);
			} else {
				actions.placeOrRemoveTether(client.player);
			}
		}
		while (placeAnchor.consumeClick()) {
			if (!config.keysPlacePoles) {
				actions.switchLookedAt();
			} else if (placeAnchor.withShift) {
				actions.placeOnSurface(client.player, true);
			} else {
				actions.placeOrSwitchAnchor(client.player);
			}
		}
		while (mark.consumeClick()) {
			marking.markLookedAt(client.player, mark, mark.withShift);
		}
	}
}
