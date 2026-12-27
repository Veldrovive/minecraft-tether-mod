package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.CraftedField.ANCHOR_TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.LINE_LIGHT;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TORCH_ANCHOR_TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TORCH_TETHER;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_FOR_CHUNKS;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_SHOW;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.network.Refusal;

/**
 * Tries what the second jar adds, the tethers that are crafted and are blocks: its recipes, each way to place one and to
 * lose one, that the block and the pole in the set always agree, water, and the light of lines. In single-player it takes
 * screenshots, writes down what it left behind for {@link PlayVerifySelfTest} and quits. On a dedicated test server, as an
 * operator, it leaves and joins again and lives through a restart of the server instead, and leaves nothing.
 */
final class CraftedSelfTest extends CraftedSteps {
	/** The game has no light brighter than 15; these are a torch's and that of a point on a line. */
	private static final int TORCH_LIGHT = 14;
	private static final int LINE_LIGHT_LEVEL = 10;
	/** The most blocks between two lights of a line. */
	private static final double LIGHT_SPACING = 6.0;
	/** For water to run a few blocks. */
	private static final int TICKS_TO_FLOW = 80;

	/** Null in single-player. */
	private final @Nullable TestServer server;
	/** Of the pole that a step looks at again later, and what it was linked to. */
	private int pole;
	private Set<Integer> links = Set.of();
	/** The poles and blocks that must be there again after joining again. */
	private String left;

	CraftedSelfTest(TetherWorld world, TetherActions actions, boolean onServer) {
		// Without the second jar the game may ask about the blocks missing from the save and never get into the world.
		super(world, actions, !onServer && BlockPoles.hasBlocks());
		server = onServer ? new TestServer(world) : null;

		if (!BlockPoles.hasBlocks()) {
			script.run(() -> Script.check("the mod with the tethers to craft is there", false)).run(client::stop);
			return;
		}
		if (onServer) {
			server.join(script, true);
			TestServer.becomeOperator(script);
		}
		trail.make(script);
		script.run(() -> {
			TestWorld.command(client, "difficulty peaceful");
			// With the setting on, Shift would have to be pressed again to stand up.
			client.options.toggleCrouch().set(false);
			checkPresent();
			if (!onServer) {
				new CraftedRecipes(client.getSingleplayerServer()).check();
			}
		});
		cleanUp();
		placeByKeys();
		placeByItem();
		linkPoles();
		loseBlocks();
		setBlocks();
		pourWater();
		lightLines();
		placeFreely();
		clearAll();
		if (onServer) {
			leaveSome();
			comeBack();
			cleanUp();
			script.run(client::stop);
		} else {
			takePictures();
			leaveSome();
			script.run(this::writeDownAndQuit);
		}
	}

	private void checkPresent() {
		Script.check("the mod with the tethers to craft is there", BlockPoles.hasBlocks());
		for (String item : List.of(TETHER, TORCH_TETHER, ANCHOR_TETHER, TORCH_ANCHOR_TETHER)) {
			Script.check("there is an item " + item, BuiltInRegistries.ITEM.containsKey(CraftedField.id(item)));
		}
		for (String block : List.of(TETHER, TORCH_TETHER, LINE_LIGHT)) {
			Script.check("there is a block " + block, BuiltInRegistries.BLOCK.containsKey(CraftedField.id(block)));
		}
	}

	// Placing

