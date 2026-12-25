package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.LAST;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.POLE_COUNT;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_FOR_CHUNKS;

import net.minecraft.world.level.Level;

import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;

/**
 * Plays the mod on a dedicated test server that does not have it, as an operator, and quits: everything must happen at
 * once and be kept in this client's own files, a trail of which it leaves behind for {@link ServerSelfTest}.
 */
final class ServerWithoutModSelfTest extends TrailSelfTest {
	ServerWithoutModSelfTest(TetherWorld world, TetherActions actions) {
		super(world, actions, false);
		TestServer server = new TestServer(world);

		server.join(script, false);
		TestServer.becomeOperator(script);
		trail.lay(script);
		trail.standPastLast(script, 3);
		script.run(() -> {
			actions.placeOrSwitchAnchor(client.player);
			Script.check("the pole looked at is an anchor at once", world.tethers().isAnchor(trail.id(LAST)));
			actions.placeOrSwitchAnchor(client.player);
		});
		trail.standPastLast(script, 14);
		script.run(() -> {
			actions.placeOrRemoveTether(client.player);
			Script.check("a pole stands at once", world.tethers().poleCount() == POLE_COUNT + 1);
			client.player.connection.sendCommand("tethercrumbs clear 3");
			Script.check("the command first asks for confirmation", world.tethers().poleCount() == POLE_COUNT + 1);
			client.player.connection.sendCommand("tethercrumbs clear 3");
			Script.check("and then removes what is in the radius", world.tethers().poleCount() == POLE_COUNT);
		}).screenshot("without-01-trail");
		trail.visitNether(script, () -> { });
		script.waitFor("the overworld's tethers come back", () -> client.level.dimension() == Level.OVERWORLD
				&& world.tethers() != null && world.tethers().poleCount() == POLE_COUNT).waitTicks(TICKS_FOR_CHUNKS);
		server.leaveAndRejoin(script);
		script.run(client::stop);
	}
}
