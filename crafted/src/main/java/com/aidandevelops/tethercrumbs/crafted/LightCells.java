package com.aidandevelops.tethercrumbs.crafted;

import net.minecraft.core.BlockPos;

/** The blocks of a world as far as {@link LineLights} looks at them. Where nothing may be changed, no cell is any of this. */
interface LightCells {
	/** Whether there is a line's light. */
	boolean isLight(BlockPos cell);

	/** Whether a line's light can be there: there is one, or nothing but air. */
	boolean hasRoom(BlockPos cell);

	/** Puts a light where there is room, or takes the one that is there away. */
	void set(BlockPos cell, boolean light);
}
