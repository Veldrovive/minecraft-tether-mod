package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.LAST;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_FOR_CHUNKS;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Locale;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.client.LookedAtPole;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.PoleHint;
import com.aidandevelops.tetherline.client.SpoolGauge;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.ConnectionProbe;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * Plays the mod: lays a trail, walks out of range, goes behind a wall, switches and removes poles, clicks them, places an
 * anchor from the inventory, uses the command and changes dimension, all through the code the keys and the chat use. Takes screenshots, checks the model on the way,
 * writes down what it left behind for {@link PlayVerifySelfTest} and quits.
 */
final class PlaySelfTest implements ClientTickEvents.EndTick {
	private static final int TICKS_UNTIL_SPOOL_HIDES = 60;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	private final TetherActions actions;
	private final PlayerConnection connection;
	private final TestTrail trail;
	private final Script script = new Script();

	private int polesBefore;
	private int linksBefore;
	private String dumpBefore;

	PlaySelfTest(TetherWorld world, TetherActions actions, PlayerConnection connection, LookedAtPole lookedAt,
			PoleHint hint) {
		this.world = world;
		this.actions = actions;
		this.connection = connection;

		trail = new TestTrail(world, actions);
		trail.lay(script);
		lookAtTrail();
		walkAway();
		goBehindWall();
		switchAnchor();
		removePole();
		new InteractionSteps(script, trail, world, connection, lookedAt, hint).add();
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

	private void lookAtTrail() {
		script.run(() -> {
			log("trail laid");
			actions.placeOrRemoveTether(client.player);
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			Script.check("a second pole in the same place is refused", set().poleCount() == TestTrail.POLE_COUNT);
			Script.check("and the player is told why",
					TestWorld.messageAboveHotbar(client).equals("There is already a tether here"));
		}).screenshot("play-01-refused").run(() -> {
			TestWorld.command(client, "gamemode spectator @s");
			TestWorld.lookFrom(client, trail.x(LAST) + 8.0, trail.y() + 9.0, trail.z(LAST) + 6.0,
					trail.x(LAST - 2), trail.y(), trail.z(LAST - 2));
		}).waitTicks(TICKS_TO_ARRIVE).screenshot("play-02-trail-from-above")
				.run(() -> TestWorld.command(client, "gamemode creative @s"));
	}

	private void walkAway() {
		trail.standPastLast(script, 1);
		script.run(() -> checkLine("next to the pole", 1.0)).screenshot("play-03-spool-full");
		atEveryGuiScale("full");
		trail.standPastLast(script, 4);
		script.run(() -> checkLine("four blocks away", 4.0)).screenshot("play-03-four-blocks");
		trail.standPastLast(script, 8);
		script.run(() -> checkLine("half way", 8.0)).screenshot("play-04-spool-half");
		atEveryGuiScale("half");
		script.run(() -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			// Turned halfway away from the pole, so that the player does not hide the ribbon.
			TestWorld.lookFrom(client, trail.x(LAST) + 6.0, trail.y(), trail.z(LAST), trail.x(LAST),
					trail.y() + 0.5, trail.z(LAST) + 8.0);
		}).waitTicks(TICKS_TO_ARRIVE).screenshot("play-06-ribbon-to-player")
				.run(() -> client.options.setCameraType(CameraType.FIRST_PERSON));
		trail.standPastLast(script, 14);
		script.run(() -> checkLine("near the end of the line", 14.0)).screenshot("play-07-spool-near-end");
		atEveryGuiScale("near-end");
		trail.standPastLast(script, 20);
		script.run(() -> {
			log("out of range");
			Script.check("nothing is in range", state() == ConnectionProbe.State.NONE);
			Script.check("the line snapped", spoolState() == SpoolGauge.State.SNAPPED);
		}).screenshot("play-08-spool-snapped").waitTicks(TICKS_UNTIL_SPOOL_HIDES).run(() -> {
			Script.check("the spool is gone again", spoolState() == SpoolGauge.State.HIDDEN);
		}).screenshot("play-09-spool-hidden");
	}

	/** The spool must be crisp and readable at each. Goes back to the automatic scale. */
	private void atEveryGuiScale(String spool) {
		for (int guiScale = 1; guiScale <= 4; guiScale++) {
			int scale = guiScale;
			script.run(() -> client.options.guiScale().set(scale)).waitTicks(TICKS_TO_SHOW)
					.screenshot("play-05-spool-" + spool + "-gui-scale-" + scale);
		}
		script.run(() -> client.options.guiScale().set(0)).waitTicks(TICKS_TO_SHOW);
	}

