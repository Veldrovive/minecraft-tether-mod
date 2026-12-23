package com.aidandevelops.tetherline.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.TetherlineConfig;

/**
 * A button on the survival inventory that places an anchor, and whose tooltip names the keys, for players who have not
 * seen them on the Controls screen.
 */
public final class InventoryButton {
	/** As wide as the offhand slot below it. */
	private static final int SIZE = 18;
	/**
	 * Relative to the inventory's panel: between the player and the crafting grid, where vanilla has nothing. The space
	 * above is left to Extreme Sound Muffler, which has a button there.
	 */
	private static final int LEFT = 76;
	private static final int TOP = 40;
	private static final WidgetSprites SPRITES = new WidgetSprites(sprite("anchor_button"),
			sprite("anchor_button_highlighted"));

	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherActions actions;
	private final TetherKeys keys;

	public InventoryButton(TetherActions actions, TetherKeys keys) {
		this.actions = actions;
		this.keys = keys;
	}

	private static Identifier sprite(String name) {
		return Identifier.fromNamespaceAndPath(TetherlineClient.MOD_ID, "inventory/" + name);
	}

	public void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof InventoryScreen inventory && config.showInventoryButton) {
				addTo(client, inventory);
			}
		});
	}

	private void addTo(Minecraft client, InventoryScreen inventory) {
		ImageButton button = new ImageButton(inventory.leftPos + LEFT, inventory.topPos + TOP, SIZE, SIZE, SPRITES,
				pressed -> {
					actions.placeAnchor(client.player);
					inventory.onClose();
				}, Component.translatable("tetherline.inventory.place_anchor"));
		button.setTooltip(Tooltip.create(tooltip()));
		button.setTabOrderGroup(AbstractContainerScreen.EQUIPMENT_TAB_GROUP);
		Screens.getWidgets(inventory).add(button);
		// From the last place to the first. A click goes to the first widget under the mouse only, and the group of the armor
		// and offhand slots counts the space between them, where the button is, as its own.
		Collections.rotate(inventory.children(), 1);
		// The panel moves when the recipe book opens or closes, and no event tells.
		ScreenEvents.beforeExtract(inventory).register((screen, graphics) -> button.setX(inventory.leftPos + LEFT));
	}

	private Component tooltip() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("tetherline.inventory.place_anchor"));
		addKeyLine(lines, "tetherline.inventory.anchor_key", keys.anchorKeyName());
		addKeyLine(lines, "tetherline.inventory.tether_key", keys.tetherKeyName());
		return CommonComponents.joinLines(lines);
	}

	private static void addKeyLine(List<Component> lines, String text, @Nullable Component key) {
		if (key != null) {
			lines.add(Component.translatable(text, key).withStyle(ChatFormatting.GRAY));
		}
	}
}