	private void placeByKeys() {
		script.run(() -> {
			Script.check("tethers must be crafted unless the setting is changed",
					server == null ? config.tethersMustBeCrafted : !world.serverRules().freePlacing());
			Script.check("the keys place none unless the setting is changed", !config.keysPlacePoles);
		});
		gameMode("survival");
		hold(TETHER, 2);
		placeByKey(false, 4, 0);
		check("J does nothing while the keys are off", () -> set().poleCount() == 0 && field.carried() == 2);
		script.run(() -> change(settings -> settings.keysPlacePoles = true));
		holdNothing();
		placeByKey(false, 4, 0);
		checkRefused("J with nothing to place", Refusal.NO_TETHERS);

		hold(TETHER, 2);
		placeByKey(false, 4, 0);
		checkStands("J places a tether that is carried", 4, 0, 0, Mount.FLOOR, TETHER, false);
		check("and takes one", () -> field.carried(TETHER) == 1);
		placeByKey(true, 11, 0);
		checkStands("K places a tether as an anchor", 11, 0, 0, Mount.FLOOR, TETHER, true);
		check("and takes the last", () -> field.carried() == 0);

		script.run(() -> field.setBlock(25, 0, 0, "smooth_stone_slab"));
		hold(TETHER, 2);
		look(25.5, 0.5, 0.5, 25.5, 12.0, 9.5);
		press(false);
		checkRefused("J on a slab, whose cell is taken", Refusal.NO_ROOM);
		check("and takes none", () -> field.carried() == 2 && set().poleCount() == 2);

		script.run(this::buildWall);
		keyboard.holdShift(true);
		look(16.8, 4.5, WALL_X, 2.3, 4.5);
		press(false);
		checkStands("Shift and J place one on a wall", WALL_X - 1, 2, 4, Mount.WEST, TETHER, false);
		check("and take one", () -> field.carried() == 1);
		keyboard.holdShift(false);

		gameMode("creative");
		holdNothing();
		placeByKey(false, 4, 8);
		checkStands("J places a tether in creative with none carried", 4, 0, 8, Mount.FLOOR, TETHER, false);
		check("and gives none", () -> field.carried() == 0);
		hold(TORCH_TETHER, 2);
		placeByKey(false, 11, 8);
		checkStands("J places the torch tether held in creative", 11, 0, 8, Mount.FLOOR, TORCH_TETHER, false);
		check("and takes none", () -> field.carried(TORCH_TETHER) == 2);
		cleanUp();
	}

	private void placeByItem() {
		script.run(this::buildWall);
		gameMode("survival");
		placeByItem("on the floor", TETHER, 14.5, 2.5, 17.5, 0.0, 2.5, 17, 0, 2, Mount.FLOOR, TETHER, false);
		placeByItem("on a wall", TETHER, 16.8, 4.5, WALL_X, 2.3, 4.5, WALL_X - 1, 2, 4, Mount.WEST, TETHER, false);
		placeByItem("under a ceiling", TETHER, 15.5, 6.5, 17.5, ROOF_Y, 6.5, 17, ROOF_Y - 1, 6, Mount.CEILING, TETHER, false);
		placeByItem("on the floor", ANCHOR_TETHER, 9.5, 2.5, 12.5, 0.0, 2.5, 12, 0, 2, Mount.FLOOR, TETHER, true);
		placeByItem("on a wall", TORCH_ANCHOR_TETHER, 16.8, 8.5, WALL_X, 2.3, 8.5, WALL_X - 1, 2, 8, Mount.WEST, TORCH_TETHER,
				true);
		placeByItem("on the floor", TORCH_TETHER, 9.5, 8.5, 12.5, 0.0, 8.5, 12, 0, 8, Mount.FLOOR, TORCH_TETHER, false);
		check("it gives light like a torch", () -> field.blockLight(field.cell(12, 0, 8)) == TORCH_LIGHT);
		cleanUp();
	}

	// Links

	private void linkPoles() {
		placeByKey(false, 4, 0);
		placeByKey(false, 11, 0);
		placeByKey(false, 18, 0);
		check("three in a row are linked one to the next", () -> set().poleCount() == 3 && set().linkCount() == 2
				&& areLinked(field.poleIn(4, 0, 0), field.poleIn(11, 0, 0))
				&& areLinked(field.poleIn(11, 0, 0), field.poleIn(18, 0, 0)));
		look(11.5, 2.5, 11.5, 0.5, 0.5);
		remember(11, 0, 0);
		press(true);
		checkStands("K makes the pole looked at an anchor, and its block", 11, 0, 0, Mount.FLOOR, TETHER, true);
		checkSamePole(11, 0, 0);
		press(true);
		checkStands("K makes it a tether again", 11, 0, 0, Mount.FLOOR, TETHER, false);
		checkSamePole(11, 0, 0);
		cleanUp();
	}

	private void remember(int x, int y, int z) {
		script.run(() -> {
			pole = field.poleIn(x, y, z);
			links = neighbours(pole);
		});
	}

	private void checkSamePole(int x, int y, int z) {
		check("it is the same pole with the same links", () -> field.poleIn(x, y, z) == pole && neighbours(pole).equals(links));
	}

	private Set<Integer> neighbours(int of) {
		Set<Integer> found = new TreeSet<>();
		if (set().contains(of)) {
			set().forEachNeighbour(of, found::add);
		}
		return found;
	}

	// The block decides

