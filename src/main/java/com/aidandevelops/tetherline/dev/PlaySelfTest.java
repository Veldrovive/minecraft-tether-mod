package com.aidandevelops.tetherline.dev;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Locale;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.SpoolGauge;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.ConnectionProbe;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * Plays the mod: lays a trail, walks out of range, goes behind a wall, switches and removes poles, uses the command and
 * changes dimension, all through the code the keys and the chat use. Takes screenshots, checks the model on the way,
 * writes down what it left behind for {@link PlayVerifySelfTest} and quits.
 */
final class PlaySelfTest implements ClientTickEvents.EndTick {
	private static final int TICKS_FOR_CHUNKS = 300;
	/** For a teleport to reach the client, the player to settle and the next connection check. */
	private static final int TICKS_TO_ARRIVE = 25;
	/** For an action to show: a check, a mesh, a recomputation. */
	private static final int TICKS_TO_SHOW = 10;
	private static final int TICKS_UNTIL_SPOOL_HIDES = 60;

	/** Where the poles go on a level field, relative to its origin: each in reach of the next only, winding along x. */
	private static final int[][] TRAIL = {{0, 0}, {9, 3}, {18, -2}, {27, 4}, {36, 0}, {45, 5}};
	private static final int LAST = TRAIL.length - 1;
	/** The field, relative to its origin. It goes on past the last pole for walking out of range. */
	private static final int MIN_X = -10;
	private static final int MAX_X = 75;
	private static final int MIN_Z = -14;
	private static final int MAX_Z = 18;
	private static final int CLEARANCE = 22;
	/** As many layers of the field as the game fills in one command. */
	private static final int LAYERS_PER_FILL = 11;
	/** Blocks from the last pole. */
	private static final int WALL_AT = 5;
	private static final int WALL_HEIGHT = 5;
	private static final int BEHIND_WALL = 8;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	private final TetherActions actions;
	private final PlayerConnection connection;
	private final Script script = new Script();

	private int originX;
	private int originY;
	private int originZ;
	/** Ids of the poles of the trail. */
	private final int[] trail = new int[TRAIL.length];
	private int polesBefore;
	private int linksBefore;
	private String dumpBefore;

	PlaySelfTest(TetherWorld world, TetherActions actions, PlayerConnection connection) {
		this.world = world;
		this.actions = actions;
		this.connection = connection;

		script.run(() -> {
			TestWorld.fixConditions(client);
			TestWorld.command(client, "gamemode creative @a");
		}).waitTicks(TICKS_FOR_CHUNKS).run(this::levelField).waitTicks(TICKS_TO_ARRIVE);
		layTrail();
		walkAway();
		goBehindWall();
		switchAnchor();
		removePole();
		useCommand();
		changeDimension();
		leaveUnsaved();
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (TestWorld.isReady(client)) {
			script.tick();
		}
	}

	private void levelField() {
		Script.check("starts without tethers", world.tethers() != null && set().poleCount() == 0);
		originX = client.player.blockPosition().getX();
		originZ = client.player.blockPosition().getZ();
		originY = (int) TestWorld.groundY(client.level, originX, originZ, client.player.getY());
		for (int bottom = 0; bottom < CLEARANCE; bottom += LAYERS_PER_FILL) {
			fill(MIN_X, bottom, MIN_Z, MAX_X, bottom + LAYERS_PER_FILL - 1, MAX_Z, "air");
		}
		fill(MIN_X, -1, MIN_Z, MAX_X, -1, MAX_Z, "grass_block");
	}

	private void layTrail() {
		for (int i = 0; i < TRAIL.length; i++) {
			int pole = i;
			script.run(() -> {
				// Back along the trail, over the heads of the poles so as not to look at one.
				TestWorld.lookFrom(client, x(pole), originY, z(pole), x(pole) - 9.0, originY + 1.6, z(pole));
			}).waitTicks(TICKS_TO_ARRIVE).run(() -> {
				if (pole == 0) {
					actions.placeOrSwitchAnchor(client.player);
				} else {
					actions.placeTether(client.player);
				}
				trail[pole] = set().nearestPoles(x(pole), originY, z(pole), 1.0, 1).getInt(0);
				log("placed pole " + pole);
			});
		}
		script.waitTicks(TICKS_TO_SHOW).run(() -> {
			log("trail laid");
			Script.check("a pole for every placement", set().poleCount() == TRAIL.length);
			Script.check("the trail is linked", set().linkCount() == LAST);
			Script.check("the anchor is an anchor", set().isAnchor(trail[0]) && set().distance(trail[0]) == 0.0);
			Script.check("the whole trail reaches it", set().distance(trail[LAST]) < TetherSet.UNREACHABLE);
			actions.placeTether(client.player);
			Script.check("a second pole in the same place is refused", set().poleCount() == TRAIL.length);
		}).waitTicks(TICKS_TO_SHOW).screenshot("play-01-refused").run(() -> {
			TestWorld.command(client, "gamemode spectator @a");
			TestWorld.lookFrom(client, x(LAST) + 8.0, originY + 9.0, z(LAST) + 6.0, x(LAST - 2), originY, z(LAST - 2));
		}).waitTicks(TICKS_TO_ARRIVE).screenshot("play-02-trail-from-above")
				.run(() -> TestWorld.command(client, "gamemode creative @a"));
	}

