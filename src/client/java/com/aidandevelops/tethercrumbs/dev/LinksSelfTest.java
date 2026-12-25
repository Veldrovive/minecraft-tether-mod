package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_ARRIVE;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.mojang.blaze3d.platform.InputConstants;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.render.TetherStyle;

/**
 * Lays poles in the arrangements that decide whether the links look right, with the real keys, checks which links they
 * have, and takes a picture of each from above. Quits at the end.
 */
final class LinksSelfTest extends TrailSelfTest {
	/** Ids in the order in which the poles of an arrangement were placed, by which links are named. */
	private final List<Integer> placed = new ArrayList<>();

	LinksSelfTest(TetherWorld world, TetherActions actions) {
		super(world, actions);

		trail.make(script);
		use(TetherStyle.ROPE);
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
		clearing();
		removal();
		script.run(client::stop);
	}

	private void cluster() {
		int[][] poles = {{20, 0}, {23, 0}, {21, 2}, {24, 2}, {22, -2}, {25, -1}};
		String[] links = {"0-2", "0-4", "1-2", "1-3", "1-4", "1-5"};
		place(poles);
		check("cluster", links);
		picture("cluster", 22, 0, 9);
		// Those the rule gives stay, so the command has nothing to do.
		script.run(() -> client.player.connection.sendCommand("tethercrumbs relink 64")).waitTicks(TICKS_TO_ARRIVE);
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
		script.run(() -> client.player.connection.sendCommand("tethercrumbs relink 64")).waitTicks(TICKS_TO_ARRIVE);
		check("the long one goes with the command to relink", "1-2");
		linkDistance(config.linkDistance);
		script.run(() -> client.player.connection.sendCommand("tethercrumbs relink 64")).waitTicks(TICKS_TO_ARRIVE);
		check("and comes back with the longer distance", "0-1", "1-2");
		clear();
	}

	private void linkDistance(int blocks) {
		script.run(() -> change(settings -> settings.linkDistance = blocks)).waitTicks(TICKS_TO_ARRIVE);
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

	private void clearing() {
		place(new int[][] {{4, 0}, {11, 0}, {18, 0}});
		look(11.5, 0.5, 11.5, 12.0, 9.5);
		script.run(() -> client.player.connection.sendCommand("tethercrumbs clear 3"))
				.waitFor("the command clears the pole in the radius alone", () -> set().poleCount() == 2);
		check("the poles on both sides of a cleared one", "0-2");
		clear();
	}

	private void removal() {
		place(new int[][] {{4, 0}, {11, 0}, {18, 0}, {25, 0}, {32, 0}});
		check("trail", "0-1", "1-2", "2-3", "3-4");
		picture("trail", 18, 0, 20);
		look(18.5, 2.5, 18.5, 0.5, 0.5);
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
			look(pole[0] + 0.5, pole[1] + 0.5, pole[0] + 0.5, 12.0, pole[1] + 9.5);
			keyboard.press(InputConstants.KEY_J, 'j');
			script.run(() -> {
				int id = set().nextId() - 1;
				Script.check("J places a pole at " + pole[0] + ", " + pole[1], set().contains(id) && !placed.contains(id)
						&& set().position(id).equals(PolePosition.onFloor(trail.originX() + pole[0],
								(int) trail.y() * 16, trail.originZ() + pole[1])));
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
			TetherCrumbs.LOGGER.info("Self-test: {}: links {}", what, links);
			Script.check("links of: " + what, links.equals(new TreeSet<>(List.of(expected))));
		});
	}

	private void picture(String name, int x, int z, int height) {
		startViewing();
		look(x + 0.5, height, z + 0.5 + height * 0.2, x + 0.5, 0.0, z + 0.5);
		script.screenshot("links-" + name);
		stopViewing();
	}

	private void clear() {
		script.run(() -> client.player.connection.sendCommand("tethercrumbs clear all"))
				.waitFor("all poles are cleared", () -> set().poleCount() == 0).run(placed::clear);
	}
}
