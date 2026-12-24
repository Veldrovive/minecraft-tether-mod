package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.PolePosition;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.render.TetherRenderer;
import com.aidandevelops.tetherline.render.TetherStyle;
import com.aidandevelops.tetherline.render.WaveAnimation;

/**
 * Lays a trail and watches where the ribbon to the player meets it, in pictures and in every tick of a run: beside the
 * trail and past its poles, close up while the line sways, behind a corner, and between two branches. Then quits. Expects
 * the default settings and leaves others.
 */
final class RibbonSelfTest implements ClientTickEvents.EndTick {
	/** Beside the trail's second to fourth pole, relative to its first. */
	private static final int STEPS_START = 11;
	private static final int STEPS_END = 27;
	private static final double STEPS_Z = 6.0;
	private static final double RUN_START = 2.0;
	private static final double RUN_END = 42.0;
	private static final double RUN_Z = 1.0;
	/** Between the second to last pole and the middle of the last line. */
	private static final int PILLAR_X = 41;
	private static final int PILLAR_MIN_Z = 0;
	private static final int PILLAR_MAX_Z = 1;
	private static final int PILLAR_HEIGHT = 4;
	private static final double BEHIND_PILLAR_X = 42.0;
	private static final double BEHIND_PILLAR_Z = -1.0;
	/** The end of a branch from the third pole. */
	private static final int BRANCH_X = 22;
	private static final int BRANCH_Z = -12;
	private static final double CROSSING_X = 23.5;
	private static final double CROSSING_START = -9.0;
	private static final double CROSSING_END = 4.0;
	/** Blocks in a tick. A run is 0.28; inside the sharp bends the end has up to 3 blocks to go, and must not leap them. */
	private static final double FASTEST_END_ALONG_TRAIL = 1.5;
	/** From one branch to the other it has several blocks to go in a quarter of a second. */
	private static final double FASTEST_END_BETWEEN_BRANCHES = 2.5;
	private static final int CLOSE_UPS = 8;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherRenderer renderer;
	private final TetherWorld world;
	private final TestTrail trail;
	private final Script script = new Script();

	private boolean watching;
	private @Nullable Vec3 lastEnd;
	private double farthestMove;
	private int ticksWatched;
	private int ticksAtPole;

