package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_FOR_CHUNKS;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.util.Locale;
import java.util.function.Consumer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.PolePosition;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.render.TetherRenderer;
import com.aidandevelops.tetherline.render.TetherStyle;
import com.aidandevelops.tetherline.render.WaveAnimation;

/**
 * Takes screenshots of the same places in every style and quits: a chain of poles on open ground, then a level field
 * with poles close up, by night with and without a torch, in a dark room, in a long row, the wiggle, and the line to the
 * player.
 */
final class LookSelfTest implements ClientTickEvents.EndTick {
	/** For chunks around a new place to be drawn. */
	private static final int TICKS_FOR_TERRAIN = 60;
	/** One second, in which the waves come 3 blocks farther. */
	private static final int TICKS_BETWEEN_PAIR = 20;
	/** For the cells around the player to have their light updated, each in its turn. */
	private static final int TICKS_FOR_LIGHT = 100;

	/** The dark room around the last pole, relative to the field's origin, with a doorway the line comes in by. */
	private static final int ROOM_MIN_X = 38;
	private static final int ROOM_MAX_X = 52;
	private static final int ROOM_MIN_Z = -2;
	private static final int ROOM_MAX_Z = 12;
	private static final int ROOM_HEIGHT = 5;

	/** The long row, on a strip of its own beside the field. */
	private static final int ROW_POLES = 36;
	private static final int ROW_SPACING = 6;
	private static final int ROW_Z = -30;
	private static final int STRIP_MIN_X = -10;
	private static final int STRIP_MAX_X = ROW_POLES * ROW_SPACING;
	private static final int STRIP_HALF_WIDTH = 4;
	private static final int STRIP_CLEARANCE = 14;

	/** Links of 16, 9, 13 and 4 blocks for the wiggle, on level ground beside the row that has room for the camera. */
	private static final int[] WIGGLE_POLES = {0, 16, 25, 38, 42};
	/** Two anchors, so that the waves part in the middle of the link between them. */
	private static final int[] WIGGLE_ANCHORS = {60, 74};
	private static final int WIGGLE_Z = -52;
	/** Together one round of the wiggle. */
	private static final int WIGGLE_STILLS = 8;
	private static final int TICKS_BETWEEN_STILLS = 9;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherRenderer renderer;
	private final TetherWorld world;
	private final TestTrail trail;
	private final Script script = new Script();
	private TestTethers chain;

	LookSelfTest(TetherRenderer renderer, TetherWorld world, TetherActions actions) {
		this.renderer = renderer;
		this.world = world;
		trail = new TestTrail(world, actions);

		viewChain();
		script.run(() -> renderer.show(world.tethers()));
		trail.lay(script);
		script.run(this::addRow).run(this::addWiggleLine);
		viewCloseUp();
		viewRow();
		viewWiggle();
		viewLineToPlayer();
		viewAtNight();
		viewInDarkRoom();
		script.run(client::stop);
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (TestWorld.isReady(client)) {
			script.tick();
		}
	}

	private void viewChain() {
		script.run(() -> TestWorld.prepare(client)).waitTicks(TICKS_FOR_CHUNKS).run(() -> {
			chain = TestTethers.chainOnOpenGround(client);
			renderer.show(chain.set);
		});
		viewChain(0, 3, 5.0, 3.0);
		script.run(() -> change(settings -> settings.waves = false)).waitTicks(TICKS_TO_SHOW)
				.screenshot("look-chain-steady-glow").run(() -> change(settings -> settings.waves = true));
		for (TetherStyle style : TetherStyle.values()) {
			use(style);
			script.screenshot(name("chain", style)).waitTicks(TICKS_BETWEEN_PAIR)
					.screenshot(name("chain-later", style));
		}
		viewChain(2, 6, 12.0, 14.0);
		inEveryStyle("chain-from-above");
		script.run(() -> TestWorld.command(client, "time set midnight"));
		viewChain(0, 3, 5.0, 3.0);
		inEveryStyle("chain-night");
		script.run(() -> TestWorld.command(client, "time set noon"));
	}

	/**
	 * Looks from behind one pole of the chain at another.
	 *
	 * @param back blocks behind the pole, away from the pole looked at
	 */
	private void viewChain(int fromPole, int toPole, double back, double up) {
		script.run(() -> {
			int from = chain.poles.getInt(fromPole);
			int to = chain.poles.getInt(toPole);
			double dx = chain.x(to) - chain.x(from);
			double dz = chain.z(to) - chain.z(from);
			double scale = back / Math.sqrt(dx * dx + dz * dz);
			TestWorld.lookFrom(client, chain.x(from) - dx * scale, chain.y(from) + up, chain.z(from) - dz * scale,
					chain.x(to), chain.y(to) + PolePosition.HEAD_HEIGHT, chain.z(to));
		}).waitTicks(TICKS_FOR_TERRAIN);
	}

