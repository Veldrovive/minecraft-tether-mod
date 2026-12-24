package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.PolePosition;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.render.TetherStyle;

/**
 * Lays poles in the arrangements that decide whether the links look right, with the real keys, checks which links they
 * have, and takes a picture of each from above. Quits at the end.
 */
final class LinksSelfTest implements ClientTickEvents.EndTick {
	private final Minecraft client = Minecraft.getInstance();
	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherWorld world;
	private final TestTrail field;
	private final Script script = new Script();
	private final TestKeyboard keyboard = new TestKeyboard(script);
	/** Ids in the order in which the poles of an arrangement were placed, by which links are named. */
	private final List<Integer> placed = new ArrayList<>();

	LinksSelfTest(TetherWorld world, TetherActions actions) {
		this.world = world;
		field = new TestTrail(world, actions);

		field.make(script);
		script.run(() -> {
			config.style = TetherStyle.ROPE;
			config.save();
		});
		cluster();
		int[][] run = new int[12][];
		for (int i = 0; i < run.length; i++) {
			run[i] = new int[] {i * 3 + 4, 0};
		}
		arrangement("straight-run", run, 20, 0, 20, "0-1", "1-2", "2-3", "3-4", "4-5", "5-6", "6-7", "7-8", "8-9", "9-10",
				"10-11");
		// Out along one and back along the other, joined at the near end.
		int[][] trails = new int[12][];
		for (int i = 0; i < 6; i++) {
			trails[i] = new int[] {60 - i * 12, -5};
			trails[6 + i] = new int[] {i * 12, 5};
		}
		arrangement("two-trails", trails, 30, 0, 38, "0-1", "1-2", "2-3", "3-4", "4-5", "6-7", "7-8", "8-9", "9-10",
				"10-11", "5-6", "4-7", "3-8", "2-9", "1-10", "0-11");
		int[][] grid = new int[16][];
		for (int i = 0; i < grid.length; i++) {
			grid[i] = new int[] {10 + i % 4 * 7, -10 + i / 4 * 7};
		}
		arrangement("grid", grid, 20, 0, 26, "0-1", "1-2", "2-3", "4-5", "5-6", "6-7", "8-9", "9-10", "10-11", "12-13",
				"13-14", "14-15", "0-4", "4-8", "8-12", "1-5", "5-9", "9-13", "2-6", "6-10", "10-14", "3-7", "7-11", "11-15");
		poleInTheMiddle();
		removal();
		script.run(client::stop);
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (TestWorld.isReady(client)) {
			script.tick();
		}
	}

	private void cluster() {
		int[][] poles = {{20, 0}, {23, 0}, {21, 2}, {24, 2}, {22, -2}, {25, -1}};
		String[] links = {"0-2", "0-4", "1-2", "1-3", "1-4", "1-5"};
		place(poles);
		check("cluster", links);
		picture("cluster", 22, 0, 9);
		// Those the rule gives stay, so the command has nothing to do.
		script.run(() -> client.player.connection.sendCommand("tetherline relink 64")).waitTicks(TICKS_TO_ARRIVE);
		check("cluster after the command to relink", links);
		clear();
		relinkByShorterDistance();
	}

	/** By the command as the player gives it, so also a test that the host of a world may. */
	private void relinkByShorterDistance() {
		place(new int[][] {{10, 0}, {25, 0}, {32, 0}});
		check("links of 15 and 7 blocks", "0-1", "1-2");
		linkDistance(8);
		check("they stay when the link distance becomes 8", "0-1", "1-2");
		script.run(() -> client.player.connection.sendCommand("tetherline relink 64")).waitTicks(TICKS_TO_ARRIVE);
		check("the long one goes with the command to relink", "1-2");
		linkDistance(config.linkDistance);
		script.run(() -> client.player.connection.sendCommand("tetherline relink 64")).waitTicks(TICKS_TO_ARRIVE);
		check("and comes back with the longer distance", "0-1", "1-2");
		clear();
	}

