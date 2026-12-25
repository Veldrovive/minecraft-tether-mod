package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.LAST;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_SHOW;

import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.PlayerConnection;
import com.aidandevelops.tethercrumbs.client.SpoolGauge;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.ConnectionProbe;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;

/**
 * Clicks with a pickaxe in the hand past the end of a trail, through the game's own handling of the use key: where that
 * places a tether, where it must not, what comes first when the other hand holds a torch, and what the spool shows before
 * and after. Takes screenshots and quits.
 */
final class PickaxeSelfTest extends TrailSelfTest {
	private static final String PICKAXE = "diamond_pickaxe";
	private static final int TICKS_UNTIL_SPOOL_HIDES = 60;
	/** All places are relative to the field's origin; the last pole of the trail is at 45, 0, 5. */
	private static final double FIELD_Z = 5.5;
	/** The table or the wall that is clicked from where the feet are in range. */
	private static final int OBSTACLE_X = 52;
	/** Its near end is in range of the last pole, and who looks at that from the far end is not. */
	private static final int WALL_START = 58;
	private static final int WALL_END = 63;
	private static final int WALL_Z = 8;

	private final PlayerConnection connection;
	private int polesBefore;

	PickaxeSelfTest(TetherWorld world, TetherActions actions, PlayerConnection connection) {
		super(world, actions);
		this.connection = connection;

		trail.lay(script);
		// With the setting on, Shift would have to be pressed again to stand up.
		script.run(() -> client.options.toggleCrouch().set(false));
		placeAtFeet();
		placeAlone();
		clickOutOfRange();
		clickWithoutPickaxe();
		placeOnWall();
		useTable();
		holdTheKey();
		clickWithTorchInOtherHand();
		clickWithSettingOff();
		script.run(client::stop);
	}

	private void placeAtFeet() {
		hold(PICKAXE);
		trail.standPastLast(script, 4);
		click();
		script.run(() -> {
			checkSpool("connected", SpoolGauge.State.CONNECTED);
			Script.check("a click places one pole", set().poleCount() == polesBefore + 1);
			Script.check("at the feet, linked to the pole looked at, which stays",
					areLinked(trail.poleAtFeet(), trail.id(LAST)));
			Script.check("the sign says that the pole is linked",
					sign() == SpoolGauge.Sign.LINKED);
		}).screenshot("pickaxe-1-linked").waitTicks(TICKS_UNTIL_SPOOL_HIDES)
				.run(() -> Script.check("the sign is gone again", sign() == SpoolGauge.Sign.NONE))
				.screenshot("pickaxe-2-sign-gone").run(trail::removePoleAtFeet);
	}

	private void placeAlone() {
		trail.standBehindWall(script);
		script.run(() -> checkSpool("behind a wall", SpoolGauge.State.BLOCKED));
		click();
		script.run(() -> {
			Script.check("a click behind a wall places one pole", set().poleCount() == polesBefore + 1);
			Script.check("the sign says that it stands alone", sign() == SpoolGauge.Sign.ALONE);
		}).screenshot("pickaxe-3-alone").run(() -> {
			trail.removePoleAtFeet();
			trail.removeWall();
		}).waitTicks(TICKS_TO_SHOW);
	}

	private void clickOutOfRange() {
		trail.standPastLast(script, 20);
		script.waitTicks(TICKS_UNTIL_SPOOL_HIDES).run(() -> checkSpool("out of range", SpoolGauge.State.HIDDEN));
		click();
		checkNoPole("out of range");
	}

	private void clickWithoutPickaxe() {
		trail.standPastLast(script, 4);
		script.run(() -> checkSpool("in range again", SpoolGauge.State.CONNECTED));
		hold("air");
		click();
		checkNoPole("with an empty hand");
		hold("stick");
		click();
		checkNoPole("with a stick");
		hold(PICKAXE);
	}

	/** The feet are out of range and the place looked at is not. */
	private void placeOnWall() {
		script.run(() -> trail.fill(WALL_START, 0, WALL_Z, WALL_END, 3, WALL_Z, "stone_bricks"));
		look(62.5, FIELD_Z, 59.5, 1.53, WALL_Z);
		script.waitTicks(TICKS_UNTIL_SPOOL_HIDES).run(() -> checkSpool("out of range before a wall",
				SpoolGauge.State.HIDDEN));
		keyboard.holdShift(true);
		// Once more, because who sneaks has lower eyes.
		look(62.5, FIELD_Z, 59.5, 1.53, WALL_Z);
		script.run(() -> {
			checkSpool("with Shift, for the place on the wall", SpoolGauge.State.CONNECTED);
			Script.check("the connection is still that of the feet",
					connection.probe().state() == ConnectionProbe.State.NONE);
		}).screenshot("pickaxe-4-aimed-at-wall");
		click();
		script.run(() -> {
			PolePosition expected = new PolePosition(trail.originX() + 59, (int) trail.y() * 16 + 24,
					trail.originZ() + WALL_Z, Mount.NORTH, 0);
			int id = set().nextId() - 1;
			boolean placed = set().poleCount() == polesBefore + 1 && set().contains(id);
			TetherCrumbs.LOGGER.info("Self-test: expected {}, placed {}", expected,
					placed ? set().position(id) : "none");
			Script.check("a click with Shift places one pole on the wall",
					placed && set().position(id).equals(expected) && areLinked(id, trail.id(LAST)));
			Script.check("the sign says that it is linked", sign() == SpoolGauge.Sign.LINKED);
			trail.remove(id);
		}).screenshot("pickaxe-5-placed-on-wall");
		keyboard.holdShift(false);
		script.run(() -> trail.fill(WALL_START, 0, WALL_Z, WALL_END, 3, WALL_Z, "air"));
	}

