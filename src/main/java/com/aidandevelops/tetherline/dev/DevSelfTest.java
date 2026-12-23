package com.aidandevelops.tetherline.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.compat.YaclConfigScreen;

/**
 * Development aid for checking the mod without anyone at the keyboard. Started with
 * {@code -Dtetherline.selftest=config-screen}, the game opens the settings screen from the title screen, saves a
 * screenshot to {@code screenshots/} in the game folder and quits. Does nothing without the property.
 */
public final class DevSelfTest {
	private static final String PROPERTY = "tetherline.selftest";
	private static final String CONFIG_SCREEN = "config-screen";
	/** Long enough for the screen to be drawn at least once before the screenshot. */
	private static final int TICKS_BEFORE_SCREENSHOT = 40;
	/** Long enough after that for the screenshot to be written before the game quits. */
	private static final int TICKS_BEFORE_QUIT = 100;

	private int ticksSinceOpened = -1;

	private DevSelfTest() {
	}

	public static void registerIfRequested() {
		String mode = System.getProperty(PROPERTY);
		if (mode == null) {
			return;
		}
		if (!CONFIG_SCREEN.equals(mode)) {
			TetherlineClient.LOGGER.error("Self-test: unknown mode '{}', expected '{}'", mode, CONFIG_SCREEN);
			return;
		}
		if (!FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3")) {
			TetherlineClient.LOGGER.error("Self-test: YetAnotherConfigLib is not installed, no settings screen to open");
			return;
		}
		ClientTickEvents.END_CLIENT_TICK.register(new DevSelfTest()::tick);
	}

	private void tick(Minecraft client) {
		if (ticksSinceOpened < 0) {
			if (client.gui.overlay() == null && client.gui.screen() instanceof TitleScreen titleScreen) {
				client.gui.setScreen(YaclConfigScreen.create(titleScreen));
				ticksSinceOpened = 0;
			}
			return;
		}

		ticksSinceOpened++;
		if (ticksSinceOpened == TICKS_BEFORE_SCREENSHOT) {
			Screen screen = client.gui.screen();
			TetherlineClient.LOGGER.info("Self-test: screen showing is {}",
					screen == null ? "none" : screen.getClass().getName());
			Screenshot.grab(client, false);
		} else if (ticksSinceOpened == TICKS_BEFORE_QUIT) {
			TetherlineClient.LOGGER.info("Self-test: done, quitting");
			client.stop();
		}
	}
}
