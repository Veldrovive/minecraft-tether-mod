package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.CraftedField.ANCHOR_TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TORCH_ANCHOR_TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TORCH_TETHER;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_ARRIVE;

import java.util.UUID;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.config.ServerRules.RemovePermission;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.network.Refusal;

/**
 * Two games with the second jar on one dedicated test server that has it, without other tethers. The first, an operator,
 * places a tether of each kind, switches one and breaks one; the second, who is none and carries nothing, must have the same
 * poles and see the same blocks after each. Then the second places one that it was given, and breaks two of the first's,
 * which it may not switch. Each game runs its half and quits.
 */
final class CraftedTwoPlayersSelfTest extends CraftedSteps {
	private static final String SECOND = TwoPlayersSelfTest.WATCHER;
	/** The moments that the first shows and the second sees. */
	private static final String TETHER_PLACED = "tether-placed";
	private static final String ANCHOR_PLACED = "anchor-placed";
	private static final String TORCH_PLACED = "torch-placed";
	private static final String TORCH_ANCHOR_PLACED = "torch-anchor-placed";
	private static final String LINE_LIT = "line-lit";
	private static final String SWITCHED = "switched";
	private static final String BROKEN = "broken";

	private final Peer peer = new Peer(script, world);

	/** @param first whether this is the game that begins */
	CraftedTwoPlayersSelfTest(TetherWorld world, TetherActions actions, boolean first) {
		super(world, actions, false);
		new TestServer(world).join(script, true);
		if (first) {
			begin();
		} else {
			follow();
		}
		script.run(client::stop);
	}

	// The first player

	private void begin() {
		TestServer.becomeOperator(script);
		trail.make(script);
		script.run(() -> TestWorld.command(client, "difficulty peaceful"));
		cleanUp();
		peer.waitFor("joined");
		script.run(this::buildWall).run(() -> {
			TestWorld.command(client, "gamemode survival " + SECOND);
			TestWorld.command(client, "clear " + SECOND);
		});
		look(SECOND, 8.5, 0.0, 4.5, 11.5, 0.5, 4.5);
		script.run(() -> peer.tell("field", trail.origin()));
		gameMode("survival");
		placeEachKind();
		change();
		letOtherTry();
		cleanUp();
		show("cleared");
	}

	private void placeEachKind() {
		placeByItem("on the floor", TETHER, 1.5, -7.5, 4.5, 0.0, -7.5, 4, 0, -8, Mount.FLOOR, TETHER, false);
		show(TETHER_PLACED);
		placeByItem("on the floor", ANCHOR_TETHER, 8.5, -7.5, 11.5, 0.0, -7.5, 11, 0, -8, Mount.FLOOR, TETHER, true);
		show(ANCHOR_PLACED);
		placeByItem("on the floor", TORCH_TETHER, 1.5, 14.5, 4.5, 0.0, 14.5, 4, 0, 14, Mount.FLOOR, TORCH_TETHER, false);
		show(TORCH_PLACED);
		placeByItem("on a wall", TORCH_ANCHOR_TETHER, 16.8, 4.5, WALL_X, 2.3, 4.5, WALL_X - 1, 2, 4, Mount.WEST, TORCH_TETHER,
				true);
		show(TORCH_ANCHOR_PLACED);
		placeByItem("on the floor", TORCH_TETHER, 14.5, 14.5, 17.5, 0.0, 14.5, 17, 0, 14, Mount.FLOOR, TORCH_TETHER, false);
		check("the line between two torch tethers is lit", () -> areLinked(field.poleIn(4, 0, 14), field.poleIn(17, 0, 14))
				&& !field.lineLights().isEmpty());
		show(LINE_LIT);
	}

	private void change() {
		look(4.5, -5.5, 4.5, 0.5, -7.5);
		press(true);
		checkStands("K makes the tether an anchor", 4, 0, -8, Mount.FLOOR, TETHER, true);
		show(SWITCHED);
		// Of what was held to place it, some are left, which would be counted as dropped.
		holdNothing();
		look(4.5, 16.5, 4.5, 0.5, 14.5);
		click(() -> client.options.keyAttack);
		checkGone("a torch tether broken with the attack key", 4, 0, 14, TORCH_TETHER, 1);
		show(BROKEN);
	}

