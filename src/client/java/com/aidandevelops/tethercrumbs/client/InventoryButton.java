package com.aidandevelops.tethercrumbs.client;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

/**
 * A button on the inventory screens that places an anchor, and whose tooltip names the keys, for players who have not
 * seen them on the Controls screen. It is where the spool is otherwise, which is not drawn meanwhile.
 */
public final class InventoryButton {
	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final TetherActions actions;
	private final TetherKeys keys;

	public InventoryButton(TetherActions actions, TetherKeys keys) {
		this.actions = actions;
		this.keys = keys;
	}

	public void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (isOn(screen)) {
				addTo(client, screen);
			}
		});
	}

	/** Whether the screen that is open has the button. */
	public boolean isShown() {
		return isOn(Minecraft.getInstance().gui.screen());
	}

	private boolean isOn(@Nullable Screen screen) {
		return config.showInventoryButton
				&& (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen);
	}

	private void addTo(Minecraft client, Screen inventory) {
		SpoolPlace place = SpoolPlace.of(config, client.getWindow().getGuiScale(), inventory.width, inventory.height);
		AnchorButton button = new AnchorButton(place, Component.translatable("tethercrumbs.inventory.place_anchor"), () -> {
			actions.placeAnchor(client.player);
			inventory.onClose();
		});
		button.setTooltip(Tooltip.create(tooltip()));
		// The Tab key comes to it after everything that is the inventory's own.
		button.setTabOrderGroup(AbstractContainerScreen.HOTBAR_TAB_GROUP + 1);
		Screens.getWidgets(inventory).add(button);
	}

	private Component tooltip() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("tethercrumbs.inventory.place_anchor"));
		addKeyLine(lines, "tethercrumbs.inventory.anchor_key", config.keysPlacePoles ? keys.anchorKeyName() : null);
		addKeyLine(lines, "tethercrumbs.inventory.tether_key", keys.tetherKeyName());
		return CommonComponents.joinLines(lines);
	}

	private static void addKeyLine(List<Component> lines, String text, @Nullable Component key) {
		if (key != null) {
			lines.add(Component.translatable(text, key).withStyle(ChatFormatting.GRAY));
		}
	}
}
