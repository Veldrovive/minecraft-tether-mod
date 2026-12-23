package com.aidandevelops.tetherline.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.TitleScreen;

import com.aidandevelops.tetherline.compat.YaclConfigScreen;

/** Opens the settings screen from the title screen, saves a screenshot of each of its tabs and quits. */
final class ConfigScreenSelfTest implements ClientTickEvents.EndTick {
	private static final String[] TABS = {"tethers", "look", "waves", "screen", "light"};
	private static final int TICKS_TO_OPEN = 40;
	private static final int TICKS_TO_SWITCH = 10;

	private final Minecraft client = Minecraft.getInstance();
	private final Script script = new Script();

	ConfigScreenSelfTest() {
		if (FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3")) {
			script.waitFor("the title screen shows",
					() -> client.gui.overlay() == null && client.gui.screen() instanceof TitleScreen);
			visitTabs();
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

	private TabNavigationBar tabBar() {
		return client.gui.screen().children().stream().filter(TabNavigationBar.class::isInstance)
				.map(TabNavigationBar.class::cast).findFirst().orElseThrow();
	}

	@Override
	public void onEndTick(Minecraft client) {
		script.tick();
	}
}
