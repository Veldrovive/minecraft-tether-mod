package com.aidandevelops.tethercrumbs.render;

import java.util.function.LongConsumer;

import com.aidandevelops.tethercrumbs.core.TetherCell;

/** The cells up to so many away from one in the middle, in every direction. */
final class CellBox {
	/** The range of a box without any cell. */
	static final int NOTHING = -1;

	private CellBox() {
	}

	static boolean contains(long centre, int range, long cell) {
		return Math.abs(TetherCell.x(cell) - TetherCell.x(centre)) <= range
				&& Math.abs(TetherCell.y(cell) - TetherCell.y(centre)) <= range
				&& Math.abs(TetherCell.z(cell) - TetherCell.z(centre)) <= range;
	}

	/** Visits the cells of a box that are not in another, which for a box that moved by one cell are a single layer. */
	static void forEachNew(long centre, int range, long oldCentre, int oldRange, LongConsumer action) {
		int centreZ = TetherCell.z(centre);
		int oldZ = TetherCell.z(oldCentre);
		for (int x = TetherCell.x(centre) - range; x <= TetherCell.x(centre) + range; x++) {
			for (int y = TetherCell.y(centre) - range; y <= TetherCell.y(centre) + range; y++) {
				if (Math.abs(x - TetherCell.x(oldCentre)) > oldRange || Math.abs(y - TetherCell.y(oldCentre)) > oldRange) {
					forEach(x, y, centreZ - range, centreZ + range, action);
				} else {
					forEach(x, y, centreZ - range, Math.min(centreZ + range, oldZ - oldRange - 1), action);
					forEach(x, y, Math.max(centreZ - range, oldZ + oldRange + 1), centreZ + range, action);
				}
			}
		}
	}

	private static void forEach(int x, int y, int fromZ, int toZ, LongConsumer action) {
		for (int z = fromZ; z <= toZ; z++) {
			action.accept(TetherCell.key(x, y, z));
		}
	}
}