	private void viewCloseUp() {
		script.run(() -> TestWorld.command(client, "gamemode spectator @s"));
		view(9.0 + 0.6, 1.2, 3.0 + 2.2, 9.0, 0.6, 3.0);
		inEveryStyle("pole");
		view(-1.0, 1.3, 2.0, 0.2, 0.75, 0.0);
		inEveryStyle("anchor");
		// Beside the middle of a link, at the height of a player's eyes.
		view(13.5, 1.62, 0.5 - 3.0, 13.5, 0.6, 0.5);
		inEveryStyle("line-3-blocks");
		view(-14.0, 1.62, 14.0, 4.0, 0.9, 1.0);
		inEveryStyle("anchor-20-blocks");
	}

	private void viewRow() {
		view(-9.0, 3.5, ROW_Z, 60.0, 0.0, ROW_Z);
		script.waitTicks(TICKS_FOR_TERRAIN);
		inEveryStyle("row");
	}

	/** From the side, with the line at rest to compare with, then a pole close up, along the line, and between two anchors. */
	private void viewWiggle() {
		viewWiggleLine(21.0, 1.62, 14.0, 21.0, 0.6);
		script.waitTicks(TICKS_FOR_TERRAIN);
		TetherlineConfig defaults = new TetherlineConfig();
		for (TetherStyle style : TetherStyle.values()) {
			takeWiggleStills("wiggle-side", style, defaults.wiggleHeightCm, defaults.wiggleLength);
		}
		for (float length : new float[] {TetherlineConfig.WIGGLE_LENGTH.min(), 1.0F, 3.0F}) {
			takeWiggleStills("wiggle-side-length-" + length, TetherStyle.GLOW, defaults.wiggleHeightCm, length);
		}
		viewWiggleLine(16.0, 1.4, 3.0, 16.0, 0.8);
		takeWiggleStills("wiggle-pole", TetherStyle.CHAIN, defaults.wiggleHeightCm, defaults.wiggleLength);
		viewWiggleLine(41.0, 1.62, 2.0, 0.0, 0.6);
		takeWiggleStills("wiggle-along", TetherStyle.ROPE, defaults.wiggleHeightCm, defaults.wiggleLength);
		viewWiggleLine(67.0, 1.62, 8.0, 67.0, 0.6);
		takeWiggleStills("wiggle-between-anchors", TetherStyle.GLOW, (int) TetherlineConfig.WIGGLE_HEIGHT_CM.max(),
				defaults.wiggleLength);
		script.run(() -> change(settings -> {
			settings.waveAnimation = WaveAnimation.AUTO;
			settings.wiggleHeightCm = defaults.wiggleHeightCm;
			settings.wiggleLength = defaults.wiggleLength;
		}));
	}

	/** The line at rest, then one round of the wiggle. */
	private void takeWiggleStills(String view, TetherStyle style, int height, float length) {
		script.run(() -> change(settings -> settings.waveAnimation = WaveAnimation.DIMMING));
		use(style);
		script.screenshot(name(view + "-rest", style)).run(() -> change(settings -> {
			settings.waveAnimation = WaveAnimation.WIGGLE;
			settings.wiggleHeightCm = height;
			settings.wiggleLength = length;
		})).waitTicks(TICKS_TO_SHOW);
		for (int still = 1; still <= WIGGLE_STILLS; still++) {
			script.screenshot(name(view + "-" + still, style)).waitTicks(TICKS_BETWEEN_STILLS);
		}
	}

	/** Looks at the wiggle's line; x and z are relative to its anchor. */
	private void viewWiggleLine(double x, double y, double z, double targetX, double targetY) {
		view(x, y, WIGGLE_Z + z, targetX, targetY, WIGGLE_Z);
	}

	private void viewLineToPlayer() {
		script.run(() -> {
			client.gui.hud.toggle();
			TestWorld.command(client, "gamemode creative @s");
		});
		trail.standPastLast(script, 4);
		inEveryStyle("player");
		script.run(() -> {
			client.gui.hud.toggle();
			TestWorld.command(client, "gamemode spectator @s");
		});
	}