	private void loseBlocks() {
		gameMode("survival");
		stand(4, 0, 0, TETHER);
		script.run(() -> field.setBlock(4, 0, 0, "air"));
		checkGone("a block replaced by a command", 4, 0, 0, TETHER, 0);

		stand(4, 0, 0, TETHER);
		look(4.5, 2.5, 4.5, 0.5, 0.5);
		click(() -> client.options.keyAttack);
		checkGone("a tether broken with the attack key", 4, 0, 0, TETHER, 1);
		stand(4, 0, 0, TORCH_TETHER + "[anchor=true]");
		look(4.5, 2.5, 4.5, 0.5, 0.5);
		click(() -> client.options.keyAttack);
		checkGone("a torch anchor broken with the attack key", 4, 0, 0, TORCH_ANCHOR_TETHER, 1);

		stand(4, 0, 0, TETHER);
		look(4.5, 2.5, 4.5, 0.5, 0.5);
		press(false);
		checkGone("a tether looked at when J is pressed", 4, 0, 0, TETHER, 1);

		script.run(() -> field.setBlock(8, 0, 0, "stone"));
		stand(8, 1, 0, TETHER);
		script.run(() -> field.setBlock(8, 0, 0, "air"));
		checkGone("a tether whose block below is taken away", 8, 1, 0, TETHER, 1);

		script.run(() -> field.setBlock(11, 0, 0, "piston[facing=east]"));
		stand(12, 0, 0, TETHER);
		script.run(() -> field.setBlock(10, 0, 0, "redstone_block"));
		checkGone("a tether hit by a piston", 12, 0, 0, TETHER, 1);
		cleanUp();
	}

	private void setBlocks() {
		stand(4, 0, 0, TETHER);
		stand(11, 0, 0, TETHER);
		checkStands("a block set by command gets its pole", 11, 0, 0, Mount.FLOOR, TETHER, false);
		check("and it is linked", () -> areLinked(field.poleIn(4, 0, 0), field.poleIn(11, 0, 0)));
		remember(11, 0, 0);
		script.run(() -> field.setBlock(11, 0, 0, "tethercrumbs:tether[anchor=true]"));
		checkStands("the same block set as an anchor makes the pole one", 11, 0, 0, Mount.FLOOR, TETHER, true);
		checkSamePole(11, 0, 0);
		script.run(() -> field.setBlock(11, 0, 0, "tethercrumbs:torch_tether"));
		checkStands("the other block in its place gets a pole of its kind", 11, 0, 0, Mount.FLOOR, TORCH_TETHER, false);
		check("and the old one is gone", () -> set().poleCount() == 2 && !set().contains(pole));
		script.run(this::buildWall);
		stand(WALL_X - 1, 2, 4, TORCH_TETHER + "[facing=west,anchor=true]");
		checkStands("a block set on a wall gets its pole", WALL_X - 1, 2, 4, Mount.WEST, TORCH_TETHER, true);
		cleanUp();
	}

	private void pourWater() {
		script.run(() -> {
			trail.fill(9, -2, -1, 15, -2, 1, "stone");
			field.setBlock(10, -1, 0, "water");
			field.setBlock(14, -1, 0, "water");
		});
		gameMode("survival");
		hold(TETHER, 3);
		look(9.5, 0.5, 10.5, -1.0, 0.5);
		click(() -> client.options.keyUse);
		checkStands("a tether is placed in water", 10, -1, 0, Mount.FLOOR, TETHER, false);
		check("and the water stays",
				() -> CraftedField.property(field.state(field.cell(10, -1, 0)), "waterlogged").equals("true"));
		hold(TORCH_TETHER, 3);
		look(13.5, 0.5, 14.5, -1.0, 0.5);
		click(() -> client.options.keyUse);
		check("a torch tether is not placed in water", () -> field.isGone(14, -1, 0) && field.carried(TORCH_TETHER) == 3);
		removeItems();

		stand(28, 0, 0, TORCH_TETHER);
		stand(32, 0, 0, TETHER);
		script.run(() -> field.setBlock(30, 0, 0, "water")).waitTicks(TICKS_TO_FLOW);
		checkGone("a torch tether that water runs over", 28, 0, 0, TORCH_TETHER, 1);
		check("the water is where it stood", () -> !field.state(field.cell(28, 0, 0)).getFluidState().isEmpty());
		checkStands("a tether that water runs against stays", 32, 0, 0, Mount.FLOOR, TETHER, false);
		cleanUp();
	}

