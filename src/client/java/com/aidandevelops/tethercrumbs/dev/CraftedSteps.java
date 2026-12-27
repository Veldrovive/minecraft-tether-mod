package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_SHOW;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.network.Refusal;

/**
 * What the self-tests of the second jar are put together from: placing its tethers, losing them, and checking that the block
 * and the pole in the set agree. Methods that say nothing else add steps to the script.
 */
abstract class CraftedSteps extends TrailSelfTest {
	/** The wall that poles are placed on, with a roof before it. */
	static final int WALL_X = 20;
	static final int ROOF_Y = 5;

	final CraftedField field;

	CraftedSteps(TetherWorld world, TetherActions actions, boolean onlyInWorld) {
		super(world, actions, onlyInWorld);
		field = new CraftedField(world, trail);
	}

	/** Uses the item on the point of a block looked at. */
	final void placeByItem(String where, String item, double fromX, double fromZ, double x, double y, double z, int cellX,
			int cellY, int cellZ, Mount mount, String block, boolean anchor) {
		hold(item, 3);
		look(fromX, fromZ, x, y, z);
		click(() -> client.options.keyUse);
		checkStands("using the item " + item + " places it " + where, cellX, cellY, cellZ, mount, block, anchor);
		check("and takes one", () -> field.carried(item) == 2);
	}

	/** Puts a block there by command, and goes on when its pole is there. */
	final void stand(int x, int y, int z, String block) {
		script.run(() -> field.setBlock(x, y, z, TetherCrumbs.MOD_ID + ":" + block))
				.waitFor("the pole of a block set by command is there: " + block, TICKS_TO_ARRIVE,
						() -> field.poleIn(x, y, z) != TetherSet.NO_POLE);
	}

	/** @param drops how many of the item lie there or were picked up, and none of another */
	final void checkGone(String what, int x, int y, int z, String item, int drops) {
		script.waitTicks(TICKS_TO_ARRIVE).run(() -> {
			TetherCrumbs.LOGGER.info("Self-test: {}, {} items lie there and {} are carried", field.describe(x, y, z),
					field.lying(), field.carried());
			Script.check(what + " is gone, and so is its pole", field.isGone(x, y, z));
			Script.check("it drops " + (drops == 0 ? "nothing" : "its item"), field.lying(item) + field.carried(item) == drops
					&& field.lying() + field.carried() == drops);
		});
		removeItems();
	}

	/** Stands at a place, looks over the heads of the poles so as not to look at one, and presses J, or K for an anchor. */
	final void placeByKey(boolean anchor, int x, int z) {
		look(x + 0.5, z + 0.5, x + 0.5, 12.0, z + 9.5);
		press(anchor);
	}

	/** J, or K for an anchor. */
	final void press(boolean anchor) {
		script.run(() -> client.gui.hud.setOverlayMessage(Component.empty(), false));
		keyboard.press(anchor ? InputConstants.KEY_K : InputConstants.KEY_J, anchor ? 'k' : 'j');
	}

	/** @param button asked for when it is pressed, because the script is written before the game has its options */
	final void click(Supplier<KeyMapping> button) {
		script.run(() -> keyboard.hold(button.get())).waitTicks(1).run(() -> keyboard.letGo(button.get()))
				.waitTicks(TICKS_TO_SHOW);
	}

	final void hold(String item, int count) {
		script.run(() -> {
			TestWorld.command(client, "clear @s");
			TestWorld.command(client, "item replace entity @s weapon.mainhand with " + CraftedField.id(item) + " " + count);
		}).waitTicks(TICKS_TO_SHOW);
	}

	final void holdNothing() {
		script.run(() -> TestWorld.command(client, "clear @s")).waitTicks(TICKS_TO_SHOW);
	}

	final void gameMode(String mode) {
		script.run(() -> TestWorld.command(client, "gamemode " + mode + " @s")).waitTicks(TICKS_TO_SHOW);
	}

	/** At once: a wall with a roof before it. */
	final void buildWall() {
		trail.fill(WALL_X, 0, 0, WALL_X, ROOF_Y, 10, "stone_bricks");
		trail.fill(WALL_X - 5, ROOF_Y, 0, WALL_X - 1, ROOF_Y, 10, "stone_bricks");
	}

	final void removeItems() {
		script.run(() -> {
			TestWorld.command(client, "clear @s");
			TestWorld.command(client, "kill @e[type=item]");
		}).waitTicks(TICKS_TO_SHOW);
	}

	/** Leaves the bare field, and the player in creative with nothing. */
	final void cleanUp() {
		gameMode("creative");
		script.run(() -> client.player.connection.sendCommand("tethercrumbs clear all"))
				.waitFor("all poles are cleared", () -> set().poleCount() == 0).run(() -> {
					trail.fill(-10, 0, -14, 75, 10, 18, "air");
					trail.fill(-10, -1, -14, 75, -1, 18, "grass_block");
				});
		removeItems();
	}

	final void check(String what, BooleanSupplier condition) {
		script.run(() -> Script.check(what, condition.getAsBoolean()));
	}

	final void checkStands(String what, int x, int y, int z, Mount mount, String block, boolean anchor) {
		script.waitTicks(TICKS_TO_SHOW).run(() -> {
			TetherCrumbs.LOGGER.info("Self-test: {}", field.describe(x, y, z));
			Script.check(what, field.stands(x, y, z, mount, block, anchor));
		});
	}

	final void checkRefused(String what, Refusal expected) {
		script.run(() -> {
			String shown = TestWorld.messageAboveHotbar(client);
			TetherCrumbs.LOGGER.info("Self-test: the message is: {}", shown);
			Script.check(what + " is refused", shown.equals(expected.message().getString()));
		});
	}
}
