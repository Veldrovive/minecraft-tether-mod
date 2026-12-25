package com.aidandevelops.tethercrumbs.render;

import java.util.function.Supplier;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.core.TetherCell;

/**
 * Keeps a mistake in a mesh from ending the game: what cannot be built is not drawn. The log tells of it once, not in
 * every frame or each time it is tried again.
 */
final class MeshGuard {
	private final LongSet failedCells = new LongOpenHashSet();
	private boolean playerRibbonFailed;

	/** @return null if it failed */
	@Nullable CellGeometry build(long cell, Supplier<CellGeometry> geometry) {
		try {
			return geometry.get();
		} catch (RuntimeException e) {
			if (failedCells.add(cell)) {
				TetherCrumbs.LOGGER.error("Cannot draw the poles and lines around {} {} {}", TetherCell.x(cell) * TetherCell.SIZE,
						TetherCell.y(cell) * TetherCell.SIZE, TetherCell.z(cell) * TetherCell.SIZE, e);
			}
			return null;
		}
	}

	/** @return whether the ribbon to the player was written */
	boolean writePlayerRibbon(Runnable write) {
		try {
			write.run();
			return true;
		} catch (RuntimeException e) {
			if (!playerRibbonFailed) {
				playerRibbonFailed = true;
				TetherCrumbs.LOGGER.error("Cannot draw the line to the player", e);
			}
			return false;
		}
	}
}
