package com.aidandevelops.tetherline.compat;

import java.awt.Color;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.ColorControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.FloatSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.TetherlineConfig.Corner;
import com.aidandevelops.tetherline.TetherlineConfig.Range;

/**
 * The settings screen, built with YetAnotherConfigLib. Callers must first check that YetAnotherConfigLib is
 * installed: this is the only class that refers to it.
 *
 * <p>An option's texts are found by its name: {@code tetherline.config.<name>} and the same with {@code .description}.
 */
public final class YaclConfigScreen {
	private static final String LIGHT_MOD_ID = "lambdynlights";

	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherlineConfig defaults = new TetherlineConfig();

	private YaclConfigScreen() {
	}

	public static Screen create(Screen parent) {
		return new YaclConfigScreen().build().generateScreen(parent);
	}

	private YetAnotherConfigLib build() {
		return YetAnotherConfigLib.createBuilder()
				.title(text("title"))
				.category(category("tethers",
						slider("link_distance", TetherlineConfig.LINK_DISTANCE, "blocks",
								settings -> settings.linkDistance, value -> config.linkDistance = value),
						slider("links_per_pole", TetherlineConfig.LINKS_PER_POLE, "links",
								settings -> settings.linksPerPole, value -> config.linksPerPole = value),
						slider("draw_distance", TetherlineConfig.DRAW_DISTANCE, "blocks",
								settings -> settings.drawDistance, value -> config.drawDistance = value),
						tickBox("click_removes_pole",
								settings -> settings.clickRemovesPole, value -> config.clickRemovesPole = value)))
				.category(category("look",
						color("tether_color", settings -> settings.tetherColor, value -> config.tetherColor = value),
						color("anchor_color", settings -> settings.anchorColor, value -> config.anchorColor = value),
						slider("ribbon_width", TetherlineConfig.RIBBON_WIDTH,
								value -> text("unit.blocks", decimal(value, 2)),
								settings -> settings.ribbonWidth, value -> config.ribbonWidth = value),
						slider("droop", TetherlineConfig.DROOP_PERCENT, "percent",
								settings -> settings.droopPercent, value -> config.droopPercent = value)))
				.category(category("waves",
						tickBox("show_waves", settings -> settings.waves, value -> config.waves = value),
						slider("wave_speed", TetherlineConfig.WAVE_SPEED,
								value -> text("unit.blocks_per_second", decimal(value, 1)),
								settings -> settings.waveSpeed, value -> config.waveSpeed = value),
						slider("wave_spacing", TetherlineConfig.WAVE_SPACING, "blocks",
								settings -> settings.waveSpacing, value -> config.waveSpacing = value),
						slider("wave_depth", TetherlineConfig.WAVE_DEPTH_PERCENT, "percent",
								settings -> settings.waveDepthPercent, value -> config.waveDepthPercent = value)))
				.category(category("screen",
						tickBox("show_spool", settings -> settings.showSpool, value -> config.showSpool = value),
						corner("spool_corner", settings -> settings.spoolCorner, value -> config.spoolCorner = value),
						slider("spool_offset_x", TetherlineConfig.SPOOL_OFFSET, "pixels",
								settings -> settings.spoolOffsetX, value -> config.spoolOffsetX = value),
						slider("spool_offset_y", TetherlineConfig.SPOOL_OFFSET, "pixels",
								settings -> settings.spoolOffsetY, value -> config.spoolOffsetY = value),
						slider("spool_size", TetherlineConfig.SPOOL_SCALE,
								value -> text("unit.percent", Math.round(value * 100.0F)),
								settings -> settings.spoolScale, value -> config.spoolScale = value),
						tickBox("ribbon_to_player",
								settings -> settings.ribbonToPlayer, value -> config.ribbonToPlayer = value),
						tickBox("show_pole_hint",
								settings -> settings.showPoleHint, value -> config.showPoleHint = value),
						tickBox("show_inventory_button", settings -> settings.showInventoryButton,
								value -> config.showInventoryButton = value)))
				.category(category("light",
						needsLightMod(tickBox("poles_cast_light",
								settings -> settings.polesCastLight, value -> config.polesCastLight = value)),
						needsLightMod(slider("pole_brightness", TetherlineConfig.BRIGHTNESS, "light_level",
								settings -> settings.poleBrightness, value -> config.poleBrightness = value)),
						needsLightMod(slider("anchor_brightness", TetherlineConfig.BRIGHTNESS, "light_level",
								settings -> settings.anchorBrightness, value -> config.anchorBrightness = value))))
				.save(config::save)
				.build();
	}

	private static ConfigCategory category(String name, Option.Builder<?>... options) {
		ConfigCategory.Builder category = ConfigCategory.createBuilder().name(text("category." + name));
		for (Option.Builder<?> option : options) {
			category.option(option.build());
		}
		return category.build();
	}

	/** An option without a control yet. */
	private <T> Option.Builder<T> option(String name, Function<TetherlineConfig, T> value, Consumer<T> change) {
		return Option.<T>createBuilder()
				.name(text(name))
				.description(OptionDescription.of(text(name + ".description")))
				.binding(value.apply(defaults), () -> value.apply(config), change);
	}

	private Option.Builder<Boolean> tickBox(String name, Function<TetherlineConfig, Boolean> value,
			Consumer<Boolean> change) {
		return option(name, value, change).controller(TickBoxControllerBuilder::create);
	}

	/** @param unit the last part of the name of a text that takes the number */
	private Option.Builder<Integer> slider(String name, Range range, String unit,
			Function<TetherlineConfig, Integer> value, Consumer<Integer> change) {
		return option(name, value, change).controller(option -> IntegerSliderControllerBuilder.create(option)
				.range((int) range.min(), (int) range.max())
				.step((int) range.step())
				.formatValue(number -> text("unit." + unit, number)));
	}

	private Option.Builder<Float> slider(String name, Range range, Function<Float, Component> format,
			Function<TetherlineConfig, Float> value, Consumer<Float> change) {
		return option(name, value, change).controller(option -> FloatSliderControllerBuilder.create(option)
				.range(range.min(), range.max())
				.step(range.step())
				.formatValue(format::apply));
	}

	private Option.Builder<Color> color(String name, Function<TetherlineConfig, Integer> value,
			Consumer<Integer> change) {
		return option(name, settings -> new Color(value.apply(settings)),
				color -> change.accept(color.getRGB() & 0xFFFFFF)).controller(ColorControllerBuilder::create);
	}

	private Option.Builder<Corner> corner(String name, Function<TetherlineConfig, Corner> value,
			Consumer<Corner> change) {
		return option(name, value, change).controller(option -> EnumControllerBuilder.create(option)
				.enumClass(Corner.class)
				.formatValue(corner -> text("corner." + corner.name().toLowerCase(Locale.ROOT))));
	}

	/** Grey without the mod that makes the light; the descriptions say so. */
	private static <T> Option.Builder<T> needsLightMod(Option.Builder<T> option) {
		return option.available(FabricLoader.getInstance().isModLoaded(LIGHT_MOD_ID));
	}

	private static String decimal(float value, int places) {
		return String.format(Locale.ROOT, "%." + places + "f", value);
	}

	private static Component text(String name, Object... arguments) {
		return Component.translatable("tetherline.config." + name, arguments);
	}
}
