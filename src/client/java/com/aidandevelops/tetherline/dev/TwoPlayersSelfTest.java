package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.LAST;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_FOR_CHUNKS;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.server.permissions.Permissions;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.config.ServerRules.RemovePermission;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.network.TetherPayloads;

/**
 * Two games on one dedicated test server without other tethers. The first, an operator to begin with, lays a trail; the
 * second, which is none, joins late and must see the same poles, ids and links there and after every change. Then only
 * the placer may remove a pole. Each game runs its half and quits.
 */
final class TwoPlayersSelfTest implements ClientTickEvents.EndTick {
	private static final String WATCHER = "TetherB";

	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	private final TetherActions actions;
	private final TestTrail trail;
	private final Peer peer = new Peer();
	private final Script script = new Script();
	private int pole;
	private int polesBefore;

	/** @param lays whether this is the game that lays the trail */
	TwoPlayersSelfTest(TetherWorld world, TetherActions actions, boolean lays) {
		this.world = world;
		this.actions = actions;
		trail = new TestTrail(world, actions);
		new TestServer(world).join(script, true);
		if (lays) {
			lay();
		} else {
			watch();
		}
		script.run(client::stop);
	}

	@Override
	public void onEndTick(Minecraft client) {
		script.tick();
	}

	// The one who lays the trail

	private void lay() {
		trail.lay(script);
		showTo("laid");
		trail.standPastLast(script, 3);
		script.run(() -> actions.placeOrSwitchAnchor(client.player))
				.waitFor("the last pole is an anchor", () -> set().isAnchor(trail.id(LAST)));
		showTo("switched");
		trail.standPastLast(script, 12);
		script.run(() -> {
			polesBefore = set().poleCount();
			actions.placeOrRemoveTether(client.player);
		}).waitFor("another pole stands", () -> set().poleCount() == polesBefore + 1);
		showTo("placed");
		script.run(() -> TestWorld.lookFrom(client, trail.x(LAST - 2) + 3.0, trail.y(), trail.z(LAST - 2),
				trail.x(LAST - 2), trail.y() + 0.5, trail.z(LAST - 2))).waitTicks(TICKS_TO_ARRIVE)
				.run(() -> actions.placeOrRemoveTether(client.player))
				.waitFor("a pole in the middle is gone", () -> !set().contains(trail.id(LAST - 2)));
		showTo("removed");
		script.run(() -> {
			TestWorld.command(client, "gamemode spectator @a");
			TestWorld.command(client, "execute anchored eyes run tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f".formatted(
					trail.x(LAST) + 8.0, trail.y() + 9.0, trail.z(LAST) + 6.0, trail.x(LAST - 2), trail.y(),
					trail.z(LAST - 2)));
		}).waitTicks(TICKS_FOR_CHUNKS);
		showTo("viewed");
		script.screenshot("two-players-01-laid-it").run(() -> {
			TestWorld.command(client, "gamemode creative @a");
			TestWorld.lookFrom(client, trail.x(LAST), trail.y(), trail.z(LAST) + 4.0, trail.x(LAST), trail.y() + 1.0,
					trail.z(LAST));
			TestWorld.command(client, "execute as %s anchored eyes run tp @s %.2f %.2f %.2f facing %.2f %.2f %.2f".formatted(
					WATCHER, trail.x(LAST) + 3.0, trail.y(), trail.z(LAST), trail.x(LAST), trail.y() + 0.5, trail.z(LAST)));
		}).waitTicks(TICKS_TO_ARRIVE).run(() -> peer.tell("stands", String.valueOf(trail.id(LAST))));
		TestServer.waitForSomeone(script, "deop this player, set whoMayRemove to placer_and_operators and reload",
				() -> !isOperator() && onlyPlacersMayRemove());
		script.waitFor("the other player has tried", TestServer.LONG_WAIT_TICKS, () -> peer.hasTold("tried"))
				.run(() -> {
					Script.check("the pole still stands", set().contains(trail.id(LAST)));
					trail.remove(trail.id(LAST));
				}).waitFor("whoever placed it can remove it", () -> !set().contains(trail.id(LAST)));
		showTo("end");
	}

	/** Goes on when the other player has the same. */
	private void showTo(String moment) {
		script.waitFor("distances are known, " + moment, () -> !set().distancesStale()).run(() -> {
			Tetherline.LOGGER.info("Self-test: {}\n{}", moment, TetherDump.of(set()));
			peer.tell(moment, TetherDump.of(set()));
			TestServer.waiting("have the other game see this: " + moment);
		}).waitFor("the other player has seen it: " + moment, TestServer.LONG_WAIT_TICKS, () -> peer.hasTold(moment));
	}

	// The one who watches

	private void watch() {
		for (String moment : new String[] {"laid", "switched", "placed", "removed", "viewed"}) {
			see(moment);
		}
		script.screenshot("two-players-01-saw-it")
				.waitFor("stands before the last pole", TestServer.LONG_WAIT_TICKS, () -> peer.hasTold("stands"))
				.waitTicks(TICKS_TO_ARRIVE)
				.waitFor("only placers may remove", TestServer.LONG_WAIT_TICKS, this::onlyPlacersMayRemove).run(() -> {
					Script.check("this player is not an operator", !isOperator());
					pole = set().nearestPoles(client.player.getX() - 3.0, client.player.getY(), client.player.getZ(), 1.0, 1)
							.getInt(0);
					polesBefore = set().poleCount();
					Script.check("it is the other player's pole", peer.hasTold("stands", String.valueOf(pole))
							&& !client.player.getUUID().equals(set().owner(pole)));
					actions.placeOrRemoveTether(client.player);
				}).waitTicks(TICKS_TO_ARRIVE).run(() -> {
					Script.check("it cannot be removed", set().contains(pole) && set().poleCount() == polesBefore);
					Script.check("and the player is told why", TestWorld.messageAboveHotbar(client)
							.equals("Only whoever placed this tether, or an operator, can change it"));
				}).screenshot("two-players-02-refused")
				.run(() -> ClientPlayNetworking.send(new TetherPayloads.SwitchAnchor(pole))).waitTicks(TICKS_TO_ARRIVE)
				.run(() -> {
					Script.check("nor switched", set().isAnchor(pole));
					ClientPlayNetworking.send(new TetherPayloads.Place(false));
				}).waitFor("a pole of one's own can be placed", () -> set().poleCount() == polesBefore + 1)
				.run(() -> trail.remove(trail.poleAtFeet()))
				.waitFor("and removed", () -> set().poleCount() == polesBefore).waitTicks(TICKS_TO_SHOW)
				.run(() -> peer.tell("tried", ""));
		see("end");
	}

	private void see(String moment) {
		script.waitFor("the same poles, ids and links here, " + moment, TestServer.LONG_WAIT_TICKS,
				() -> peer.hasTold(moment, TetherDump.of(set()))).run(() -> peer.tell(moment, ""));
	}

	private boolean onlyPlacersMayRemove() {
		return world.serverRules().whoMayRemove() == RemovePermission.PLACER_AND_OPERATORS;
	}

	private boolean isOperator() {
		return client.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	private TetherSet set() {
		return world.tethers();
	}
}