	RibbonSelfTest(TetherRenderer renderer, TetherWorld world, TetherActions actions) {
		this.renderer = renderer;
		this.world = world;
		trail = new TestTrail(world, actions);

		trail.lay(script);
		script.run(() -> {
			client.gui.hud.toggle();
			// Not in the air, where a player in creative mode is four times as fast.
			TestWorld.command(client, "gamemode survival @s");
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		for (TetherStyle style : new TetherStyle[] {TetherStyle.ROPE, TetherStyle.GLOW}) {
			use(style, WaveAnimation.AUTO);
			stepAlongTrail(style);
			runAlongTrail(style);
		}
		standBehindCorner();
		crossBetweenBranches();
		standCloseUp(TetherStyle.ROPE);
		standCloseUp(TetherStyle.GLOW);
		script.run(client::stop);
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (!TestWorld.isReady(client)) {
			return;
		}
		if (watching) {
			watch();
		}
		script.tick();
	}

	private void watch() {
		Vec3 end = renderer.playerRibbonEnd();
		if (end != null && lastEnd != null) {
			ticksWatched++;
			farthestMove = Math.max(farthestMove, end.distanceTo(lastEnd));
			ticksAtPole += isAtPole(end) ? 1 : 0;
		}
		lastEnd = end;
	}

	private boolean isAtPole(Vec3 end) {
		int nearest = world.tethers().nearestPoles(end.x, trail.y(), end.z, TetherRules.DEFAULT.linkDistance(), 1).getInt(0);
		PolePosition pole = world.tethers().position(nearest);
		return Math.hypot(end.x - pole.headX(), end.z - pole.headZ()) < 0.01;
	}

	/** Standing still at regular steps, turned halfway away so that the player does not hide the ribbon. */
	private void stepAlongTrail(TetherStyle style) {
		for (int x = STEPS_START; x <= STEPS_END; x += 2) {
			stand(x, STEPS_Z, x + 6.0, 0.0);
			screenshot("ribbon-step-" + x + "-" + name(style));
		}
	}

	/** Across the winding trail, past four of its poles. */
	private void runAlongTrail(TetherStyle style) {
		stand(RUN_START, RUN_Z, RUN_END, RUN_Z);
		run(true, "run past the poles, " + name(style), "ribbon-run-" + name(style), 4, FASTEST_END_ALONG_TRAIL,
				() -> client.player.getX() >= trail.x(0) + RUN_END);
	}

	private void run(boolean sprint, String what, String view, int pictures, double fastest,
			BooleanSupplier done) {
		script.run(() -> {
			client.options.keyUp.setDown(true);
			client.player.setSprinting(sprint);
			watching = true;
			lastEnd = null;
			farthestMove = 0.0;
			ticksWatched = 0;
			ticksAtPole = 0;
		});
		for (int picture = 1; picture <= pictures; picture++) {
			script.waitTicks(TICKS_TO_SHOW * 2);
			screenshot(view + "-" + picture);
		}
		script.waitFor(what + ": arrives", done).run(() -> {
			client.options.keyUp.setDown(false);
			watching = false;
			Tetherline.LOGGER.info("Self-test: {}: in {} ticks the end moved by {} blocks a tick at most and was at a pole in {}",
					what, ticksWatched, String.format(Locale.ROOT, "%.3f", farthestMove), ticksAtPole);
			Script.check(what + ": the end never leaps", ticksWatched > 0 && farthestMove <= fastest);
			Script.check(what + ": the end slides along the lines", ticksAtPole * 2 < ticksWatched);
		}).waitTicks(TICKS_TO_SHOW);
	}

	private void standBehindCorner() {
		use(TetherStyle.ROPE, WaveAnimation.AUTO);
		script.run(() -> fillPillar("stone_bricks"));
		stand(BEHIND_PILLAR_X, BEHIND_PILLAR_Z, 38.0, 1.0);
		script.run(() -> checkAtPole("behind a corner the ribbon goes to the pole", true));
		screenshot("ribbon-corner");
		script.run(() -> fillPillar("air")).waitTicks(TICKS_TO_ARRIVE)
				.run(() -> checkAtPole("without the corner it goes to the line", false));
		screenshot("ribbon-corner-gone");
	}

	private void fillPillar(String block) {
		trail.fill(PILLAR_X, 0, PILLAR_MIN_Z, PILLAR_X, PILLAR_HEIGHT - 1, PILLAR_MAX_Z, block);
	}

	private void checkAtPole(String what, boolean expected) {
		Vec3 end = renderer.playerRibbonEnd();
		Script.check(what, end != null && isAtPole(end) == expected);
	}

	/** The branch is only in this client's copy of the set, which will do for looking at. */
	private void crossBetweenBranches() {
		script.run(() -> {
			TetherRules oneLink = new TetherRules(config.linkDistance, 1, config.smallestLoop, TetherRules.DEFAULT.minSpacing(),
					TetherRules.DEFAULT.sightTests());
			world.tethers().place(PolePosition.onFloor((int) Math.floor(trail.x(0)) + BRANCH_X, (int) (trail.y() * 16.0),
					(int) Math.floor(trail.z(0)) + BRANCH_Z), false, oneLink, (ax, ay, az, bx, by, bz) -> true);
			Script.check("the branch leaves the third pole", hasLink(trail.id(2), world.tethers().nextId() - 1));
		});
		for (double z = -7.0; z <= 2.0; z += 1.5) {
			stand(CROSSING_X, z, 18.0, -2.0);
			screenshot("ribbon-branch-" + z);
		}
		stand(CROSSING_X, CROSSING_START, CROSSING_X, CROSSING_END);
		run(false, "walk from one branch to the other", "ribbon-branch-walk", 2, FASTEST_END_BETWEEN_BRANCHES,
				() -> client.player.getZ() >= trail.z(0) + CROSSING_END);
	}

	private boolean hasLink(int pole, int other) {
		boolean[] found = {false};
		TetherSet set = world.tethers();
		set.forEachNeighbour(pole, neighbour -> found[0] |= neighbour == other);
		return found[0];
	}

	/** Through the player's own eyes, over one round of the wiggle at its highest. */
	private void standCloseUp(TetherStyle style) {
		use(style, WaveAnimation.BOTH);
		script.run(() -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			change(settings -> settings.wiggleHeightCm = (int) TetherlineConfig.WIGGLE_HEIGHT_CM.max());
		});
		script.run(() -> TestWorld.lookFrom(client, trail.x(0) + 21.0, trail.y(), trail.z(0) + 3.5, trail.x(0) + 22.5,
				trail.y() + 0.8, trail.z(0) + 1.0)).waitTicks(TICKS_TO_ARRIVE);
		for (int picture = 1; picture <= CLOSE_UPS; picture++) {
			screenshot("ribbon-close-" + picture + "-" + name(style));
			script.waitTicks(TICKS_TO_SHOW);
		}
	}

	private void use(TetherStyle style, WaveAnimation animation) {
		script.run(() -> change(settings -> {
			settings.style = style;
			settings.waveAnimation = animation;
		})).waitTicks(TICKS_TO_SHOW);
	}

	private void change(Consumer<TetherlineConfig> change) {
		change.accept(config);
		config.save();
	}

	/** Goes to a place and looks at another, both on the ground and relative to the trail's first pole. */
	private void stand(double x, double z, double targetX, double targetZ) {
		script.run(() -> TestWorld.lookFrom(client, trail.x(0) + x, trail.y(), trail.z(0) + z, trail.x(0) + targetX,
				trail.y() + 0.9, trail.z(0) + targetZ)).waitTicks(TICKS_TO_ARRIVE);
	}

	private void screenshot(String name) {
		script.run(() -> {
			Vec3 end = renderer.playerRibbonEnd();
			Tetherline.LOGGER.info("Self-test: {}: player at {}, end at {}", name, relative(client.player.position()),
					end == null ? "none" : relative(end));
		}).screenshot(name);
	}

	/** Relative to the trail's first pole. */
	private String relative(Vec3 place) {
		return String.format(Locale.ROOT, "%.2f %.2f %.2f", place.x - trail.x(0), place.y - trail.y(), place.z - trail.z(0));
	}

	private static String name(TetherStyle style) {
		return style.name().toLowerCase(Locale.ROOT);
	}
}