	private void useTable() {
		script.run(() -> trail.fill(OBSTACLE_X, 0, 5, OBSTACLE_X, 0, 5, "crafting_table"));
		look(49.5, FIELD_Z, OBSTACLE_X + 0.5, 0.5, FIELD_Z);
		script.run(() -> checkSpool("before a crafting table", SpoolGauge.State.CONNECTED));
		click();
		script.run(() -> Script.check("a click on a crafting table opens it",
				client.gui.screen() instanceof CraftingScreen));
		checkNoPole("on a crafting table");
		script.run(() -> {
			client.gui.screen().onClose();
			trail.fill(OBSTACLE_X, 0, 5, OBSTACLE_X, 0, 5, "air");
		}).waitTicks(TICKS_TO_SHOW);
	}

	private void holdTheKey() {
		trail.standPastLast(script, 4);
		script.run(() -> {
			polesBefore = set().poleCount();
			keyboard.hold(client.options.keyUse);
		}).waitTicks(TICKS_TO_ARRIVE);
		trail.standPastLast(script, 7);
		trail.standPastLast(script, 10);
		script.run(() -> {
			Script.check("the key is still down", client.options.keyUse.isDown());
			keyboard.letGo(client.options.keyUse);
			checkSpool("after moving on", SpoolGauge.State.CONNECTED);
			Script.check("the key held down on the way places only the pole of the press",
					set().poleCount() == polesBefore + 1);
			trail.remove(set().nextId() - 1);
		}).waitTicks(TICKS_TO_SHOW);
	}

	/** In survival, where a torch that is placed is gone from the hand. */
	private void clickWithTorchInOtherHand() {
		script.run(() -> {
			trail.fill(OBSTACLE_X, 0, 5, OBSTACLE_X, 2, 5, "stone_bricks");
			TestWorld.command(client, "gamemode survival @s");
			TestWorld.command(client, "item replace entity @s weapon.offhand with torch 5");
		});
		keyboard.holdShift(true);
		look(49.5, FIELD_Z, OBSTACLE_X, 1.53, FIELD_Z);
		script.run(() -> checkSpool("with a torch in the other hand", SpoolGauge.State.CONNECTED));
		clickForLong();
		script.run(() -> {
			PolePosition expected = new PolePosition(trail.originX() + OBSTACLE_X, (int) trail.y() * 16 + 24,
					trail.originZ() + 5, Mount.WEST, 0);
			int id = set().nextId() - 1;
			Script.check("with Shift a pole comes before the torch in the other hand",
					set().poleCount() == polesBefore + 1 && set().contains(id) && set().position(id).equals(expected));
			Script.check("and no torch is placed, though the key stays down", torches() == 5 && besideWall().isAir());
			trail.remove(id);
		});
		keyboard.holdShift(false);
		look(49.5, FIELD_Z, OBSTACLE_X, 1.53, FIELD_Z);
		click();
		checkNoPole("that places the torch in the other hand");
		script.run(() -> {
			Script.check("without Shift the torch is placed", torches() == 4 && besideWall().is(Blocks.WALL_TORCH));
			trail.fill(OBSTACLE_X - 1, 0, 5, OBSTACLE_X, 2, 5, "air");
			TestWorld.command(client, "item replace entity @s weapon.offhand with air");
			TestWorld.command(client, "gamemode creative @s");
		}).waitTicks(TICKS_TO_SHOW);
	}

	private int torches() {
		return client.player.getOffhandItem().is(Items.TORCH) ? client.player.getOffhandItem().getCount() : 0;
	}

	/** Where a torch on the wall would be. */
	private BlockState besideWall() {
		return client.level.getBlockState(new BlockPos(trail.originX() + OBSTACLE_X - 1, (int) trail.y() + 1,
				trail.originZ() + 5));
	}

	private void clickWithSettingOff() {
		trail.standPastLast(script, 4);
		script.run(() -> {
			checkSpool("with the setting off", SpoolGauge.State.CONNECTED);
			change(settings -> settings.pickaxePlacesPole = false);
		});
		click();
		checkNoPole("with the setting off");
		script.run(() -> change(settings -> settings.pickaxePlacesPole = true));
	}

	private void hold(String item) {
		script.run(() -> TestWorld.command(client, "item replace entity @s weapon.mainhand with " + item))
				.waitTicks(TICKS_TO_SHOW);
	}

	/** Presses the use key for a tick. */
	private void click() {
		click(1);
	}

	/** So long that the game repeats the use a few times. */
	private void clickForLong() {
		click(TICKS_TO_ARRIVE);
	}

	private void click(int ticks) {
		script.run(() -> {
			polesBefore = set().poleCount();
			keyboard.hold(client.options.keyUse);
		}).waitTicks(ticks).run(() -> keyboard.letGo(client.options.keyUse)).waitTicks(TICKS_TO_SHOW);
	}

	private void checkNoPole(String when) {
		script.run(() -> Script.check("a click places no pole " + when, set().poleCount() == polesBefore));
	}

	/** At once. */
	private void checkSpool(String when, SpoolGauge.State expected) {
		SpoolGauge.State shown = connection.spool().state(Util.getMillis());
		TetherCrumbs.LOGGER.info("Self-test: {}: the spool is {}, the feet are {}", when, shown, connection.probe());
		Script.check("the spool is as it should be " + when, shown == expected);
	}

	private SpoolGauge.Sign sign() {
		return connection.spool().sign(Util.getMillis());
	}
}
