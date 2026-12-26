package com.aidandevelops.tethercrumbs.crafted;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;

/** The way a pole points, as the game says it and as the set of tethers does. */
final class Facings {
	private Facings() {
	}

	static Mount mount(Direction facing) {
		return switch (facing) {
			case UP -> Mount.FLOOR;
			case DOWN -> Mount.CEILING;
			case NORTH -> Mount.NORTH;
			case SOUTH -> Mount.SOUTH;
			case WEST -> Mount.WEST;
			case EAST -> Mount.EAST;
		};
	}

	static Direction facing(Mount mount) {
		return switch (mount) {
			case FLOOR -> Direction.UP;
			case CEILING -> Direction.DOWN;
			case NORTH -> Direction.NORTH;
			case SOUTH -> Direction.SOUTH;
			case WEST -> Direction.WEST;
			case EAST -> Direction.EAST;
		};
	}

	static PolePosition position(BlockPos cell, Direction facing) {
		return PolePosition.inCell(cell.getX(), cell.getY(), cell.getZ(), mount(facing));
	}

	static BlockPos cell(PolePosition position) {
		return new BlockPos(position.cellX(), position.cellY(), position.cellZ());
	}
}
