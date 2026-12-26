package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_FOR_CHUNKS;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_SHOW;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.render.TetherRenderer;
import com.aidandevelops.tethercrumbs.render.TetherStyle;
import com.aidandevelops.tethercrumbs.render.WaveAnimation;

/**
 * Takes screenshots of the same places in every style and quits: a chain of poles on open ground, then a level field
 * with poles close up, by night with and without a torch, in a dark room, in a long row, the wiggle, and the line to the
 * player.
 */
final class LookSelfTest extends TrailSelfTest {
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
	/** At which one round takes 5.6 seconds. */
	private static final float STILLS_WAVE_SPEED = 3.0F;

	private final TetherRenderer renderer;
	private TestTethers chain;

	LookSelfTest(TetherRenderer renderer, TetherWorld world, TetherActions actions) {
		super(world, actions);
		this.renderer = renderer;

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
			script.screenshot("look-chain-" + nameOf(style)).waitTicks(TICKS_BETWEEN_PAIR)
					.screenshot("look-chain-later-" + nameOf(style));
		}
		viewChain(2, 6, 12.0, 14.0);
		inEveryStyle("look-chain-from-above");
		script.run(() -> TestWorld.command(client, "time set midnight"));
		viewChain(0, 3, 5.0, 3.0);
		inEveryStyle("look-chain-night");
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
		look(10.1, 1.2, 5.7, 9.5, 0.6, 3.5);
		inEveryStyle("look-pole");
		look(-0.5, 1.3, 2.5, 0.7, 0.75, 0.5);
		inEveryStyle("look-anchor");
		// Beside the middle of a link, from somewhat above it.
		look(14.0, 1.62, -2.0, 14.0, 0.6, 1.0);
		inEveryStyle("look-line-3-blocks");
		look(-13.5, 1.62, 14.5, 4.5, 0.9, 1.5);
		inEveryStyle("look-anchor-20-blocks");
	}

	private void viewRow() {
		look(-8.5, 3.5, ROW_Z + 0.5, 60.5, 0.0, ROW_Z + 0.5);
		script.waitTicks(TICKS_FOR_TERRAIN);
		inEveryStyle("look-row");
	}

	/** From the side, with the line at rest to compare with, then a pole close up, along the line, and between two anchors. */
	private void viewWiggle() {
		viewWiggleLine(21.0, 1.62, 14.0, 21.0, 0.6);
		script.waitTicks(TICKS_FOR_TERRAIN);
		TetherCrumbsConfig defaults = new TetherCrumbsConfig();
		for (TetherStyle style : TetherStyle.values()) {
			takeWiggleStills("look-wiggle-side", style, defaults.wiggleHeightCm, defaults.wiggleLength);
		}
		for (float length : new float[] {TetherCrumbsConfig.WIGGLE_LENGTH.min(), 1.0F, 3.0F}) {
			takeWiggleStills("look-wiggle-side-length-" + length, TetherStyle.GLOW, defaults.wiggleHeightCm, length);
		}
		viewWiggleLine(16.0, 1.4, 3.0, 16.0, 0.8);
		takeWiggleStills("look-wiggle-pole", TetherStyle.CHAIN, defaults.wiggleHeightCm, defaults.wiggleLength);
		viewWiggleLine(41.0, 1.62, 2.0, 0.0, 0.6);
		takeWiggleStills("look-wiggle-along", TetherStyle.ROPE, defaults.wiggleHeightCm, defaults.wiggleLength);
		viewWiggleLine(67.0, 1.62, 8.0, 67.0, 0.6);
		takeWiggleStills("look-wiggle-between-anchors", TetherStyle.GLOW,
				(int) TetherCrumbsConfig.WIGGLE_HEIGHT_CM.max(), defaults.wiggleLength);
		script.run(() -> change(settings -> {
			settings.waveAnimation = WaveAnimation.AUTO;
			settings.waveSpeed = defaults.waveSpeed;
			settings.wiggleHeightCm = defaults.wiggleHeightCm;
			settings.wiggleLength = defaults.wiggleLength;
		}));
	}

	/** The line at rest, then one round of the wiggle. */
	private void takeWiggleStills(String view, TetherStyle style, int height, float length) {
		script.run(() -> change(settings -> settings.waveAnimation = WaveAnimation.DIMMING));
		use(style);
		script.screenshot(view + "-rest-" + nameOf(style)).run(() -> change(settings -> {
			settings.waveAnimation = WaveAnimation.WIGGLE;
			settings.waveSpeed = STILLS_WAVE_SPEED;
			settings.wiggleHeightCm = height;
			settings.wiggleLength = length;
		})).waitTicks(TICKS_TO_SHOW);
		for (int still = 1; still <= WIGGLE_STILLS; still++) {
			script.screenshot(view + "-" + still + "-" + nameOf(style)).waitTicks(TICKS_BETWEEN_STILLS);
		}
	}

	/** Looks at the wiggle's line; x and z are relative to its anchor. */
	private void viewWiggleLine(double x, double y, double z, double targetX, double targetY) {
		look(x + 0.5, y, WIGGLE_Z + 0.5 + z, targetX + 0.5, targetY, WIGGLE_Z + 0.5);
	}

	private void viewLineToPlayer() {
		stopViewing();
		trail.standPastLast(script, 4);
		inEveryStyle("look-player");
		startViewing();
	}

	private void viewAtNight() {
		script.run(() -> {
			TestWorld.command(client, "time set midnight");
			// Only the light of the world, to see whether it is followed.
			change(settings -> settings.polesCastLight = false);
		});
		look(20.5, 2.5, -4.5, 24.0, 0.6, 2.0);
		use(TetherStyle.ROPE);
		script.waitTicks(TICKS_FOR_LIGHT).screenshot("look-night-before-torch-rope")
				// The style stays, so nothing but the update of the light can show the torch.
				.run(() -> trail.fill(25, 0, 1, 25, 0, 1, "torch")).waitTicks(TICKS_FOR_LIGHT);
		inEveryStyle("look-night-torch");
		script.run(() -> {
			trail.fill(25, 0, 1, 25, 0, 1, "air");
			change(settings -> settings.polesCastLight = true);
		}).waitTicks(TICKS_FOR_LIGHT);
		inEveryStyle("look-night-pole-light");
	}

	private void viewInDarkRoom() {
		script.run(() -> {
			change(settings -> settings.polesCastLight = false);
			TestWorld.command(client, "time set noon");
			trail.fill(ROOM_MIN_X, 0, ROOM_MIN_Z, ROOM_MAX_X, ROOM_HEIGHT, ROOM_MAX_Z, "stone");
			trail.fill(ROOM_MIN_X + 1, 0, ROOM_MIN_Z + 1, ROOM_MAX_X - 1, ROOM_HEIGHT - 1, ROOM_MAX_Z - 1, "air");
			trail.fill(ROOM_MIN_X, 0, 0, ROOM_MIN_X, 2, 2, "air");
		});
		look(50.5, 2.6, 9.5, 41.5, 0.6, 3.0);
		script.waitTicks(TICKS_FOR_LIGHT);
		inEveryStyle("look-dark-room");
	}

	/** Only into this client's copy of the server's set, which will do for looking at. */
	private void addRow() {
		for (int bottom : new int[] {-1, 0}) {
			trail.fill(STRIP_MIN_X, bottom, ROW_Z - STRIP_HALF_WIDTH, STRIP_MAX_X, bottom == 0 ? STRIP_CLEARANCE : bottom,
					ROW_Z + STRIP_HALF_WIDTH, bottom == 0 ? "air" : "grass_block");
		}
		for (int i = 0; i < ROW_POLES; i++) {
			addToOwnCopy(i * ROW_SPACING, ROW_Z + i % 2, i == 0);
		}
	}

	/** Into this client's copy as well. */
	private void addWiggleLine() {
		for (int bottom : new int[] {-1, 0}) {
			trail.fill(-6, bottom, WIGGLE_Z - 6, 80, bottom == 0 ? STRIP_CLEARANCE : bottom, WIGGLE_Z + 15,
					bottom == 0 ? "air" : "grass_block");
		}
		for (int x : WIGGLE_POLES) {
			addToOwnCopy(x, WIGGLE_Z, x == 0);
		}
		for (int x : WIGGLE_ANCHORS) {
			addToOwnCopy(x, WIGGLE_Z, true);
		}
	}
}
