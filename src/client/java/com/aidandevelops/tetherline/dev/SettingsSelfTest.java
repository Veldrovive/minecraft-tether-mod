package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.LAST;
import static com.aidandevelops.tetherline.dev.TestTrail.POLE_COUNT;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_FOR_CHUNKS;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.function.Consumer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.TetherlineConfig.Corner;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.config.ServerRules;
import com.aidandevelops.tetherline.config.ServerRules.RemovePermission;
import com.aidandevelops.tetherline.core.ConnectionProbe;
import com.aidandevelops.tetherline.network.TetherPayloads;
import com.aidandevelops.tetherline.render.TetherRenderer;
import com.aidandevelops.tetherline.render.TetherStyle;
import com.aidandevelops.tetherline.render.WaveAnimation;

/**
 * Lays a trail, then changes one setting after another the way the settings screen does, takes a screenshot of what each
 * does to the same view, by night for the light, and quits.
 * Expects the default settings and leaves others.
 */
final class SettingsSelfTest implements ClientTickEvents.EndTick {
	/** Beside the last link, in blocks: close enough to be connected. */
	private static final double VIEW_DISTANCE = 7.0;
	/** Within the default draw distance, but not within the shortest. */
	private static final double HIGH_ABOVE = 130.0;
	private static final int WAVES_TAB = 2;
	/** With the ticks a picture takes, one second. */
	private static final int TICKS_BETWEEN_PAIR = 15;
	/** For the light engine to notice and the world around the poles to be meshed again. */
	private static final int TICKS_FOR_LIGHT = 60;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherRenderer renderer;
	private final TetherWorld world;
	private final TetherActions actions;
	private final PlayerConnection connection;
	private final TestTrail trail;
	private final Script script = new Script();
	private int linksBefore;

	SettingsSelfTest(TetherRenderer renderer, TetherWorld world, TetherActions actions, PlayerConnection connection) {
		this.renderer = renderer;
		this.world = world;
		this.actions = actions;
		this.connection = connection;
		trail = new TestTrail(world, actions);

		trail.lay(script);
		script.run(() -> ClientPlayNetworking.send(new TetherPayloads.SwitchAnchor(trail.id(LAST))));
		changeLook();
		changeWaveAnimation();
		changeSpool();
		changeRules();
		changeDrawDistance();
		changeLight();
		script.run(client::stop);
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (TestWorld.isReady(client)) {
			script.tick();
		}
	}

	private void changeLook() {
		viewLastLink();
		script.screenshot("settings-01-defaults");
		change("orange tethers, purple anchors", settings -> {
			settings.tetherColor = 0xFF6A1E;
			settings.anchorColor = 0xB060FF;
		});
		script.screenshot("settings-02-colors");
		change("the default colours, the widest ribbon", settings -> {
			TetherlineConfig defaults = new TetherlineConfig();
			settings.tetherColor = defaults.tetherColor;
			settings.anchorColor = defaults.anchorColor;
			settings.ribbonWidth = TetherlineConfig.RIBBON_WIDTH.max();
		});
		script.screenshot("settings-03-wide");
		change("the default width, no droop", settings -> {
			settings.ribbonWidth = new TetherlineConfig().ribbonWidth;
			settings.droopPercent = 0;
		});
		script.screenshot("settings-04-no-droop");
		change("the deepest droop", settings -> settings.droopPercent = (int) TetherlineConfig.DROOP_PERCENT.max());
		script.screenshot("settings-05-deep-droop");
		change("the default droop, deep and narrow waves", settings -> {
			settings.droopPercent = new TetherlineConfig().droopPercent;
			settings.waveDepthPercent = (int) TetherlineConfig.WAVE_DEPTH_PERCENT.max();
			settings.waveSpacing = (int) TetherlineConfig.WAVE_SPACING.min();
		});
		script.screenshot("settings-06-strong-waves");
		change("no waves", settings -> settings.waves = false);
		script.screenshot("settings-07-no-waves");
		change("no ribbon to the player", settings -> settings.ribbonToPlayer = false);
		script.screenshot("settings-08-no-player-ribbon");
		for (TetherStyle style : new TetherStyle[] {TetherStyle.ROPE, TetherStyle.CHAIN, TetherStyle.GLOW}) {
			change("the style " + style, settings -> settings.style = style);
			script.screenshot("settings-style-" + style.name().toLowerCase(Locale.ROOT));
		}
	}

