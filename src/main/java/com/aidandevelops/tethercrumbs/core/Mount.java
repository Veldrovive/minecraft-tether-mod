package com.aidandevelops.tethercrumbs.core;

/** What a pole is fixed to, and with it the way it points: up from a floor, down from a ceiling, sideways from a wall. */
public enum Mount {
	FLOOR(0, 1, 0),
	CEILING(0, -1, 0),
	/** The walls are named after the way the pole points, away from the wall. */
	NORTH(0, 0, -1),
	SOUTH(0, 0, 1),
	WEST(-1, 0, 0),
	EAST(1, 0, 0);

	private static final Mount[] VALUES = values();

	/** The direction from the pole's base to its head. One of the three is 1 or -1, the others are 0. */
	public final int x;
	public final int y;
	public final int z;

	Mount(int x, int y, int z) {
		this.x = x;
		this.y = y;
		this.z = z;
	}

	static int count() {
		return VALUES.length;
	}

	static boolean isMount(int ordinal) {
		return ordinal >= 0 && ordinal < VALUES.length;
	}

	static Mount of(int ordinal) {
		return VALUES[ordinal];
	}
}
