package com.aidandevelops.tetherline.compat;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.aidandevelops.tetherline.TetherlineConfig;

/**
 * The settings screen, built with YetAnotherConfigLib. Callers must first check that YetAnotherConfigLib is
 * installed: this is the only class that refers to it.
 */
public final class YaclConfigScreen {
	private YaclConfigScreen() {
	}

	public static Screen create(Screen parent) {
		TetherlineConfig config = TetherlineConfig.get();
		TetherlineConfig defaults = new TetherlineConfig();

		return YetAnotherConfigLib.createBuilder()
				.title(Component.translatable("tetherline.config.title"))
				.category(ConfigCategory.createBuilder()
						.name(Component.translatable("tetherline.config.category.light"))
						.option(Option.<Boolean>createBuilder()
								.name(Component.translatable("tetherline.config.poles_cast_light"))
								.description(OptionDescription.of(
										Component.translatable("tetherline.config.poles_cast_light.description")))
								.binding(defaults.polesCastLight, () -> config.polesCastLight,
										value -> config.polesCastLight = value)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.build())
				.save(config::save)
				.build()
				.generateScreen(parent);
	}
}
