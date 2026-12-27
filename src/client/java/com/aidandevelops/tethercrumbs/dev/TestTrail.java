package com.aidandevelops.tethercrumbs.dev;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.network.TetherPayloads;
import com.aidandevelops.tethercrumbs.world.BlockSight;

/**
 * A level field made in a throwaway save, with a trail of poles that the player lays on it through the code the keys
 * use. The self-tests that play the mod start from it.
 */
final class TestTrail {
	/** For a teleport to reach the client, the player to settle and the next connection check. */
	static final int TICKS_TO_ARRIVE = 25;
	/** For an action to show: an answer from the server, a check, a mesh, a recomputation. */
	static final int TICKS_TO_SHOW = 10;
	/** After entering a dimension. */
	static final int TICKS_FOR_CHUNKS = 300;

	/** Where the poles go, relative to the field's origin: each in reach of the next only, winding along x. */
	private static final int[][] POLES = {{0, 0}, {9, 3}, {18, -2}, {27, 4}, {36, 0}, {45, 5}};
	static final int POLE_COUNT = POLES.length;
	static final int LAST = POLE_COUNT - 1;

	/** The field, relative to its origin. It goes on past the last pole for walking out of range. */
	private static final int MIN_X = -10;
	private static final int MAX_X = 75;
	private static final int MIN_Z = -14;
	private static final int MAX_Z = 18;
	private static final int CLEARANCE = 22;
	/** As many layers of the field as the game fills in one command. */
	private static final int LAYERS_PER_FILL = 11;
	/** The wall that can be built across the field: blocks from the last pole. */
	private static final int WALL_AT = 5;
	private static final int WALL_HEIGHT = 5;
	private static final int BEHIND_WALL = 8;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	private final TetherActions actions;
	private final int[] ids = new int[POLE_COUNT];
	private int originX;
	private int originY;
	private int originZ;

	TestTrail(TetherWorld world, TetherActions actions) {
		this.world = world;
		this.actions = actions;
	}

	/** Levels the field where the player is. */
	void make(Script script) {
		script.run(() -> {
			TestWorld.fixConditions(client);
			TestWorld.command(client, "gamemode creative @s");
		}).waitTicks(TICKS_FOR_CHUNKS).run(this::levelField).waitTicks(TICKS_TO_ARRIVE);
	}

	/** The corner of the field that places are relative to, as another game can be told it. */
	String origin() {
		return originX + " " + originY + " " + originZ;
	}

	/** Goes by the field that another player has levelled, instead of making one. */
	void useField(String origin) {
		String[] corner = origin.split(" ");
		originX = Integer.parseInt(corner[0]);
		originY = Integer.parseInt(corner[1]);
		originZ = Integer.parseInt(corner[2]);
	}

	/** Levels the field and lays the trail, the first pole an anchor. */
	void lay(Script script) {
		make(script);
		for (int i = 0; i < POLE_COUNT; i++) {
			int pole = i;
			script.run(() -> {
				// Back along the trail, over the heads of the poles so as not to look at one.
				TestWorld.lookFrom(client, x(pole), y(), z(pole), x(pole) - 9.0, y() + 1.6, z(pole));
			}).waitTicks(TICKS_TO_ARRIVE).waitFor("arrives where pole " + pole + " goes", () -> isPlayerAt(pole)).run(() -> {
				if (pole == 0) {
					actions.placeOrSwitchAnchor(client.player);
				} else {
					actions.placeOrRemoveTether(client.player);
				}
			}).waitTicks(TICKS_TO_SHOW)
					.run(() -> ids[pole] = world.tethers().nearestPoles(x(pole), y(), z(pole), 1.0, 1).getInt(0));
		}
		script.run(() -> {
			TetherSet set = world.tethers();
			Script.check("a pole for every placement", set.poleCount() == POLE_COUNT);
			Script.check("the trail is linked", set.linkCount() == LAST);
			Script.check("the anchor is an anchor", set.isAnchor(ids[0]) && set.distance(ids[0]) == 0.0);
			Script.check("the whole trail reaches it", set.distance(ids[LAST]) < TetherSet.UNREACHABLE);
		});
	}

