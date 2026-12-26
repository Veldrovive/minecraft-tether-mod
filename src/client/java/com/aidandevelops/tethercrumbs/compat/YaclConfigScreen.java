package com.aidandevelops.tethercrumbs.compat;

import java.awt.Color;
import java.util.Locale;
import java.util.Set;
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

import com.aidandevelops.tethercrumbs.TetherCrumbsClient;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig.Corner;
import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.config.Range;
import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.render.TetherStyle;
import com.aidandevelops.tethercrumbs.render.WaveAnimation;

/**
 * The settings screen, built with YetAnotherConfigLib. Callers must first check that YetAnotherConfigLib is
 * installed: this is the only class that refers to it.
 *
 * <p>An option's texts are found by its name: {@code tethercrumbs.config.<name>} and the same with
 * {@code .description}.
 */
public final class YaclConfigScreen {
	private static final String LIGHT_MOD_ID = "lambdynlights";
	private static final Set<String> LIGHT_OPTIONS = Set.of("poles_cast_light", "pole_brightness", "anchor_brightness",
			"lines_cast_light", "line_brightness");

	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final TetherCrumbsConfig defaults = new TetherCrumbsConfig();
	/** Null where the player's own settings count. */
	private final @Nullable ServerRules serverRules = TetherCrumbsClient.serverRules();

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
		Option<Integer> waveSpacing = slider("wave_spacing", TetherCrumbsConfig.WAVE_SPACING, "blocks",
				settings -> settings.waveSpacing, value -> config.waveSpacing = value);
		Option<Integer> waveDepth = slider("wave_depth", TetherCrumbsConfig.WAVE_DEPTH_PERCENT, "percent",
				settings -> settings.waveDepthPercent, value -> config.waveDepthPercent = value);
		Option<Integer> wiggleHeight = slider("wiggle_height", TetherCrumbsConfig.WIGGLE_HEIGHT_CM, "centimeters",
				settings -> settings.wiggleHeightCm, value -> config.wiggleHeightCm = value);
		Option<Float> wiggleLength = slider("wiggle_length", TetherCrumbsConfig.WIGGLE_LENGTH,
				value -> text("unit.lines", decimal(value, 2)),
				settings -> settings.wiggleLength, value -> config.wiggleLength = value);
		Option<Boolean> mustBeCrafted = needs(BlockPoles.CRAFTED_MOD_ID, option("tethers_must_be_crafted",
				serverRules == null ? null : !serverRules.freePlacing(),
				settings -> settings.tethersMustBeCrafted, value -> config.tethersMustBeCrafted = value)
				.controller(TickBoxControllerBuilder::create).build());
		Boolean lightDecided = serverRules == null || serverRules.polesCastLight() ? null : false;
		Option<Boolean> polesCastLight = option("poles_cast_light", lightDecided,
				settings -> settings.polesCastLight, value -> config.polesCastLight = value)
				.controller(TickBoxControllerBuilder::create).build();
		Option<Integer> poleBrightness = slider("pole_brightness", TetherCrumbsConfig.BRIGHTNESS, "light_level",
				settings -> settings.poleBrightness, value -> config.poleBrightness = value);
		Option<Integer> anchorBrightness = slider("anchor_brightness", TetherCrumbsConfig.BRIGHTNESS, "light_level",
				settings -> settings.anchorBrightness, value -> config.anchorBrightness = value);
		Option<Boolean> linesCastLight = option("lines_cast_light", lightDecided,
				settings -> settings.linesCastLight, value -> config.linesCastLight = value)
				.controller(TickBoxControllerBuilder::create).build();
		Option<Integer> lineBrightness = slider("line_brightness", TetherCrumbsConfig.BRIGHTNESS, "light_level",
				settings -> settings.lineBrightness, value -> config.lineBrightness = value);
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
			boolean light = FabricLoader.getInstance().isModLoaded(LIGHT_MOD_ID)
					&& !TetherCrumbsClient.tethersMustBeCrafted(mustBeCrafted.pendingValue());
			polesCastLight.setAvailable(light && lightDecided == null);
			poleBrightness.setAvailable(light);
			anchorBrightness.setAvailable(light);
			linesCastLight.setAvailable(light && lightDecided == null);
			lineBrightness.setAvailable(light);
		};
		style.addEventListener((option, event) -> greyOutWhatHasNoEffect.run());
		waveAnimation.addEventListener((option, event) -> greyOutWhatHasNoEffect.run());
		mustBeCrafted.addEventListener((option, event) -> greyOutWhatHasNoEffect.run());
		greyOutWhatHasNoEffect.run();
		return YetAnotherConfigLib.createBuilder()
				.title(text("title"))
				.category(category("tethers",
						slider("link_distance", ServerRules.LINK_DISTANCE, "blocks",
								serverRules == null ? null : serverRules.linkDistance(),
								settings -> settings.linkDistance, value -> config.linkDistance = value),
						slider("draw_distance", TetherCrumbsConfig.DRAW_DISTANCE, "blocks",
								settings -> settings.drawDistance, value -> config.drawDistance = value),
						mustBeCrafted,
						tickBox("keys_place_poles",
								settings -> settings.keysPlacePoles, value -> config.keysPlacePoles = value),
						tickBox("click_removes_pole",
								settings -> settings.clickRemovesPole, value -> config.clickRemovesPole = value),
						tickBox("pickaxe_places_pole",
								settings -> settings.pickaxePlacesPole, value -> config.pickaxePlacesPole = value)))
				.category(category("look",
						style, tetherColor,
						color("anchor_color", settings -> settings.anchorColor, value -> config.anchorColor = value),
						slider("ribbon_width", TetherCrumbsConfig.RIBBON_WIDTH,
								value -> text("unit.blocks", decimal(value, 2)),
								settings -> settings.ribbonWidth, value -> config.ribbonWidth = value),
						slider("droop", TetherCrumbsConfig.DROOP_PERCENT, "percent",
								settings -> settings.droopPercent, value -> config.droopPercent = value)))
				.category(category("waves",
						tickBox("show_waves", settings -> settings.waves, value -> config.waves = value),
						waveAnimation,
						slider("wave_speed", TetherCrumbsConfig.WAVE_SPEED,
								value -> text("unit.blocks_per_second", decimal(value, 1)),
								settings -> settings.waveSpeed, value -> config.waveSpeed = value),
						waveSpacing, waveDepth, wiggleHeight, wiggleLength))
				.category(category("screen",
						tickBox("show_spool", settings -> settings.showSpool, value -> config.showSpool = value),
						choice("spool_corner", Corner.class,
								settings -> settings.spoolCorner, value -> config.spoolCorner = value),
						slider("spool_offset_x", TetherCrumbsConfig.SPOOL_OFFSET, "pixels",
								settings -> settings.spoolOffsetX, value -> config.spoolOffsetX = value),
						slider("spool_offset_y", TetherCrumbsConfig.SPOOL_OFFSET, "pixels",
								settings -> settings.spoolOffsetY, value -> config.spoolOffsetY = value),
						slider("spool_size", TetherCrumbsConfig.SPOOL_SCALE,
								value -> text("unit.percent", Math.round(value * 100.0F)),
								settings -> settings.spoolScale, value -> config.spoolScale = value),
						tickBox("ribbon_to_player",
								settings -> settings.ribbonToPlayer, value -> config.ribbonToPlayer = value),
						tickBox("show_pole_hint",
								settings -> settings.showPoleHint, value -> config.showPoleHint = value),
						tickBox("show_inventory_button", settings -> settings.showInventoryButton,
								value -> config.showInventoryButton = value)))
				.category(category("light",
						polesCastLight, poleBrightness, anchorBrightness, linesCastLight, lineBrightness))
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

	/** With the tethers to craft, the options for light also say when they have no effect, and why. */
	private static Component[] describe(String name) {
		Component description = text(name + ".description");
		return BlockPoles.hasBlocks() && LIGHT_OPTIONS.contains(name)
				? new Component[] {description, text("light_while_crafted")} : new Component[] {description};
	}

	/** An option without a control yet. */
	private <T> Option.Builder<T> option(String name, Function<TetherCrumbsConfig, T> value, Consumer<T> change) {
		return Option.<T>createBuilder()
				.name(text(name))
				.description(OptionDescription.of(describe(name)))
				.binding(value.apply(defaults), () -> value.apply(config), change);
	}

	/**
	 * An option without a control yet, for a setting that a server can decide. The player's own value is kept, but
	 * neither shown nor changeable then.
	 *
	 * @param decided what the server decided, or null if it is up to the player
	 */
	private <T> Option.Builder<T> option(String name, @Nullable T decided, Function<TetherCrumbsConfig, T> value,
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

	private Option<Boolean> tickBox(String name, Function<TetherCrumbsConfig, Boolean> value,
			Consumer<Boolean> change) {
		return option(name, value, change).controller(TickBoxControllerBuilder::create).build();
	}

	/** @param unit the last part of the name of a text that takes the number */
	private Option<Integer> slider(String name, Range range, String unit,
			Function<TetherCrumbsConfig, Integer> value, Consumer<Integer> change) {
		return slider(name, range, unit, null, value, change);
	}

	private Option<Integer> slider(String name, Range range, String unit, @Nullable Integer decided,
			Function<TetherCrumbsConfig, Integer> value, Consumer<Integer> change) {
		return option(name, decided, value, change).controller(option -> IntegerSliderControllerBuilder.create(option)
				.range((int) range.min(), (int) range.max())
				.step((int) range.step())
				.formatValue(number -> text("unit." + unit, number))).build();
	}

	private Option<Float> slider(String name, Range range, Function<Float, Component> format,
			Function<TetherCrumbsConfig, Float> value, Consumer<Float> change) {
		return option(name, value, change).controller(option -> FloatSliderControllerBuilder.create(option)
				.range(range.min(), range.max())
				.step(range.step())
				.formatValue(format::apply)).build();
	}

	private Option<Color> color(String name, Function<TetherCrumbsConfig, Integer> value,
			Consumer<Integer> change) {
		return option(name, settings -> new Color(value.apply(settings)),
				color -> change.accept(color.getRGB() & 0xFFFFFF)).controller(ColorControllerBuilder::create)
				.build();
	}

	/** The values are named by {@code tethercrumbs.config.<name>.<value>}. */
	private <E extends Enum<E>> Option<E> choice(String name, Class<E> values, Function<TetherCrumbsConfig, E> value,
			Consumer<E> change) {
		return option(name, value, change).controller(option -> EnumControllerBuilder.create(option)
				.enumClass(values)
				.formatValue(choice -> text(name + "." + choice.name().toLowerCase(Locale.ROOT)))).build();
	}

	/** Grey without that mod; the descriptions say so. */
	private static <T> Option<T> needs(String modId, Option<T> option) {
		if (!FabricLoader.getInstance().isModLoaded(modId)) {
			option.setAvailable(false);
		}
		return option;
	}

	private static String decimal(float value, int places) {
		return String.format(Locale.ROOT, "%." + places + "f", value);
	}

	private static Component text(String name, Object... arguments) {
		return Component.translatable("tethercrumbs.config." + name, arguments);
	}
}