	/** In the settings screen, whose options must follow which animation is in force. */
	private void changeWaveAnimation() {
		change("waves again", settings -> settings.waves = true);
		script.run(() -> TestSettingsScreen.open(client)).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			checkWaveOptions(WaveAnimation.AUTO, TetherStyle.GLOW, WaveAnimation.DIMMING);
			TestSettingsScreen.tabBar(client).selectTab(WAVES_TAB, false);
		}).waitTicks(TICKS_TO_SHOW).screenshot("settings-waves-tab-glow").run(() -> {
			TestSettingsScreen.change(client, "style", TetherStyle.CHAIN);
			checkWaveOptions(WaveAnimation.AUTO, TetherStyle.CHAIN, WaveAnimation.WIGGLE);
			TestSettingsScreen.change(client, "style", TetherStyle.ROPE);
			checkWaveOptions(WaveAnimation.AUTO, TetherStyle.ROPE, WaveAnimation.WIGGLE);
			TestSettingsScreen.change(client, "wiggle_height", (int) TetherlineConfig.WIGGLE_HEIGHT_CM.max());
			TestSettingsScreen.change(client, "wiggle_length", 1.5F);
			checkFile("\"waveAnimation\": \"AUTO\"");
			checkFile("\"wiggleHeightCm\": 30");
			checkFile("\"wiggleLength\": 1.5");
		}).waitTicks(TICKS_TO_SHOW).screenshot("settings-waves-tab-rope").run(() -> client.gui.screen().onClose())
				.waitTicks(TICKS_TO_SHOW).screenshot("settings-wiggle-auto-rope")
				.run(() -> TestSettingsScreen.open(client)).waitTicks(TICKS_TO_ARRIVE).run(() -> {
					// As the screen opens, before anything is chosen in it.
					checkWaveOptions(WaveAnimation.AUTO, TetherStyle.ROPE, WaveAnimation.WIGGLE);
					TestSettingsScreen.change(client, "wave_animation", WaveAnimation.DIMMING);
					checkWaveOptions(WaveAnimation.DIMMING, TetherStyle.ROPE, WaveAnimation.DIMMING);
					TestSettingsScreen.change(client, "style", TetherStyle.GLOW);
					TestSettingsScreen.change(client, "wave_animation", WaveAnimation.WIGGLE);
					checkWaveOptions(WaveAnimation.WIGGLE, TetherStyle.GLOW, WaveAnimation.WIGGLE);
					checkFile("\"waveAnimation\": \"WIGGLE\"");
					client.gui.screen().onClose();
				}).waitTicks(TICKS_TO_SHOW).screenshot("settings-wiggle-glow");
		for (TetherStyle style : new TetherStyle[] {TetherStyle.ROPE, TetherStyle.GLOW}) {
			showBoth(style);
		}
		change("the default wave animation", settings -> {
			settings.waveAnimation = WaveAnimation.AUTO;
			settings.wiggleHeightCm = new TetherlineConfig().wiggleHeightCm;
			settings.wiggleLength = new TetherlineConfig().wiggleLength;
		});
	}

	/** Dimming and wiggle at once, in two pictures a second apart. */
	private void showBoth(TetherStyle style) {
		String name = "settings-both-" + style.name().toLowerCase(Locale.ROOT);
		script.run(() -> TestSettingsScreen.open(client)).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			TestSettingsScreen.tabBar(client).selectTab(WAVES_TAB, false);
			TestSettingsScreen.change(client, "style", style);
			TestSettingsScreen.change(client, "wave_animation", WaveAnimation.BOTH);
			checkWaveOptions(WaveAnimation.BOTH, style, WaveAnimation.BOTH);
			checkFile("\"waveAnimation\": \"BOTH\"");
		}).waitTicks(TICKS_TO_SHOW).screenshot(name + "-tab").run(() -> client.gui.screen().onClose())
				.waitTicks(TICKS_TO_SHOW).screenshot(name).waitTicks(TICKS_BETWEEN_PAIR).screenshot(name + "-later");
	}

	private void checkWaveOptions(WaveAnimation chosen, TetherStyle style, WaveAnimation inForce) {
		Script.check(chosen + " with " + style + " is " + inForce, config.waveAnimation == chosen
				&& config.style == style && config.waveAnimation.inForce(config.style) == inForce);
		TestSettingsScreen.checkOption(client, "wave_animation", chosen, true);
		TestSettingsScreen.checkOption(client, "wave_spacing", config.waveSpacing, inForce != WaveAnimation.WIGGLE);
		TestSettingsScreen.checkOption(client, "wave_depth", config.waveDepthPercent, inForce != WaveAnimation.WIGGLE);
		TestSettingsScreen.checkOption(client, "wiggle_height", config.wiggleHeightCm, inForce != WaveAnimation.DIMMING);
		TestSettingsScreen.checkOption(client, "wiggle_length", config.wiggleLength, inForce != WaveAnimation.DIMMING);
	}

	private static void checkFile(String setting) {
		try {
			Script.check("the settings file has " + setting, Files.readString(FabricLoader.getInstance().getConfigDir()
					.resolve(Tetherline.MOD_ID + ".json")).contains(setting));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private void changeSpool() {
		change("the spool at the top left, twice as large", settings -> {
			settings.spoolCorner = Corner.TOP_LEFT;
			settings.spoolScale = 2.0F;
		});
		script.screenshot("settings-09-spool-top-left-large");
		change("farther from the edges than the screen is wide", settings -> {
			settings.spoolCorner = Corner.TOP_RIGHT;
			settings.spoolOffsetX = (int) TetherlineConfig.SPOOL_OFFSET.max();
			settings.spoolOffsetY = (int) TetherlineConfig.SPOOL_OFFSET.max();
			settings.spoolScale = TetherlineConfig.SPOOL_SCALE.max();
		});
		script.screenshot("settings-10-spool-far-from-edges");
		change("the spool at the bottom left, default size", settings -> {
			TetherlineConfig defaults = new TetherlineConfig();
			settings.spoolCorner = Corner.BOTTOM_LEFT;
			settings.spoolOffsetX = defaults.spoolOffsetX;
			settings.spoolOffsetY = defaults.spoolOffsetY;
			settings.spoolScale = defaults.spoolScale;
		});
		script.screenshot("settings-11-spool-bottom-left");
		trail.standBehindWall(script);
		script.run(() -> check("the wall blocks the connection", ConnectionProbe.State.BLOCKED))
				.screenshot("settings-12-spool-bottom-left-blocked").run(trail::removeWall);
		viewLastLink();
		change("no spool", settings -> settings.showSpool = false);
		script.screenshot("settings-13-no-spool");
	}

	/** The rules of the player's own world are their settings. */
	private void changeRules() {
		trail.standPastLast(script, 20);
		script.run(() -> {
			check("20 blocks are out of reach", ConnectionProbe.State.NONE);
			TestSettingsScreen.open(client);
		}).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			TestSettingsScreen.checkOption(client, "link_distance", 16, true);
			TestSettingsScreen.checkOption(client, "links_per_pole", 4, true);
			TestSettingsScreen.checkOption(client, "smallest_loop", 5, true);
			TestSettingsScreen.checkOption(client, "poles_cast_light", true, true);
			TestSettingsScreen.change(client, "link_distance", 32);
			TestSettingsScreen.change(client, "links_per_pole", 1);
			TestSettingsScreen.change(client, "smallest_loop", 3);
		}).waitTicks(TICKS_TO_SHOW).run(() -> Script.check("the world goes by them at once",
				new ServerRules(32, 1, 3, true, 0, RemovePermission.ANYONE).equals(world.serverRules())))
				.screenshot("settings-13-own-world").run(() -> client.gui.screen().onClose()).waitTicks(TICKS_TO_SHOW).run(() -> {
					check("20 blocks are within reach", ConnectionProbe.State.CONNECTED);
					Script.check("the spool goes by the new distance",
							Math.abs(connection.spool().lineLeft() - (1.0 - 20.0 / 32.0)) < 0.01);
					linksBefore = world.tethers().linkCount();
					actions.placeOrRemoveTether(client.player);
				}).waitTicks(TICKS_TO_SHOW).run(() -> {
					Script.check("a new pole makes one link", world.tethers().poleCount() == POLE_COUNT + 1
							&& world.tethers().linkCount() == linksBefore + 1);
					trail.removePoleAtFeet();
					TestWorld.command(client, "tetherline reload");
				}).waitTicks(TICKS_TO_SHOW).run(() -> Script.check("the command to reload changes nothing",
						world.serverRules().equals(config.hostRules())));
		change("the default distance and links", settings -> {
			TetherlineConfig defaults = new TetherlineConfig();
			settings.linkDistance = defaults.linkDistance;
			settings.linksPerPole = defaults.linksPerPole;
			settings.smallestLoop = defaults.smallestLoop;
		});
		script.run(() -> check("20 blocks are out of reach again", ConnectionProbe.State.NONE));
	}

	private void changeDrawDistance() {
		script.run(() -> {
			TestWorld.command(client, "gamemode spectator @s");
			TestWorld.lookFrom(client, trail.x(LAST), trail.y() + HIGH_ABOVE, trail.z(LAST), trail.x(0), trail.y(),
					trail.z(0));
		}).waitTicks(TICKS_TO_ARRIVE).run(() -> Script.check("from high above the trail is drawn",
				renderer.stats().meshedCells() > 0));
		change("the shortest draw distance",
				settings -> settings.drawDistance = (int) TetherlineConfig.DRAW_DISTANCE.min());
		script.run(() -> Script.check("now it is not", renderer.stats().cells() == 0));
		change("the default draw distance", settings -> settings.drawDistance = new TetherlineConfig().drawDistance);
		script.run(() -> {
			Script.check("and now it is again", renderer.stats().meshedCells() > 0);
			TestWorld.command(client, "gamemode creative @s");
		});
	}

	private void changeLight() {
		script.run(() -> TestWorld.command(client, "time set midnight"));
		viewLastLink();
		script.waitTicks(TICKS_FOR_LIGHT).run(() -> checkLit("all poles are lit", POLE_COUNT))
				.screenshot("settings-14-night-light-on");
		change("poles cast no light", settings -> settings.polesCastLight = false);
		script.waitTicks(TICKS_FOR_LIGHT).run(() -> checkLit("no pole is lit", 0))
				.screenshot("settings-15-night-light-off");
		change("poles as bright as can be, anchors as dark", settings -> {
			settings.polesCastLight = true;
			settings.poleBrightness = (int) TetherlineConfig.BRIGHTNESS.max();
			settings.anchorBrightness = (int) TetherlineConfig.BRIGHTNESS.min();
		});
		script.waitTicks(TICKS_FOR_LIGHT).run(() -> checkLit("all poles are lit again", POLE_COUNT))
				.screenshot("settings-16-night-bright-poles");
		trail.visitNether(script, () -> checkLit("no pole is lit in the nether", 0));
		script.waitFor("the overworld's tethers come back", () -> client.level.dimension() == Level.OVERWORLD
				&& world.tethers() != null && world.tethers().poleCount() == POLE_COUNT).waitTicks(TICKS_FOR_CHUNKS);
		// From the other side, so that poles that were behind the camera when they became lights are looked at.
		script.run(() -> TestWorld.lookFrom(client, trail.x(LAST) + 6.0, trail.y() + 4.0, trail.z(LAST), trail.x(0),
				trail.y(), trail.z(0))).waitTicks(TICKS_TO_ARRIVE).run(() -> checkLit("back in the overworld all "
				+ "but the first are lit, which is too far away here", POLE_COUNT - 1)).screenshot("settings-17-night-after-nether");
	}

	/** Stands beside the last link and looks at it, with the poles at both its ends in view. */
	private void viewLastLink() {
		script.run(() -> {
			double dx = trail.x(LAST) - trail.x(LAST - 1);
			double dz = trail.z(LAST) - trail.z(LAST - 1);
			double scale = VIEW_DISTANCE / Math.sqrt(dx * dx + dz * dz);
			double middleX = trail.x(LAST) - dx / 2.0;
			double middleZ = trail.z(LAST) - dz / 2.0;
			TestWorld.lookFrom(client, middleX + dz * scale, trail.y(), middleZ - dx * scale, middleX, trail.y() + 0.6,
					middleZ);
		}).waitTicks(TICKS_TO_ARRIVE);
	}

	private void change(String what, Consumer<TetherlineConfig> change) {
		script.run(() -> {
			change.accept(config);
			config.save();
			Tetherline.LOGGER.info("Self-test: applied: {}", what);
		}).waitTicks(TICKS_TO_SHOW);
	}

	private void check(String what, ConnectionProbe.State expected) {
		Script.check(what, connection.probe().state() == expected);
	}

	private void checkLit(String what, int expected) {
		int lit = TetherlineClient.poleLighting().litPoles();
		Tetherline.LOGGER.info("Self-test: {} poles are registered as lights", lit);
		Script.check(what, lit == expected);
	}
}