	private boolean isPlayerAt(int pole) {
		return client.player.position().distanceTo(new Vec3(x(pole), y(), z(pole))) < 0.1;
	}

	private void levelField() {
		Script.check("starts without tethers", world.tethers() != null && world.tethers().poleCount() == 0);
		originX = client.player.blockPosition().getX();
		originZ = client.player.blockPosition().getZ();
		originY = (int) TestWorld.groundY(client.level, originX, originZ, client.player.getY());
		for (int bottom = 0; bottom < CLEARANCE; bottom += LAYERS_PER_FILL) {
			fill(MIN_X, bottom, MIN_Z, MAX_X, bottom + LAYERS_PER_FILL - 1, MAX_Z, "air");
		}
		fill(MIN_X, -1, MIN_Z, MAX_X, -1, MAX_Z, "grass_block");
	}

	/** Whatever the player looks at. */
	void removePoleAtFeet() {
		remove(poleAtFeet());
	}

	int poleAtFeet() {
		return world.tethers().nearestPoles(client.player.getX(), client.player.getY(), client.player.getZ(), 1.0, 1)
				.getInt(0);
	}

	/** Without looking at the pole. Where the server keeps the tethers it is gone a moment later. */
	void remove(int pole) {
		if (world.keptByServer()) {
			ClientPlayNetworking.send(new TetherPayloads.Remove(pole));
		} else {
			world.tethers().remove(pole, world.rules(), new BlockSight(world.level()));
		}
	}

	/** Goes some blocks past the last pole and looks back at it. */
	void standPastLast(Script script, int distance) {
		script.run(() -> TestWorld.lookFrom(client, x(LAST) + distance, y(), z(LAST), x(LAST), y() + 0.9, z(LAST)))
				.waitTicks(TICKS_TO_ARRIVE);
	}

	/** Builds a wall across the field past the last pole and goes behind it. */
	void standBehindWall(Script script) {
		script.run(() -> fillWall("stone_bricks"));
		standPastLast(script, BEHIND_WALL);
	}

	void removeWall() {
		fillWall("air");
	}

	private void fillWall(String block) {
		int x = POLES[LAST][0] + WALL_AT;
		fill(x, 0, MIN_Z, x, WALL_HEIGHT - 1, MAX_Z, block);
	}

	/** Fills a box given relative to the field's origin, which is the first pole. */
	void fill(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, String block) {
		TestWorld.command(client, "fill %d %d %d %d %d %d %s".formatted(originX + minX, originY + minY, originZ + minZ,
				originX + maxX, originY + maxY, originZ + maxZ, block));
	}

	/** Goes to the Nether, waits for its tethers, and comes back to where the wall can be. */
	void visitNether(Script script, Runnable inNether) {
		script.run(() -> TestWorld.command(client, "execute in minecraft:the_nether run tp @s 0.5 100 0.5"))
				.waitFor("the nether has its own, empty set", () -> client.level.dimension() == Level.NETHER
						&& world.tethers() != null && world.tethers().poleCount() == 0)
				.waitTicks(TICKS_TO_SHOW).run(inNether)
				.run(() -> TestWorld.command(client, "execute in minecraft:overworld run tp @s %.2f %.2f %.2f"
						.formatted(x(LAST) + BEHIND_WALL, y(), z(LAST))));
	}

	int id(int pole) {
		return ids[pole];
	}

	/** West edge of the block that the first pole is on. */
	int originX() {
		return originX;
	}

	/** North edge of the block that the first pole is on. */
	int originZ() {
		return originZ;
	}

	double x(int pole) {
		return originX + POLES[pole][0] + 0.5;
	}

	/** Height of the field, on which all poles stand. */
	double y() {
		return originY;
	}

	double z(int pole) {
		return originZ + POLES[pole][1] + 0.5;
	}
}
