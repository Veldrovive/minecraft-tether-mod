package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.LAST;
import static com.aidandevelops.tetherline.dev.TestTrail.POLE_COUNT;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_FOR_CHUNKS;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.PolePosition;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.core.TetherSnapshot;
import com.aidandevelops.tetherline.io.TetherFiles;
import com.aidandevelops.tetherline.network.TetherPayloads;

/**
 * Plays the mod alone on a dedicated test server that has it, as an operator, and quits: uploads the tethers that
 * {@link ServerWithoutModSelfTest} left in this game folder, lays a trail, changes it, is refused by a rule, looks at the
 * locked settings, visits the Nether, leaves and joins again, lives through a restart of the server, and at last uploads so many tethers that they
 * need several of the game's packets. Says in the log when something has to be done on the server.
 */
final class ServerSelfTest implements ClientTickEvents.EndTick {
	private static final String OVERWORLD = "minecraft:overworld";
	/** Together more than a megabyte, the most that one packet to a client can hold. */
	private static final int LARGE_UPLOADS = 14;
	/** Farther apart than links reach in any direction but along x. */
	private static final int LARGE_ROW_SPACING = 20;
	private static final int LARGE_ROW_LENGTH = 1_000;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	private final TetherActions actions;
	private final TestTrail trail;
	private final TestServer server;
	private final Script script = new Script();
	private TetherSnapshot own;
	private String dumpBefore;

	ServerSelfTest(TetherWorld world, TetherActions actions) {
		this.world = world;
		this.actions = actions;
		trail = new TestTrail(world, actions);
		server = new TestServer(world);

		server.join(script, true);
		TestServer.becomeOperator(script);
		uploadOwn();
		trail.lay(script);
		script.screenshot("server-01-trail");
		change();
		beRefused();
		seeLockedSettings();
		visitNether();
		server.leaveAndRejoin(script);
		script.screenshot("server-03-joined-again");
		server.waitForRestart(script);
		script.waitTicks(TICKS_FOR_CHUNKS).screenshot("server-04-after-restart");
		uploadMany();
		script.run(client::stop);
	}

	@Override
	public void onEndTick(Minecraft client) {
		script.tick();
	}

	private Path ownFile() {
		return TetherFiles.resolve(client.gameDirectory.toPath(), "multiplayer", server.address(), OVERWORLD);
	}

	private void uploadOwn() {
		script.run(() -> {
			TestWorld.fixConditions(client);
			own = TetherFiles.load(ownFile());
			Script.check("this client has tethers of its own from before", own.poleCount() > 0);
			TestWorld.command(client, "tetherline upload");
		}).waitFor("they are on the server, with their links", () -> set().poleCount() == own.poleCount()
				&& set().linkCount() == own.linkCount())
				.run(() -> Script.check("and belong to the player", set().countOwnedBy(client.player.getUUID())
						== own.poleCount()))
				.run(() -> TestWorld.command(client, "tetherline upload")).waitTicks(TICKS_TO_SHOW * 2).run(() -> {
					Script.check("doing it again adds nothing", set().poleCount() == own.poleCount());
					Script.check("the own file is still there", TetherFiles.load(ownFile()).poleCount() == own.poleCount());
				});
		clearAll();
	}

	private void clearAll() {
		script.run(() -> TestWorld.command(client, "tetherline clear all"))
				.waitFor("the command clears everything", () -> set().poleCount() == 0);
	}

	private void change() {
		trail.standPastLast(script, 3);
		script.run(() -> actions.placeOrSwitchAnchor(client.player))
				.waitFor("the pole looked at is made an anchor", () -> set().isAnchor(trail.id(LAST)))
				.run(() -> actions.placeOrSwitchAnchor(client.player))
				.waitFor("and a pole again", () -> !set().isAnchor(trail.id(LAST)))
				.run(() -> actions.placeOrRemoveTether(client.player))
				.waitFor("the pole looked at is removed", () -> !set().contains(trail.id(LAST)))
				.run(() -> actions.placeOrRemoveTether(client.player))
				.waitFor("a pole is placed where the player stands and linked", () -> set().poleCount() == POLE_COUNT
						&& set().linkCount() == LAST).waitTicks(TICKS_TO_SHOW);
	}