	// Light

	private void lightLines() {
		hold(TORCH_TETHER, 1);
		placeByKey(false, 4, 0);
		placeByKey(false, 17, 0);
		checkLights("two torch tethers 13 blocks apart", 4, 17, 2);
		check("they give their light", () -> field.lineLights().stream()
				.allMatch(cell -> field.blockLight(cell) >= LINE_LIGHT_LEVEL));
		look(17.5, 2.5, 17.5, 0.5, 0.5);
		press(false);
		check("no lights are left when one of the two is removed",
				() -> set().poleCount() == 1 && field.lineLights().isEmpty());

		script.run(() -> field.setBlock(8, 0, 0, "white_carpet"));
		placeByKey(false, 17, 0);
		checkLights("where a carpet is in the cell of a light", 4, 17, 2);
		cleanUp();

		hold(TORCH_TETHER, 1);
		placeByKey(false, 4, 0);
		hold(TETHER, 1);
		placeByKey(false, 17, 0);
		check("a torch tether linked to a plain one gives no lights", () -> field.stands(4, 0, 0, Mount.FLOOR, TORCH_TETHER,
				false) && areLinked(field.poleIn(4, 0, 0), field.poleIn(17, 0, 0)) && field.lineLights().isEmpty());
		cleanUp();
	}

	/** For two torch tethers on the ground, and no lights but theirs. */
	private void checkLights(String what, int fromX, int toX, int count) {
		check("the lights are where they belong: " + what, () -> {
			Set<BlockPos> expected = expectedLights(field.position(fromX, 0, 0, Mount.FLOOR),
					field.position(toX, 0, 0, Mount.FLOOR));
			TetherCrumbs.LOGGER.info("Self-test: lights expected {}, there {}", expected, field.lineLights());
			return areLinked(field.poleIn(fromX, 0, 0), field.poleIn(toX, 0, 0)) && expected.size() == count
					&& field.lineLights().equals(expected);
		});
	}

	/** As DESIGN.md has it, section 14, "Real light". */
	private Set<BlockPos> expectedLights(PolePosition from, PolePosition to) {
		Vec3 start = new Vec3(from.headX(), from.headY(), from.headZ());
		Vec3 way = new Vec3(to.headX(), to.headY(), to.headZ()).subtract(start);
		int count = (int) (way.length() / LIGHT_SPACING);
		Set<BlockPos> expected = new HashSet<>();
		for (int i = 1; i <= count; i++) {
			BlockPos cell = BlockPos.containing(start.add(way.scale((double) i / (count + 1))));
			if (hasRoomForLight(cell)) {
				expected.add(cell);
			} else if (hasRoomForLight(cell.above())) {
				expected.add(cell.above());
			}
		}
		return expected;
	}

	private boolean hasRoomForLight(BlockPos cell) {
		BlockState state = field.state(cell);
		return state.isAir() || CraftedField.is(state, LINE_LIGHT);
	}

	// Other rules

	private void placeFreely() {
		gameMode("survival");
		hold(TETHER, 2);
		changeRule(false);
		placeByKey(false, 4, 0);
		check("J places a pole that is only drawn when tethers need not be crafted", () -> {
			int drawn = field.poleIn(4, 0, 0);
			return drawn != TetherSet.NO_POLE && set().kind(drawn) == PoleKinds.DRAWN && field.state(field.cell(4, 0, 0)).isAir();
		});
		check("and takes none", () -> field.carried() == 2);
		placeByItem("on the floor all the same", TETHER, 8.5, 0.5, 11.5, 0.0, 0.5, 11, 0, 0, Mount.FLOOR, TETHER, false);
		check("a drawn pole and a block are linked", () -> areLinked(field.poleIn(4, 0, 0), field.poleIn(11, 0, 0)));
		script.run(() -> field.setBlock(4, 0, 0, "tethercrumbs:tether"));
		checkStands("a block set where a drawn pole stands takes its place", 4, 0, 0, Mount.FLOOR, TETHER, false);
		check("and no other pole is left there", () -> set().poleCount() == 2);
		changeRule(true);
		holdNothing();
		placeByKey(false, 18, 0);
		checkRefused("J once tethers must be crafted again", Refusal.NO_TETHERS);
		cleanUp();
	}

