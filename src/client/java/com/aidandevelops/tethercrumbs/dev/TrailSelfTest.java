package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_SHOW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.render.TetherStyle;

/**
 * What the self-tests on the field of a {@link TestTrail} have in common. Places are relative to the field's origin, the
 * corner of the block that the first pole is on. Methods that say nothing else add steps to the script.
 */
abstract class TrailSelfTest extends ScriptedSelfTest {
	private static final int LARGEST_GUI_SCALE = 4;

	final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	final TestKeyboard keyboard = new TestKeyboard(script);
	final TetherWorld world;
	final TetherActions actions;
	final TestTrail trail;

	/** In a single-player save. */
	TrailSelfTest(TetherWorld world, TetherActions actions) {
		this(world, actions, true);
	}

	TrailSelfTest(TetherWorld world, TetherActions actions, boolean onlyInWorld) {
		super(onlyInWorld);
		this.world = world;
		this.actions = actions;
		trail = new TestTrail(world, actions);
	}

	final TetherSet set() {
		return world.tethers();
	}

	/** At once. */
	final boolean areLinked(int pole, int other) {
		boolean[] linked = {false};
		set().forEachNeighbour(pole, neighbour -> linked[0] |= neighbour == other);
		return linked[0];
	}

	/** At once, and only into this client's copy of the server's set, which will do for looking at. */
	final void addToOwnCopy(int x, int z, boolean anchor) {
		set().place(PolePosition.onFloor(trail.originX() + x, (int) trail.y(), trail.originZ() + z), anchor,
				config.rules(), (ax, ay, az, bx, by, bz) -> true);
	}

	// Settings

	/** At once, and saved. */
	final void change(Consumer<TetherCrumbsConfig> change) {
		change.accept(config);
		config.save();
	}

	final void use(TetherStyle style) {
		script.run(() -> change(settings -> settings.style = style)).waitTicks(TICKS_TO_SHOW);
	}

	/** Takes a picture in each, and leaves the last. */
	final void inEveryStyle(String picture) {
		for (TetherStyle style : TetherStyle.values()) {
			use(style);
			script.screenshot(picture + "-" + nameOf(style));
		}
	}

	/** As it is in the names of pictures. */
	static String nameOf(TetherStyle style) {
		return style.name().toLowerCase(Locale.ROOT);
	}

	/** Goes back to the automatic scale. */
	final void atEveryGuiScale(IntConsumer addSteps) {
		for (int guiScale = 1; guiScale <= LARGEST_GUI_SCALE; guiScale++) {
			setGuiScale(guiScale);
			addSteps.accept(guiScale);
		}
		setGuiScale(0);
	}

	private void setGuiScale(int scale) {
		script.run(() -> client.options.guiScale().set(scale)).waitTicks(TICKS_TO_SHOW);
	}

	// Looking

	/** Stands on the field and looks at a point. */
	final void look(double fromX, double fromZ, double x, double y, double z) {
		look(fromX, 0.0, fromZ, x, y, z);
	}

	/** @param fromY of the player's feet */
	final void look(double fromX, double fromY, double fromZ, double x, double y, double z) {
		look("@s", fromX, fromY, fromZ, x, y, z);
	}

	/** @param player who does, by name */
	final void look(String player, double fromX, double fromY, double fromZ, double x, double y, double z) {
		script.run(() -> lookNow(player, fromX, fromY, fromZ, x, y, z)).waitTicks(TICKS_TO_ARRIVE);
	}

	/** @param fromY of the camera, which is at the eyes of a player who is moved by the feet */
	final void view(double fromX, double fromY, double fromZ, double x, double y, double z) {
		script.run(() -> lookNow("@s", fromX, fromY - client.player.getEyeHeight(), fromZ, x, y, z))
				.waitTicks(TICKS_TO_ARRIVE);
	}

	private void lookNow(String player, double fromX, double fromY, double fromZ, double x, double y, double z) {
		TestWorld.lookFrom(client, player, trail.originX() + fromX, trail.y() + fromY, trail.originZ() + fromZ, trail.originX() + x,
				trail.y() + y, trail.originZ() + z);
	}

	/** A floating camera with nothing on the screen but the world. */
	final void startViewing() {
		script.run(() -> {
			TestWorld.command(client, "gamemode spectator @s");
			client.gui.hud.toggle();
		});
	}

	final void stopViewing() {
		script.run(() -> {
			client.gui.hud.toggle();
			TestWorld.command(client, "gamemode creative @s");
		}).waitTicks(TICKS_TO_ARRIVE);
	}

	/** Writes down what is left behind for {@link PlayVerifySelfTest}, and quits, at once. */
	final void writeDownAndQuit() {
		try {
			Files.writeString(client.gameDirectory.toPath().resolve(TetherDump.FILE), TetherDump.of(set()));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		client.stop();
	}
}