	private void walkAway() {
		standPastLast(1);
		script.run(() -> checkLine("next to the pole", 1.0)).screenshot("play-03-spool-full");
		standPastLast(4);
		script.run(() -> checkLine("four blocks away", 4.0)).screenshot("play-03-four-blocks");
		standPastLast(8);
		script.run(() -> checkLine("half way", 8.0)).screenshot("play-04-spool-half");
		for (int guiScale = 1; guiScale <= 4; guiScale++) {
			int scale = guiScale;
			script.run(() -> client.options.guiScale().set(scale)).waitTicks(TICKS_TO_SHOW)
					.screenshot("play-05-gui-scale-" + scale);
		}
		script.run(() -> {
			client.options.guiScale().set(0);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			// Turned halfway away from the pole, so that the player does not hide the ribbon.
			TestWorld.lookFrom(client, x(LAST) + 6.0, originY, z(LAST), x(LAST), originY + 0.5, z(LAST) + 8.0);
		}).waitTicks(TICKS_TO_ARRIVE).screenshot("play-06-ribbon-to-player")
				.run(() -> client.options.setCameraType(CameraType.FIRST_PERSON));
		standPastLast(14);
		script.run(() -> checkLine("near the end of the line", 14.0)).screenshot("play-07-spool-near-end");
		standPastLast(20);
		script.run(() -> {
			log("out of range");
			Script.check("nothing is in range", state() == ConnectionProbe.State.NONE);
			Script.check("the line snapped", spoolState() == SpoolGauge.State.SNAPPED);
		}).screenshot("play-08-spool-snapped").waitTicks(TICKS_UNTIL_SPOOL_HIDES).run(() -> {
			Script.check("the spool is gone again", spoolState() == SpoolGauge.State.HIDDEN);
		}).screenshot("play-09-spool-hidden");
	}

	private void goBehindWall() {
		script.run(() -> buildWall("stone_bricks"));
		standPastLast(BEHIND_WALL);
		script.run(() -> {
			log("behind the wall");
			Script.check("the wall blocks the connection", state() == ConnectionProbe.State.BLOCKED);
			Script.check("the spool shows it", spoolState() == SpoolGauge.State.BLOCKED);
		}).screenshot("play-10-spool-blocked").run(() -> {
			remember();
			actions.placeTether(client.player);
			log("placed behind the wall");
			Script.check("a pole placed behind the wall links to nothing",
					set().poleCount() == polesBefore + 1 && set().linkCount() == linksBefore);
			actions.remove(client.player);
			Script.check("the nearest pole is removed without looking at it", set().poleCount() == polesBefore);
			actions.remove(client.player);
			Script.check("with none near, nothing is removed", set().poleCount() == polesBefore);
			buildWall("air");
		});
	}

	private void switchAnchor() {
		standPastLast(3);
		script.run(() -> {
			remember();
			actions.placeOrSwitchAnchor(client.player);
			log("last pole made an anchor");
			Script.check("looking at a pole switches it instead of placing one", set().poleCount() == polesBefore);
			Script.check("it is an anchor", set().isAnchor(trail[LAST]) && set().distance(trail[LAST]) == 0.0);
		}).waitTicks(TICKS_TO_SHOW).screenshot("play-11-switched-to-anchor").run(() -> {
			actions.placeOrSwitchAnchor(client.player);
			Script.check("it is a pole again", !set().isAnchor(trail[LAST]));
		}).waitFor("distances are recomputed", () -> !set().distancesStale()).run(() -> {
			log("switched back");
			Script.check("distances are what they were", TetherDump.of(set()).equals(dumpBefore));
		});
	}