	/** The second player cannot give itself anything or go anywhere by command, so that is done here. */
	private void letOtherTry() {
		TestServer.waitForSomeone(script, "set whoMayRemove to placer_and_operators and reload", this::onlyPlacersMayRemove);
		script.run(() -> TestWorld.command(client,
				"item replace entity " + SECOND + " weapon.mainhand with " + CraftedField.id(TETHER) + " 2"));
		look(SECOND, 8.5, 0.0, 2.5, 11.5, 0.0, 2.5);
		script.run(() -> peer.tell("may-place", ""));
		see("other-placed");
		check("the pole belongs to the other player", () -> {
			UUID owner = set().owner(field.poleIn(11, 0, 2));
			return owner != null && !owner.equals(client.player.getUUID());
		});
		look(SECOND, 4.5, 0.0, -5.5, 4.5, 0.5, -7.5);
		script.run(() -> peer.tell("may-break", ""));
		see("other-broke");
		look(SECOND, 11.5, 0.0, -5.5, 11.5, 0.5, -7.5);
		script.run(() -> peer.tell("may-press", ""));
		see("other-pressed");
	}

	// The second player

	private void follow() {
		script.run(() -> peer.tell("joined", ""));
		peer.waitFor("field");
		script.run(() -> trail.useField(peer.told("field"))).run(() -> {
			Script.check("this player is not an operator", !TestServer.isOperator());
			Script.check("and carries no tethers", field.carried() == 0);
		});
		for (String moment : new String[] {TETHER_PLACED, ANCHOR_PLACED, TORCH_PLACED, TORCH_ANCHOR_PLACED, LINE_LIT, SWITCHED,
				BROKEN}) {
			see(moment);
		}
		placeOwn();
		breakOthers();
		see("cleared");
	}

	private void placeOwn() {
		peer.waitFor("may-place");
		script.waitTicks(TICKS_TO_ARRIVE).run(() -> {
			Script.check("only placers may remove", onlyPlacersMayRemove());
			Script.check("this player was given tethers", field.carried(TETHER) == 2);
		});
		click(() -> client.options.keyUse);
		checkStands("using the item places one", 11, 0, 2, Mount.FLOOR, TETHER, false);
		check("and takes one", () -> field.carried(TETHER) == 1);
		check("it belongs to this player", () -> client.player.getUUID().equals(set().owner(field.poleIn(11, 0, 2))));
		show("other-placed");
	}

	/** Whose it is governs switching a block pole, but not breaking it, which goes as for a torch. */
	private void breakOthers() {
		peer.waitFor("may-break");
		script.waitTicks(TICKS_TO_ARRIVE);
		checkNotOwn(4);
		press(true);
		checkRefused("K on a pole of the other player", Refusal.NOT_YOURS);
		checkStands("and it stays an anchor", 4, 0, -8, Mount.FLOOR, TETHER, true);
		click(() -> client.options.keyAttack);
		checkBroken("the other player's pole is broken with the attack key", 4, 1);
		show("other-broke");

		peer.waitFor("may-press");
		script.waitTicks(TICKS_TO_ARRIVE).run(() -> change(settings -> settings.keysPlacePoles = true));
		checkNotOwn(11);
		press(false);
		checkBroken("the other player's pole is broken with J", 11, 2);
		show("other-pressed");
	}

	private void checkNotOwn(int x) {
		check("this is a pole of the other player", () -> {
			UUID owner = set().owner(field.poleIn(x, 0, -8));
			return owner != null && !owner.equals(client.player.getUUID());
		});
	}

	/** @param dropped how many anchor tethers have been dropped by now, picked up or not */
	private void checkBroken(String what, int x, int dropped) {
		script.waitTicks(TICKS_TO_ARRIVE).run(() -> {
			TetherCrumbs.LOGGER.info("Self-test: {}, {} items lie there and {} are carried", field.describe(x, 0, -8),
					field.lying(), field.carried());
			Script.check(what, field.isGone(x, 0, -8));
			Script.check("and drops its item", field.lying(ANCHOR_TETHER) + field.carried(ANCHOR_TETHER) == dropped);
		});
	}

	// Both

	private void show(String moment) {
		peer.show(moment, field::blocks);
	}

	private void see(String moment) {
		peer.see(moment, field::blocks);
	}

	private boolean onlyPlacersMayRemove() {
		return world.serverRules().whoMayRemove() == RemovePermission.PLACER_AND_OPERATORS;
	}
}