	/** In the player's own world by their setting, on a server by its file. */
	private void changeRule(boolean mustBeCrafted) {
		if (server == null) {
			script.run(() -> change(settings -> settings.tethersMustBeCrafted = mustBeCrafted)).waitTicks(TICKS_TO_ARRIVE);
		} else {
			TestServer.waitForSomeone(script, "set tethersMustBeCrafted to " + mustBeCrafted + " and reload",
					() -> world.serverRules().freePlacing() != mustBeCrafted);
		}
	}

	private void clearAll() {
		script.run(this::buildWall);
		stand(4, 0, 0, TORCH_TETHER);
		stand(12, 0, 0, TORCH_TETHER + "[anchor=true]");
		stand(17, 0, 2, TETHER);
		stand(WALL_X - 1, 2, 4, TETHER + "[facing=west]");
		stand(17, ROOF_Y - 1, 6, TETHER + "[facing=down]");
		// A pole arrives before its block does.
		script.waitTicks(TICKS_TO_SHOW);
		check("five blocks and a light stand before the command to clear", () -> set().poleCount() == 5
				&& field.poleBlocks().size() == 5 && !field.lineLights().isEmpty());
		gameMode("survival");
		script.run(() -> client.player.connection.sendCommand("tethercrumbs clear all")).waitTicks(TICKS_TO_ARRIVE);
		check("the command to clear removes every pole", () -> set().poleCount() == 0);
		check("and every block", () -> field.poleBlocks().isEmpty() && field.lineLights().isEmpty());
		check("and drops nothing", () -> field.lying() + field.carried() == 0);
		cleanUp();
	}

	// Looking

	private void takePictures() {
		stand(10, 0, 0, TETHER);
		stand(12, 0, 0, TETHER + "[anchor=true]");
		stand(14, 0, 0, TORCH_TETHER);
		stand(16, 0, 0, TORCH_TETHER + "[anchor=true]");
		script.run(this::buildWall);
		stand(WALL_X - 1, 2, 6, TETHER + "[facing=west]");
		stand(17, ROOF_Y - 1, 7, TORCH_TETHER + "[facing=down]");
		startViewing();
		view(13.5, 1.5, 5.0, 13.5, 0.6, 0.5);
		script.screenshot("crafted-four-kinds");
		view(15.5, 3.2, 3.5, 18.5, 3.3, 7.0);
		script.screenshot("crafted-wall-and-ceiling");
		stopViewing();
		cleanUp();

		stand(4, 0, 0, TORCH_TETHER);
		stand(17, 0, 0, TORCH_TETHER);
		script.run(() -> TestWorld.command(client, "time set midnight"));
		startViewing();
		view(11.0, 4.0, 11.0, 11.0, 0.5, 0.5);
		script.screenshot("crafted-line-at-night");
		stopViewing();
		script.run(() -> TestWorld.command(client, "time set noon"));
		cleanUp();
	}

	private void leaveSome() {
		hold(TETHER, 1);
		placeByKey(false, 4, 0);
		placeByKey(true, 11, 0);
		hold(TORCH_TETHER, 1);
		placeByKey(false, 18, 0);
		placeByKey(false, 25, 0);
		check("four are left standing, linked", () -> set().poleCount() == 4 && set().linkCount() == 3
				&& field.poleBlocks().size() == 4);
		removeItems();
	}

	/** To what {@link #leaveSome} left, by joining again and after a restart of the server. */
	private void comeBack() {
		script.run(() -> left = TetherDump.of(set()) + field.blocks());
		checkLeft("before leaving");
		server.leaveAndRejoin(script);
		script.waitTicks(TICKS_FOR_CHUNKS);
		checkLeft("after joining again");
		server.waitForRestart(script);
		script.waitTicks(TICKS_FOR_CHUNKS);
		checkLeft("after a restart of the server");
		script.screenshot("crafted-server-after-restart");
	}

	private void checkLeft(String when) {
		check("the same poles, links, blocks and lights are there " + when,
				() -> (TetherDump.of(set()) + field.blocks()).equals(left));
		checkStands("the tether stands " + when, 4, 0, 0, Mount.FLOOR, TETHER, false);
		checkStands("the anchor stands " + when, 11, 0, 0, Mount.FLOOR, TETHER, true);
		checkStands("a torch tether stands " + when, 18, 0, 0, Mount.FLOOR, TORCH_TETHER, false);
		checkStands("the other torch tether stands " + when, 25, 0, 0, Mount.FLOOR, TORCH_TETHER, false);
		checkLights(when, 18, 25, 1);
	}
}
