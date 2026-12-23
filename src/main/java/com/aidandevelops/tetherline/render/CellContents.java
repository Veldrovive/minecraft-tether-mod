package com.aidandevelops.tetherline.render;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** What one cell of the world holds. A link belongs to the cell its first pole is in and may reach out of it. */
public record CellContents(List<Pole> poles, List<Link> links) {
	/** Edge of a cell, in blocks. */
	public static final int SIZE = 32;

	/** Key of the cell a position is in: the cell's coordinates, packed like a block position. */
	public static long keyAt(double x, double y, double z) {
		return BlockPos.asLong(coordinate(x), coordinate(y), coordinate(z));
	}

	static int coordinate(double blocks) {
		return Mth.floor(blocks / SIZE);
	}
}
