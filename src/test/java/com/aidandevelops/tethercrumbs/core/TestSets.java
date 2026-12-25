package com.aidandevelops.tethercrumbs.core;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.Random;
import java.util.UUID;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;

/** Shorthand and generators shared by the tests. */
public final class TestSets {
	public static final SightTest CLEAR = (ax, ay, az, bx, by, bz) -> true;
	public static final SightTest NO_SIGHT = (ax, ay, az, bx, by, bz) -> false;
	static final SightTest ONLY_TO_HUB = (ax, ay, az, bx, by, bz) -> ay > 5 || by > 5;

	public static final UUID ALEX = new UUID(0x1234_5678_9ABC_DEF0L, -2);
	public static final UUID STEVE = new UUID(-1, 3);

	private TestSets() {
	}

	/** A wall over the whole plane at this x. */
	public static SightTest wallAt(double wallX) {
		return (ax, ay, az, bx, by, bz) -> ax < wallX == bx < wallX;
	}

	public static Placement.Placed place(TetherSet set, int x, int y, int z, boolean anchor, TetherRules rules) {
		return assertInstanceOf(Placement.Placed.class, set.place(PolePosition.onFloor(x, y * 16, z), anchor, rules,
				CLEAR));
	}

	/** Places at ground level under the default rules with nothing in the way. */
	static int pole(TetherSet set, int x, int z) {
		return place(set, x, 0, z, false, TetherRules.DEFAULT).id();
	}

	static int anchor(TetherSet set, int x, int z) {
		return place(set, x, 0, z, true, TetherRules.DEFAULT).id();
	}

	/**
	 * 225 poles, and one above that alone they can see, so nothing but the limit of the file format stands against a link of
	 * each with it. It has as many as that allows.
	 */
	public static TetherSet hub() {
		TetherSet set = new TetherSet();
		for (int i = 0; i < 225; i++) {
			set.place(PolePosition.onFloor(i % 15, 0, i / 15), false, TetherRules.DEFAULT, ONLY_TO_HUB);
		}
		set.place(PolePosition.onFloor(7, 5 * 16, 7), false, TetherRules.DEFAULT, ONLY_TO_HUB);
		set.relink(7, 5, 7, 1, TetherRules.DEFAULT, ONLY_TO_HUB);
		return set;
	}

	static IntList ids(TetherSet set) {
		IntArrayList ids = new IntArrayList();
		set.forEachCell(cell -> set.forEachPoleIn(cell, ids::add));
		return ids;
	}

	/** Around the origin, on any mount and with any inset. */
	public static PolePosition anyPosition(Random random, int size) {
		Mount mount = Mount.of(random.nextInt(Mount.count()));
		return new PolePosition(random.nextInt(size) - size / 2, random.nextInt(size * 16) - size * 8,
				random.nextInt(size) - size / 2, mount, mount.isWall() ? random.nextInt(PolePosition.MAX_INSET + 1) : 0);
	}

	/**
	 * A plausible big world: from each of many bases (an anchor in a cluster of poles) winding trails lead away, all
	 * spread widely enough for most trails to stay apart.
	 */
	public static TetherSet world(int poles, long seed) {
		Random random = new Random(seed);
		TetherSet set = new TetherSet();
		while (set.poleCount() < poles) {
			int baseX = random.nextInt(20_000) - 10_000;
			int baseZ = random.nextInt(20_000) - 10_000;
			set.place(PolePosition.onFloor(baseX, 64 * 16, baseZ), true, TetherRules.DEFAULT, CLEAR);
			for (int i = 0; i < 100 && set.poleCount() < poles; i++) {
				set.place(PolePosition.onFloor(baseX + random.nextInt(60) - 30, 64 * 16 + random.nextInt(160), baseZ + random.nextInt(60) - 30),
						false, TetherRules.DEFAULT, CLEAR);
			}
			for (int trail = 0; trail < 3; trail++) {
				double x = baseX;
				double y = 64;
				double z = baseZ;
				double heading = random.nextDouble() * 2 * Math.PI;
				for (int i = 0; i < 300 && set.poleCount() < poles; i++) {
					heading += random.nextGaussian() * 0.2;
					x += Math.cos(heading) * 12;
					y += random.nextGaussian() * 2;
					z += Math.sin(heading) * 12;
					set.place(PolePosition.onFloor((int) Math.floor(x), (int) Math.floor(y * 16), (int) Math.floor(z)), false,
							TetherRules.DEFAULT, CLEAR);
				}
			}
		}
		return set;
	}
}
