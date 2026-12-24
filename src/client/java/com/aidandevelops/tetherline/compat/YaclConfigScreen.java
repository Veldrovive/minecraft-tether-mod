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
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.TetherlineConfig.Corner;
import com.aidandevelops.tetherline.config.Range;
import com.aidandevelops.tetherline.config.ServerRules;
import com.aidandevelops.tetherline.render.TetherStyle;
import com.aidandevelops.tetherline.render.WaveAnimation;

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
	/** Null where the player's own settings count. */
	private final @Nullable ServerRules serverRules = TetherlineClient.serverRules();

	private YaclConfigScreen() {
	}

	public static Screen create(Screen parent) {
		return new YaclConfigScreen().build().generateScreen(parent);
	}

	private YetAnotherConfigLib build() {
		Option<Color> tetherColor = color("tether_color",
				settings -> settings.tetherColor, value -> config.tetherColor = value);
		Option<TetherStyle> style = choice("style", TetherStyle.class,
				settings -> settings.style, value -> config.style = value);
		Option<WaveAnimation> waveAnimation = choice("wave_animation", WaveAnimation.class,
				settings -> settings.waveAnimation, value -> config.waveAnimation = value);
		Option<Integer> waveSpacing = slider("wave_spacing", TetherlineConfig.WAVE_SPACING, "blocks",
				settings -> settings.waveSpacing, value -> config.waveSpacing = value);
		Option<Integer> waveDepth = slider("wave_depth", TetherlineConfig.WAVE_DEPTH_PERCENT, "percent",
				settings -> settings.waveDepthPercent, value -> config.waveDepthPercent = value);
		Option<Integer> wiggleHeight = slider("wiggle_height", TetherlineConfig.WIGGLE_HEIGHT_CM, "centimeters",
				settings -> settings.wiggleHeightCm, value -> config.wiggleHeightCm = value);
		Option<Float> wiggleLength = slider("wiggle_length", TetherlineConfig.WIGGLE_LENGTH,
				value -> text("unit.lines", decimal(value, 2)),
				settings -> settings.wiggleLength, value -> config.wiggleLength = value);
		// Follows the choices at once, before they are saved.
		Runnable greyOutWhatHasNoEffect = () -> {
			// The other styles have the colours of their material.
			tetherColor.setAvailable(style.pendingValue() == TetherStyle.GLOW);
			boolean dims = waveAnimation.pendingValue().dims(style.pendingValue());
			boolean wiggles = waveAnimation.pendingValue().wiggles(style.pendingValue());
			waveSpacing.setAvailable(dims);
			waveDepth.setAvailable(dims);
			wiggleHeight.setAvailable(wiggles);
			wiggleLength.setAvailable(wiggles);
		};
		style.addEventListener((option, event) -> greyOutWhatHasNoEffect.run());
		waveAnimation.addEventListener((option, event) -> greyOutWhatHasNoEffect.run());
		greyOutWhatHasNoEffect.run();
		return YetAnotherConfigLib.createBuilder()
				.title(text("title"))
				.category(category("tethers",
						slider("link_distance", ServerRules.LINK_DISTANCE, "blocks",
								serverRules == null ? null : serverRules.linkDistance(),
								settings -> settings.linkDistance, value -> config.linkDistance = value),
						slider("links_per_pole", ServerRules.LINKS_PER_POLE, "links",
								serverRules == null ? null : serverRules.linksPerPole(),
								settings -> settings.linksPerPole, value -> config.linksPerPole = value),
						slider("smallest_loop", ServerRules.SMALLEST_LOOP, "poles",
								serverRules == null ? null : serverRules.smallestLoop(),
								settings -> settings.smallestLoop, value -> config.smallestLoop = value),
						slider("draw_distance", TetherlineConfig.DRAW_DISTANCE, "blocks",
								settings -> settings.drawDistance, value -> config.drawDistance = value),
						tickBox("click_removes_pole",
								settings -> settings.clickRemovesPole, value -> config.clickRemovesPole = value)))
				.category(category("look",
						style, tetherColor,
						color("anchor_color", settings -> settings.anchorColor, value -> config.anchorColor = value),
						slider("ribbon_width", TetherlineConfig.RIBBON_WIDTH,
								value -> text("unit.blocks", decimal(value, 2)),
								settings -> settings.ribbonWidth, value -> config.ribbonWidth = value),
						slider("droop", TetherlineConfig.DROOP_PERCENT, "percent",
								settings -> settings.droopPercent, value -> config.droopPercent = value)))
				.category(category("waves",
						tickBox("show_waves", settings -> settings.waves, value -> config.waves = value),
						waveAnimation,
						slider("wave_speed", TetherlineConfig.WAVE_SPEED,
								value -> text("unit.blocks_per_second", decimal(value, 1)),
								settings -> settings.waveSpeed, value -> config.waveSpeed = value),
						waveSpacing, waveDepth, wiggleHeight, wiggleLength))
				.category(category("screen",
						tickBox("show_spool", settings -> settings.showSpool, value -> config.showSpool = value),
						choice("spool_corner", Corner.class,
								settings -> settings.spoolCorner, value -> config.spoolCorner = value),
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
						needsLightMod(option("poles_cast_light",
								serverRules == null || serverRules.polesCastLight() ? null : false,
								settings -> settings.polesCastLight, value -> config.polesCastLight = value)
								.controller(TickBoxControllerBuilder::create).build()),
						needsLightMod(slider("pole_brightness", TetherlineConfig.BRIGHTNESS, "light_level",
								settings -> settings.poleBrightness, value -> config.poleBrightness = value)),
						needsLightMod(slider("anchor_brightness", TetherlineConfig.BRIGHTNESS, "light_level",
								settings -> settings.anchorBrightness, value -> config.anchorBrightness = value))))
				.save(config::save)
				.build();
	}

	private static ConfigCategory category(String name, Option<?>... options) {
		ConfigCategory.Builder category = ConfigCategory.createBuilder().name(text("category." + name));
		for (Option<?> option : options) {
			category.option(option);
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

	/**
	 * An option without a control yet, for a setting that a server can decide. The player's own value is kept, but
	 * neither shown nor changeable then.
	 *
	 * @param decided what the server decided, or null if it is up to the player
	 */
	private <T> Option.Builder<T> option(String name, @Nullable T decided, Function<TetherlineConfig, T> value,
			Consumer<T> change) {
		if (decided == null) {
			return option(name, value, change);
		}
		return Option.<T>createBuilder()
				.name(text(name))
				.description(OptionDescription.of(text(name + ".description"), text("set_by_server")))
				.binding(decided, () -> decided, ignored -> { })
				.available(false);
	}

	private Option<Boolean> tickBox(String name, Function<TetherlineConfig, Boolean> value,
			Consumer<Boolean> change) {
		return option(name, value, change).controller(TickBoxControllerBuilder::create).build();
	}

	/** @param unit the last part of the name of a text that takes the number */
	private Option<Integer> slider(String name, Range range, String unit,
			Function<TetherlineConfig, Integer> value, Consumer<Integer> change) {
		return slider(name, range, unit, null, value, change);
	}

	private Option<Integer> slider(String name, Range range, String unit, @Nullable Integer decided,
			Function<TetherlineConfig, Integer> value, Consumer<Integer> change) {
		return option(name, decided, value, change).controller(option -> IntegerSliderControllerBuilder.create(option)
				.range((int) range.min(), (int) range.max())
				.step((int) range.step())
				.formatValue(number -> text("unit." + unit, number))).build();
	}

	private Option<Float> slider(String name, Range range, Function<Float, Component> format,
			Function<TetherlineConfig, Float> value, Consumer<Float> change) {
		return option(name, value, change).controller(option -> FloatSliderControllerBuilder.create(option)
				.range(range.min(), range.max())
				.step(range.step())
				.formatValue(format::apply)).build();
	}

	private Option<Color> color(String name, Function<TetherlineConfig, Integer> value,
			Consumer<Integer> change) {
		return option(name, settings -> new Color(value.apply(settings)),
				color -> change.accept(color.getRGB() & 0xFFFFFF)).controller(ColorControllerBuilder::create)
				.build();
	}

	/** The values are named by {@code tetherline.config.<name>.<value>}. */
	private <E extends Enum<E>> Option<E> choice(String name, Class<E> values, Function<TetherlineConfig, E> value,
			Consumer<E> change) {
		return option(name, value, change).controller(option -> EnumControllerBuilder.create(option)
				.enumClass(values)
				.formatValue(choice -> text(name + "." + choice.name().toLowerCase(Locale.ROOT)))).build();
	}

	/** Grey without the mod that makes the light; the descriptions say so. */
	private static Option<?> needsLightMod(Option<?> option) {
		if (!FabricLoader.getInstance().isModLoaded(LIGHT_MOD_ID)) {
			option.setAvailable(false);
		}
		return option;
	}

	private static String decimal(float value, int places) {
		return String.format(Locale.ROOT, "%." + places + "f", value);
	}

	private static Component text(String name, Object... arguments) {
		return Component.translatable("tetherline.config." + name, arguments);
	}
}
