package com.aidandevelops.tetherline.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.TetherlineClient;

/** The mod's keys, in a category of their own on the Controls screen. */
public final class TetherKeys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
			Identifier.fromNamespaceAndPath(TetherlineClient.MOD_ID, "tethers"));

	private final TetherActions actions;
	private final KeyMapping placeTether = register("place_tether", InputConstants.KEY_J, 0);
	private final KeyMapping placeAnchor = register("place_anchor", InputConstants.KEY_K, 1);

	public TetherKeys(TetherActions actions) {
		this.actions = actions;
	}

	/** @param order the key's place in the category */
	private static KeyMapping register(String name, int key, int order) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key." + TetherlineClient.MOD_ID + "." + name,
				InputConstants.Type.KEYBOARD, key, CATEGORY, order));
	}

	/** What the player knows a key by, or null if it is not bound to any. */
	static @Nullable Component nameOf(KeyMapping key) {
		return key.isUnbound() ? null : key.getTranslatedKeyMessage();
	}

	@Nullable Component tetherKeyName() {
		return nameOf(placeTether);
	}

	@Nullable Component anchorKeyName() {
		return nameOf(placeAnchor);
	}

	public void tick(Minecraft client) {
		if (client.player == null) {
			return;
		}
		while (placeTether.consumeClick()) {
			actions.placeOrRemoveTether(client.player);
		}
		while (placeAnchor.consumeClick()) {
			actions.placeOrSwitchAnchor(client.player);
		}
	}
}
