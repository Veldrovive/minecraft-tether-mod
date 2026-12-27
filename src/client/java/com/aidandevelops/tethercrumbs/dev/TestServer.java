package com.aidandevelops.tethercrumbs.dev;

import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.permissions.Permissions;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.TetherWorld;

/** Joining and leaving a test server, for the self-tests that play on one. */
final class TestServer {
	/** Five minutes, for what someone has to do on the server or another game has to get to. */
	static final int LONG_WAIT_TICKS = 6_000;
	private static final int TICKS_BETWEEN_ATTEMPTS = 200;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	/** As it was given on the command line. */
	private String address;
	private String dumpBefore;
	private int ticksUntilAttempt;

	TestServer(TetherWorld world) {
		this.world = world;
	}

	/** The first step: whether the server has the mod is known a moment after joining. Gives up if this fails. */
	void join(Script script, boolean withMod) {
		script.waitUntil(Script.WAIT_LIMIT_TICKS, () -> hasTethers() || isDisconnected()).run(() -> {
			Script.check("joined the server", hasTethers());
			if (!hasTethers()) {
				TetherCrumbs.LOGGER.info("Self-test: the screen says: {}", whyDisconnected());
				script.giveUp();
			}
		}).waitTicks(TestTrail.TICKS_TO_ARRIVE).run(() -> {
			address = client.getCurrentServer().ip;
			Script.check(withMod ? "the server keeps the tethers" : "this client keeps the tethers",
					world.keptByServer() == withMod && (world.serverRules() != null) == withMod);
		});
	}

	/** The commands of the tests need it. On a server in offline mode someone can only be made one once they are there. */
	static void becomeOperator(Script script) {
		waitForSomeone(script, "op this player", TestServer::isOperator);
	}

	static boolean isOperator() {
		return Minecraft.getInstance().player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	String address() {
		return address;
	}

	void leaveAndRejoin(Script script) {
		script.run(() -> {
			dumpBefore = TetherDump.of(world.tethers());
			client.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
		}).waitFor("left the server", () -> client.level == null).waitTicks(TestTrail.TICKS_TO_ARRIVE).run(this::connect)
				.waitFor("after leaving and joining again the tethers are the same", this::hasTethersFromBefore)
				.waitTicks(TestTrail.TICKS_TO_ARRIVE);
	}

	/** Keeps trying to join until the server is there again. */
	void waitForRestart(Script script) {
		script.run(() -> {
			dumpBefore = TetherDump.of(world.tethers());
			waiting("restart the server");
		}).waitFor("the server went away", LONG_WAIT_TICKS, () -> client.level == null)
				.waitFor("after a restart of the server the tethers are the same", LONG_WAIT_TICKS, () -> {
					if (isDisconnected() && --ticksUntilAttempt <= 0) {
						ticksUntilAttempt = TICKS_BETWEEN_ATTEMPTS;
						connect();
					}
					return hasTethersFromBefore();
				}).waitTicks(TestTrail.TICKS_TO_ARRIVE);
	}

	/** Says in the log what whoever runs the test has to do now. */
	static void waiting(String what) {
		TetherCrumbs.LOGGER.info("Self-test: WAITING for someone to {}", what);
	}

	/** Lets someone do something on the server and goes on when it shows. */
	static void waitForSomeone(Script script, String what, BooleanSupplier done) {
		script.run(() -> waiting(what)).waitFor("done: " + what, LONG_WAIT_TICKS, done);
	}

	static boolean isDisconnected() {
		return Minecraft.getInstance().gui.screen() instanceof DisconnectedScreen;
	}

	/** What the game shows whoever could not join or was thrown out, or an empty text. */
	static String whyDisconnected() {
		return Minecraft.getInstance().gui.screen() instanceof DisconnectedScreen screen
				? screen.getNarrationMessage().getString() : "";
	}

	private void connect() {
		ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(address),
				new ServerData("test", address, ServerData.Type.OTHER), false, null);
	}

	private boolean hasTethers() {
		return TestWorld.isReady(client) && world.tethers() != null && !world.tethers().distancesStale();
	}

	private boolean hasTethersFromBefore() {
		return hasTethers() && TetherDump.of(world.tethers()).equals(dumpBefore);
	}
}