	private void goBehindWall() {
		trail.standBehindWall(script);
		script.run(() -> {
			log("behind the wall");
			Script.check("the wall blocks the connection", state() == ConnectionProbe.State.BLOCKED);
			Script.check("the spool shows it", spoolState() == SpoolGauge.State.BLOCKED);
		}).screenshot("play-10-spool-blocked");
		atEveryGuiScale("blocked");
		script.run(() -> {
			remember();
			actions.placeOrRemoveTether(client.player);
			Script.check("nothing changes before the server has answered", set().poleCount() == polesBefore);
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			log("placed behind the wall");
			Script.check("a pole placed behind the wall links to nothing",
					set().poleCount() == polesBefore + 1 && set().linkCount() == linksBefore);
			trail.removePoleAtFeet();
			trail.removeWall();
		});
	}

	private void switchAnchor() {
		trail.standPastLast(script, 3);
		script.run(() -> {
			remember();
			actions.placeOrSwitchAnchor(client.player);
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			log("last pole made an anchor");
			Script.check("looking at a pole switches it instead of placing one", set().poleCount() == polesBefore);
			Script.check("it is an anchor", set().isAnchor(trail.id(LAST)) && set().distance(trail.id(LAST)) == 0.0);
		}).screenshot("play-11-switched-to-anchor").run(() -> actions.placeOrSwitchAnchor(client.player))
				.waitFor("it is a pole again", () -> !set().isAnchor(trail.id(LAST))).waitFor("distances are recomputed", () -> !set().distancesStale()).run(() -> {
			log("switched back");
			Script.check("distances are what they were", TetherDump.of(set()).equals(dumpBefore));
		});
	}

	private void removePole() {
		script.run(() -> TestWorld.lookFrom(client, trail.x(LAST - 2) + 2.0, trail.y(), trail.z(LAST - 2),
				trail.x(LAST - 2), trail.y() + 0.5, trail.z(LAST - 2))).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			remember();
			actions.placeOrRemoveTether(client.player);
		}).waitFor("the pole looked at is gone", () -> !set().contains(trail.id(LAST - 2))).run(() -> {
			log("removed the pole looked at");
			Script.check("only that one, with its links",
					set().poleCount() == polesBefore - 1 && set().linkCount() < linksBefore);
		}).waitFor("distances are recomputed after the removal", () -> !set().distancesStale()).run(() -> {
			log("distances recomputed");
			Script.check("what lay beyond it no longer reaches the anchor, the rest does",
					set().distance(trail.id(LAST)) == TetherSet.UNREACHABLE
							&& set().distance(trail.id(LAST - 3)) < TetherSet.UNREACHABLE);
			TestWorld.lookFrom(client, trail.x(LAST - 2), trail.y(), trail.z(LAST - 2) + 9.0,
					trail.x(LAST - 2), trail.y() + 1.0, trail.z(LAST - 2));
		}).waitTicks(TICKS_TO_ARRIVE).screenshot("play-12-pole-removed");
	}

	private void useCommand() {
		trail.standPastLast(script, 20);
		script.run(() -> {
			actions.placeOrRemoveTether(client.player);
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			remember();
			client.player.connection.sendCommand("tetherline clear 3");
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			Script.check("the command removes what is in the radius", set().poleCount() == polesBefore - 1);
			log("used the command");
		}).screenshot("play-13-command");
	}

	private void changeDimension() {
		script.run(this::remember);
		trail.visitNether(script, () -> log("in the nether"));
		script.waitFor("the overworld's tethers come back", () -> client.level.dimension() == Level.OVERWORLD
				&& world.tethers() != null && TetherDump.of(set()).equals(dumpBefore)).waitTicks(TICKS_FOR_CHUNKS)
				.run(() -> log("back in the overworld"));
	}

	/** Quits as soon as a change is there, so that only the save on leaving can have kept it. */
	private void leaveUnsaved() {
		script.run(() -> {
			remember();
			actions.placeOrSwitchAnchor(client.player);
		}).waitFor("a last anchor stands", () -> set().poleCount() == polesBefore + 1).run(() -> {
			log("quitting");
			try {
				Files.writeString(client.gameDirectory.toPath().resolve(TetherDump.FILE), TetherDump.of(set()));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			client.stop();
		});
	}

	private void checkLine(String where, double distance) {
		log(where);
		ConnectionProbe probe = connection.probe();
		Script.check("connected to the last pole " + where, probe.state() == ConnectionProbe.State.CONNECTED
				&& probe.poleId() == trail.id(LAST) && Math.abs(probe.distance() - distance) < 0.1);
	}

	private void remember() {
		polesBefore = set().poleCount();
		linksBefore = set().linkCount();
		dumpBefore = TetherDump.of(set());
	}

	private void log(String moment) {
		ConnectionProbe probe = connection.probe();
		Tetherline.LOGGER.info(String.format(Locale.ROOT, "Self-test: %s: %d poles, %d links, %s, spool %s with "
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
}
