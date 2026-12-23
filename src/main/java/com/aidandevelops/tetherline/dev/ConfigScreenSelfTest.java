package com.aidandevelops.tetherline.dev;

import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

import com.aidandevelops.tetherline.compat.YaclConfigScreen;
import com.aidandevelops.tetherline.render.TetherStyle;

/**
 * Opens the settings screen from the title screen, saves a screenshot of each of its tabs, clicks the style from one to the
 * next without saving, and quits.
 */
final class ConfigScreenSelfTest implements ClientTickEvents.EndTick {
	private static final String[] TABS = {"tethers", "look", "waves", "screen", "light"};
	private static final int LOOK_TAB = 1;
	/** A place on the first option of a tab, in GUI pixels. */
	private static final int FIRST_OPTION_X = 100;
	private static final int FIRST_OPTION_Y = 35;
	private static final int TICKS_TO_OPEN = 40;
	private static final int TICKS_TO_SWITCH = 10;

	private final Minecraft client = Minecraft.getInstance();
	private final Script script = new Script();

	ConfigScreenSelfTest() {
		if (FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3")) {
			script.waitFor("the title screen shows",
					() -> client.gui.overlay() == null && client.gui.screen() instanceof TitleScreen);
			visitTabs();
			changeStyle();
		} else {
			script.run(() -> Script.check("YetAnotherConfigLib is installed, so there is a screen to open", false));
		}
		script.run(client::stop);
	}

	private void visitTabs() {
		script.run(() -> client.gui.setScreen(YaclConfigScreen.create(client.gui.screen()))).waitTicks(TICKS_TO_OPEN)
				.run(() -> Script.check("a tab for every group", tabBar().getTabs().size() == TABS.length));
		for (int i = 0; i < TABS.length; i++) {
			int tab = i;
			script.run(() -> tabBar().selectTab(tab, false)).waitTicks(TICKS_TO_SWITCH)
					.screenshot("config-" + (tab + 1) + "-" + TABS[tab]);
		}
	}

	/** The tether colour must be grey with every style but the first. */
	private void changeStyle() {
		script.run(() -> tabBar().selectTab(LOOK_TAB, false)).waitTicks(TICKS_TO_SWITCH);
		for (int i = 1; i <= TetherStyle.values().length; i++) {
			TetherStyle next = TetherStyle.values()[i % TetherStyle.values().length];
			script.run(() -> client.gui.screen().mouseClicked(new MouseButtonEvent(FIRST_OPTION_X, FIRST_OPTION_Y,
					new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false)).waitTicks(TICKS_TO_SWITCH)
					.screenshot("config-style-" + next.name().toLowerCase(Locale.ROOT));
		}
	}

	private TabNavigationBar tabBar() {
		return client.gui.screen().children().stream().filter(TabNavigationBar.class::isInstance)
				.map(TabNavigationBar.class::cast).findFirst().orElseThrow();
	}

	@Override
	public void onEndTick(Minecraft client) {
		script.tick();
	}
}