	private void linkDistance(int blocks) {
		script.run(() -> {
			config.linkDistance = blocks;
			config.save();
		}).waitTicks(TICKS_TO_ARRIVE);
	}

	private void poleInTheMiddle() {
		place(new int[][] {{10, 0}, {25, 0}});
		check("long link", "0-1");
		picture("long-link", 18, 0, 15);
		place(new int[][] {{18, 0}});
		check("a pole in the middle of it", "0-2", "1-2");
		picture("long-link-with-pole", 18, 0, 15);
		clear();
	}

	private void removal() {
		place(new int[][] {{4, 0}, {11, 0}, {18, 0}, {25, 0}, {32, 0}});
		check("trail", "0-1", "1-2", "2-3", "3-4");
		picture("trail", 18, 0, 20);
		script.run(() -> TestWorld.lookFrom(client, x(18), field.y(), z(2), x(18), field.y() + 0.5, z(0)))
				.waitTicks(TICKS_TO_ARRIVE);
		keyboard.press(InputConstants.KEY_J, 'j');
		script.waitFor("J removes the pole looked at", () -> !set().contains(placed.get(2)));
		check("trail without its middle", "0-1", "1-3", "3-4");
		picture("trail-without-middle", 18, 0, 20);
	}

	private void arrangement(String name, int[][] poles, int x, int z, int height, String... links) {
		place(poles);
		check(name, links);
		picture(name, x, z, height);
		clear();
	}

	/** J where the player stands, who looks over the heads of the poles so as not to look at one. */
	private void place(int[][] poles) {
		for (int[] pole : poles) {
			script.run(() -> TestWorld.lookFrom(client, x(pole[0]), field.y(), z(pole[1]), x(pole[0]), field.y() + 12.0,
					z(pole[1]) + 9.0)).waitTicks(TICKS_TO_ARRIVE);
			keyboard.press(InputConstants.KEY_J, 'j');
			script.run(() -> {
				int id = set().nextId() - 1;
				Script.check("J places a pole at " + pole[0] + ", " + pole[1], set().contains(id) && !placed.contains(id)
						&& set().position(id).equals(PolePosition.onFloor((int) Math.floor(x(pole[0])),
								(int) field.y() * 16, (int) Math.floor(z(pole[1])))));
				placed.add(id);
			});
		}
	}

	/** @param expected each as the numbers of two poles in the order of placing, the lower first */
	private void check(String what, String... expected) {
		script.run(() -> {
			Set<String> links = new TreeSet<>();
			set().forEachCell(cell -> set().forEachLinkIn(cell,
					(lower, higher) -> links.add(placed.indexOf(lower) + "-" + placed.indexOf(higher))));
			Tetherline.LOGGER.info("Self-test: {}: links {}", what, links);
			Script.check("links of: " + what, links.equals(new TreeSet<>(List.of(expected))));
		});
	}

	private void picture(String name, int x, int z, int height) {
		script.run(() -> {
			TestWorld.command(client, "gamemode spectator @s");
			client.gui.hud.toggle();
			TestWorld.lookFrom(client, x(x), field.y() + height, z(z) + height * 0.2, x(x), field.y(), z(z));
		}).waitTicks(TICKS_TO_ARRIVE).screenshot("links-" + name).run(() -> {
			client.gui.hud.toggle();
			TestWorld.command(client, "gamemode creative @s");
		}).waitTicks(TICKS_TO_SHOW);
	}

	private void clear() {
		script.run(() -> client.player.connection.sendCommand("tetherline clear all"))
				.waitFor("all poles are cleared", () -> set().poleCount() == 0).run(placed::clear);
	}

	private double x(int x) {
		return field.x(0) + x;
	}

	private double z(int z) {
		return field.z(0) + z;
	}

	private TetherSet set() {
		return world.tethers();
	}
}
