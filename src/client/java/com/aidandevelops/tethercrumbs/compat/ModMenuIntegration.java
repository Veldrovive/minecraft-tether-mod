package com.aidandevelops.tethercrumbs.compat;

import java.util.Map;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.BlockPoles;

/** Mod Menu's entrypoint. Only Mod Menu loads this class, so the mod runs without Mod Menu installed. */
public final class ModMenuIntegration implements ModMenuApi {
	private static final String YACL_MOD_ID = "yet_another_config_lib_v3";

	public ModMenuIntegration() {
		TetherCrumbs.LOGGER.info("Tether Crumbs registered with Mod Menu");
	}

	/** With the second jar this mod is only a part of it in Mod Menu's list, and the button for the settings is there. */
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return BlockPoles.hasBlocks() ? ModMenuApi.super.getModConfigScreenFactory() : settings();
	}

	@Override
	public Map<String, ConfigScreenFactory<?>> getProvidedConfigScreenFactories() {
		return BlockPoles.hasBlocks() ? Map.of(BlockPoles.CRAFTED_MOD_ID, settings()) : Map.of();
	}

	private static ConfigScreenFactory<?> settings() {
		// The screen class is the only one that touches YetAnotherConfigLib, and is loaded only when it is installed.
		if (FabricLoader.getInstance().isModLoaded(YACL_MOD_ID)) {
			return YaclConfigScreen::create;
		}
		return parent -> null;
	}
}