	private void viewAtNight() {
		script.run(() -> {
			TestWorld.command(client, "time set midnight");
			// Only the light of the world, to see whether it is followed.
			change(settings -> settings.polesCastLight = false);
		});
		view(20.0, 2.5, -5.0, 23.5, 0.6, 1.5);
		use(TetherStyle.ROPE);
		script.waitTicks(TICKS_FOR_LIGHT).screenshot("look-night-before-torch-rope")
				// The style stays, so nothing but the update of the light can show the torch.
				.run(() -> trail.fill(25, 0, 1, 25, 0, 1, "torch")).waitTicks(TICKS_FOR_LIGHT);
		inEveryStyle("night-torch");
		script.run(() -> {
			trail.fill(25, 0, 1, 25, 0, 1, "air");
			change(settings -> settings.polesCastLight = true);
		}).waitTicks(TICKS_FOR_LIGHT);
		inEveryStyle("night-pole-light");
	}

	private void viewInDarkRoom() {
		script.run(() -> {
			change(settings -> settings.polesCastLight = false);
			TestWorld.command(client, "time set noon");
			trail.fill(ROOM_MIN_X, 0, ROOM_MIN_Z, ROOM_MAX_X, ROOM_HEIGHT, ROOM_MAX_Z, "stone");
			trail.fill(ROOM_MIN_X + 1, 0, ROOM_MIN_Z + 1, ROOM_MAX_X - 1, ROOM_HEIGHT - 1, ROOM_MAX_Z - 1, "air");
			trail.fill(ROOM_MIN_X, 0, 0, ROOM_MIN_X, 2, 2, "air");
		});
		view(50.0, 2.6, 9.0, 41.0, 0.6, 2.5);
		script.waitTicks(TICKS_FOR_LIGHT);
		inEveryStyle("dark-room");
	}

	/** Moves the camera; coordinates are relative to the first pole of the trail. */
	private void view(double x, double y, double z, double targetX, double targetY, double targetZ) {
		script.run(() -> TestWorld.lookFrom(client, trail.x(0) + x, trail.y() + y, trail.z(0) + z,
				trail.x(0) + targetX, trail.y() + targetY, trail.z(0) + targetZ)).waitTicks(TICKS_TO_ARRIVE);
	}

	/** Only into this client's copy of the server's set, which will do for looking at. */
	private void addRow() {
		for (int bottom : new int[] {-1, 0}) {
			trail.fill(STRIP_MIN_X, bottom, ROW_Z - STRIP_HALF_WIDTH, STRIP_MAX_X, bottom == 0 ? STRIP_CLEARANCE : bottom,
					ROW_Z + STRIP_HALF_WIDTH, bottom == 0 ? "air" : "grass_block");
		}
		for (int i = 0; i < ROW_POLES; i++) {
			placeInRow(i * ROW_SPACING, ROW_Z + i % 2, i == 0);
		}
	}

	/** Into this client's copy as well. */
	private void addWiggleLine() {
		for (int bottom : new int[] {-1, 0}) {
			trail.fill(-6, bottom, WIGGLE_Z - 6, 80, bottom == 0 ? STRIP_CLEARANCE : bottom, WIGGLE_Z + 15,
					bottom == 0 ? "air" : "grass_block");
		}
		for (int x : WIGGLE_POLES) {
			placeInRow(x, WIGGLE_Z, x == 0);
		}
		for (int x : WIGGLE_ANCHORS) {
			placeInRow(x, WIGGLE_Z, true);
		}
	}

	/** Links only to the pole before; coordinates are relative to the first pole of the trail. */
	private void placeInRow(int x, int z, boolean anchor) {
		TetherRules oneLink = new TetherRules(config.linkDistance, 1, config.smallestLoop, TetherRules.DEFAULT.minSpacing(),
				TetherRules.DEFAULT.sightTests());
		world.tethers().place(PolePosition.onFloor((int) Math.floor(trail.x(0)) + x, (int) (trail.y() * 16.0),
				(int) Math.floor(trail.z(0)) + z), anchor, oneLink, (ax, ay, az, bx, by, bz) -> true);
	}

	private void inEveryStyle(String view) {
		for (TetherStyle style : TetherStyle.values()) {
			use(style);
			script.screenshot(name(view, style));
		}
	}

	private void use(TetherStyle style) {
		script.run(() -> change(settings -> settings.style = style)).waitTicks(TICKS_TO_SHOW);
	}

	private void change(Consumer<TetherlineConfig> change) {
		change.accept(config);
		config.save();
	}

	private static String name(String view, TetherStyle style) {
		return "look-" + view + "-" + style.name().toLowerCase(Locale.ROOT);
	}
}
