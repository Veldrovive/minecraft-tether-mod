package com.aidandevelops.tethercrumbs.world;

import net.minecraft.util.Mth;

import com.aidandevelops.tethercrumbs.core.PolePosition;

/** Where a pole stands that someone places at their feet. */
final class PoleFloor {
	/** How far below someone in the air or swimming a pole looks for a floor, in blocks. */
	static final double MAX_DROP = 4.0;

	@FunctionalInterface
	interface FloorFinder {
		/** Height of the first floor straight below a point, or NaN if there is none within {@code maxDrop}. */
		double floorBelow(double x, double y, double z, double maxDrop);
	}

	private PoleFloor() {
	}

	/** The position for someone whose feet are at a point: on the floor in their block column, else at their feet. */
	static PolePosition under(double x, double feetY, double z, FloorFinder floors) {
		int blockX = Mth.floor(x);
		int blockZ = Mth.floor(z);
		double floor = floors.floorBelow(blockX + 0.5, feetY, blockZ + 0.5, MAX_DROP);
		return PolePosition.onFloor(blockX, (int) Math.round((Double.isNaN(floor) ? feetY : floor) * 16.0), blockZ);
	}
}
