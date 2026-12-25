package com.aidandevelops.tethercrumbs.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

import com.aidandevelops.tethercrumbs.TetherCrumbs;

/** Mod Menu's entrypoint. Only Mod Menu loads this class, so the mod runs without Mod Menu installed. */
public final class ModMenuIntegration implements ModMenuApi {
	private static final String YACL_MOD_ID = "yet_another_config_lib_v3";

	public ModMenuIntegration() {
		TetherCrumbs.LOGGER.info("Tether Crumbs registered with Mod Menu");
	}

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		// The screen class is the only one that touches YetAnotherConfigLib, and is loaded only when it is installed.
		if (FabricLoader.getInstance().isModLoaded(YACL_MOD_ID)) {
			return YaclConfigScreen::create;
		}
		return parent -> null;
	}
}