	private void beRefused() {
		TestServer.waitForSomeone(script, "set tethersPerPlayer to " + POLE_COUNT + " and reload",
				() -> world.serverRules().tethersPerPlayer() == POLE_COUNT);
		trail.standPastLast(script, 12);
		script.run(() -> actions.placeOrRemoveTether(client.player)).waitTicks(TICKS_TO_SHOW).run(() -> {
			Script.check("another pole is refused", set().poleCount() == POLE_COUNT);
			Script.check("and the player is told why", TestWorld.messageAboveHotbar(client)
					.equals("You have as many tethers as this server allows"));
		}).screenshot("server-02-too-many");
	}

	/** What the server decides is shown as it is and cannot be changed, and the rest can. */
	private void seeLockedSettings() {
		TestServer.waitForSomeone(script, "set linkDistance to 32, linksPerPole to 1, polesCastLight to false and reload",
				() -> world.serverRules().linkDistance() == 32 && world.serverRules().linksPerPole() == 1
						&& !world.serverRules().polesCastLight());
		script.run(() -> TestSettingsScreen.open(client)).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			TetherlineConfig own = TetherlineConfig.get();
			TestSettingsScreen.checkOption(client, "link_distance", 32, false);
			TestSettingsScreen.checkOption(client, "links_per_pole", 1, false);
			TestSettingsScreen.checkOption(client, "smallest_loop", 5, false);
			TestSettingsScreen.checkOption(client, "poles_cast_light", false, false);
			TestSettingsScreen.checkOption(client, "draw_distance", own.drawDistance, true);
			Script.check("the player's own settings are kept", own.linkDistance == 16 && own.linksPerPole == 4
					&& own.polesCastLight);
		}).screenshot("server-02-locked").run(() -> client.gui.screen().onClose())
				.waitFor("where the server does not allow light no pole is lit",
						() -> TetherlineClient.poleLighting().litPoles() == 0);
		TestServer.waitForSomeone(script, "set the default rules and reload",
				() -> world.serverRules().equals(new TetherlineConfig().hostRules()));
		script.waitFor("where it does they are", () -> TetherlineClient.poleLighting().litPoles() > 0);
	}

	private void visitNether() {
		script.run(() -> dumpBefore = TetherDump.of(set()));
		trail.visitNether(script, () -> { });
		script.waitFor("the overworld's tethers come back", () -> client.level.dimension() == Level.OVERWORLD
				&& world.tethers() != null && TetherDump.of(set()).equals(dumpBefore)).waitTicks(TICKS_FOR_CHUNKS);
	}

	/** As often as the largest upload is allowed, each from a file in place of the real one. */
	private void uploadMany() {
		clearAll();
		for (int i = 1; i <= LARGE_UPLOADS; i++) {
			int upload = i;
			script.run(() -> {
				saveOwn(rows(upload));
				TestWorld.command(client, "tetherline upload");
			}).waitFor("upload " + upload + " has arrived whole", () -> set().poleCount()
					== upload * TetherPayloads.MAX_UPLOADED_POLES).waitTicks(TICKS_TO_SHOW);
		}
		script.run(() -> {
			int links = LARGE_UPLOADS * (TetherPayloads.MAX_UPLOADED_POLES
					- TetherPayloads.MAX_UPLOADED_POLES / LARGE_ROW_LENGTH);
			Tetherline.LOGGER.info("Self-test: {} poles and {} links", set().poleCount(), set().linkCount());
			Script.check("with every link", set().linkCount() == links);
			saveOwn(own);
		});
		server.leaveAndRejoin(script);
		clearAll();
	}

	private void saveOwn(TetherSnapshot tethers) {
		try {
			TetherFiles.save(ownFile(), tethers);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Rows of poles far away from the player, ten blocks apart, each upload's beside the last one's. */
	private static TetherSnapshot rows(int upload) {
		TetherSet rows = new TetherSet();
		int rowsPerUpload = TetherPayloads.MAX_UPLOADED_POLES / LARGE_ROW_LENGTH;
		for (int row = 0; row < rowsPerUpload; row++) {
			for (int i = 0; i < LARGE_ROW_LENGTH; i++) {
				rows.place(PolePosition.onFloor(100_000 + i * 10, 0, (upload * rowsPerUpload + row) * LARGE_ROW_SPACING), i == 0,
						TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true);
			}
		}
		return rows.snapshot();
	}

	private TetherSet set() {
		return world.tethers();
	}
}