	private void removePole() {
		script.run(() -> TestWorld.lookFrom(client, x(LAST - 2) + 2.0, originY, z(LAST - 2), x(LAST - 2),
				originY + 0.5, z(LAST - 2))).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			remember();
			actions.remove(client.player);
			log("removed the pole looked at");
			Script.check("the pole looked at is gone", !set().contains(trail[LAST - 2]));
			Script.check("only that one, with its links",
					set().poleCount() == polesBefore - 1 && set().linkCount() < linksBefore);
		}).waitFor("distances are recomputed after the removal", () -> !set().distancesStale()).run(() -> {
			log("distances recomputed");
			Script.check("what lay beyond it no longer reaches the anchor, the rest does",
					set().distance(trail[LAST]) == TetherSet.UNREACHABLE
							&& set().distance(trail[LAST - 3]) < TetherSet.UNREACHABLE);
			TestWorld.lookFrom(client, x(LAST - 2), originY, z(LAST - 2) + 9.0, x(LAST - 2), originY + 1.0,
					z(LAST - 2));
		}).waitTicks(TICKS_TO_ARRIVE).screenshot("play-12-pole-removed");
	}

	private void useCommand() {
		standPastLast(20);
		script.run(() -> {
			actions.placeTether(client.player);
			remember();
			client.player.connection.sendCommand("tetherline clear 3");
			Script.check("the command first asks for confirmation", set().poleCount() == polesBefore);
			client.player.connection.sendCommand("tetherline clear 3");
			Script.check("and then removes what is in the radius", set().poleCount() == polesBefore - 1);
			log("used the command");
		}).waitTicks(TICKS_TO_SHOW).screenshot("play-13-command");
	}

	private void changeDimension() {
		script.run(() -> {
			remember();
			TestWorld.command(client, "execute in minecraft:the_nether run tp @a 0.5 100 0.5");
		}).waitFor("the nether has its own, empty set", () -> client.level.dimension() == Level.NETHER
				&& world.tethers() != null && set().poleCount() == 0).run(() -> {
			TestWorld.command(client, "execute in minecraft:overworld run tp @a %.2f %.2f %.2f"
					.formatted(x(LAST) + BEHIND_WALL, (double) originY, z(LAST)));
		}).waitFor("the overworld's tethers come back", () -> client.level.dimension() == Level.OVERWORLD
				&& world.tethers() != null && TetherDump.of(set()).equals(dumpBefore)).waitTicks(TICKS_FOR_CHUNKS)
				.run(() -> log("back in the overworld"));
	}

	/** Changes something and quits in the same tick, so that only the save on leaving can have kept it. */
	private void leaveUnsaved() {
		script.run(() -> {
			actions.placeOrSwitchAnchor(client.player);
			log("placed a last anchor, quitting");
			try {
				Files.writeString(client.gameDirectory.toPath().resolve(TetherDump.FILE), TetherDump.of(set()));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			client.stop();
		});
	}

	/** Goes some blocks past the last pole and looks back at it. */
	private void standPastLast(int distance) {
		script.run(() -> TestWorld.lookFrom(client, x(LAST) + distance, originY, z(LAST), x(LAST), originY + 0.9, z(LAST)))
				.waitTicks(TICKS_TO_ARRIVE);
	}

	private void buildWall(String block) {
		int x = TRAIL[LAST][0] + WALL_AT;
		fill(x, 0, MIN_Z, x, WALL_HEIGHT - 1, MAX_Z, block);
	}

	/** Fills a box given relative to the field's origin. */
	private void fill(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, String block) {
		TestWorld.command(client, "fill %d %d %d %d %d %d %s".formatted(originX + minX, originY + minY, originZ + minZ,
				originX + maxX, originY + maxY, originZ + maxZ, block));
	}

	private void checkLine(String where, double distance) {
		log(where);
		ConnectionProbe probe = connection.probe();
		Script.check("connected to the last pole " + where, probe.state() == ConnectionProbe.State.CONNECTED
				&& probe.poleId() == trail[LAST] && Math.abs(probe.distance() - distance) < 0.1);
	}

	private void remember() {
		polesBefore = set().poleCount();
		linksBefore = set().linkCount();
		dumpBefore = TetherDump.of(set());
	}

	private void log(String moment) {
		ConnectionProbe probe = connection.probe();
		TetherlineClient.LOGGER.info(String.format(Locale.ROOT, "Self-test: %s: %d poles, %d links, %s, spool %s with "
				+ "%.2f of the line left%n%s", moment, set().poleCount(), set().linkCount(), probe, spoolState(),
				connection.spool().lineLeft(), TetherDump.of(set())));
	}

	private TetherSet set() {
		return world.tethers();
	}

	private ConnectionProbe.State state() {
		return connection.probe().state();
	}

	private SpoolGauge.State spoolState() {
		return connection.spool().state(Util.getMillis());
	}

	private double x(int pole) {
		return originX + TRAIL[pole][0] + 0.5;
	}

	private double z(int pole) {
		return originZ + TRAIL[pole][1] + 0.5;
	}
}
