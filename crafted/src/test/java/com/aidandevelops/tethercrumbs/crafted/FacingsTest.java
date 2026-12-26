package com.aidandevelops.tethercrumbs.crafted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;

class FacingsTest {
	@Test
	void aFacingIsTheMountThatPointsTheSameWay() {
		for (Direction facing : Direction.values()) {
			Mount mount = Facings.mount(facing);
			assertEquals(new BlockPos(facing.getStepX(), facing.getStepY(), facing.getStepZ()),
					new BlockPos(mount.x, mount.y, mount.z));
			assertEquals(facing, Facings.facing(mount));
		}
	}

	@Test
	void aCellAndAFacingAreAPositionAndBack() {
		BlockPos cell = new BlockPos(-17, -3, 32);
		for (Direction facing : Direction.values()) {
			PolePosition position = Facings.position(cell, facing);
			assertTrue(position.isOnGrid());
			assertEquals(cell, Facings.cell(position));
			assertEquals(facing, Facings.facing(position.mount()));
		}
	}
}
