package com.aidandevelops.tethercrumbs.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;

/** With the game's own blocks, each at the origin unless it says otherwise. */
class PoleSurfaceTest {
	private static final double REACH = 4.5;

	private final Map<BlockPos, BlockState> blocks = new HashMap<>();
	private final BlockGetter level = new BlockGetter() {
		@Override
		public BlockEntity getBlockEntity(BlockPos position) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos position) {
			return blocks.getOrDefault(position, Blocks.AIR.defaultBlockState());
		}

		@Override
		public FluidState getFluidState(BlockPos position) {
			return getBlockState(position).getFluidState();
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public int getMinY() {
			return -64;
		}
	};

	@BeforeAll
	static void loadBlocks() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private void put(BlockState state) {
		blocks.put(BlockPos.ZERO, state);
	}

	private PolePosition look(double x, double y, double z, double targetX, double targetY, double targetZ) {
		Vec3 eye = new Vec3(x, y, z);
		return PoleSurface.lookedAt(level, eye, new Vec3(targetX, targetY, targetZ).subtract(eye).normalize(), REACH);
	}

	/** Looks from outside at a point on a block, and expects a pole that the server would let stand there. */
	private void assertPlaces(PolePosition expected, double x, double y, double z, double targetX, double targetY,
			double targetZ) {
		assertEquals(expected, look(x, y, z, targetX, targetY, targetZ));
		assertTrue(PoleSurface.holds(level, expected), expected.toString());
	}

	private static PolePosition cell(int x, int y, int z, Mount mount) {
		return PolePosition.inCell(x, y, z, mount);
	}

	@Test
	void eachSideOfABlockHasItsMountAndTheCellBeforeIt() {
		put(Blocks.STONE.defaultBlockState());
		assertPlaces(cell(0, 1, 0, Mount.FLOOR), 2, 3, 2, 0.1, 1, 0.9);
		assertPlaces(cell(0, -1, 0, Mount.CEILING), 2, -2, 2, 0.9, 0, 0.2);
		// At whatever height the wall is looked at.
		assertPlaces(cell(-1, 0, 0, Mount.WEST), -3, 1.5, 0.5, 0, 0.76, 0.1);
		assertPlaces(cell(1, 0, 0, Mount.EAST), 3, 1.5, 0.5, 1, 0.28, 0.9);
		assertPlaces(cell(0, 0, -1, Mount.NORTH), 0.5, 1.5, -3, 0.5, 0.01, 0);
		assertPlaces(cell(0, 0, 1, Mount.SOUTH), 0.5, 1.5, 3, 0.5, 0.99, 1);
	}

	@Test
	void theSameHoldsWhereCoordinatesAreNegative() {
		blocks.put(new BlockPos(-3, -5, -7), Blocks.STONE.defaultBlockState());
		assertPlaces(cell(-3, -4, -7, Mount.FLOOR), -4, -2, -8, -2.5, -4, -6.5);
		assertPlaces(cell(-4, -5, -7, Mount.WEST), -5, -4.5, -6.5, -3, -4.5, -6.5);
		assertPlaces(cell(-2, -5, -7, Mount.EAST), 0, -4.5, -6.5, -2, -4.5, -6.5);
		assertPlaces(cell(-3, -5, -8, Mount.NORTH), -2.5, -4.5, -9, -2.5, -4.5, -7);
		assertPlaces(cell(-3, -5, -6, Mount.SOUTH), -2.5, -4.5, -4, -2.5, -4.5, -6);
	}

	/** The pole stands off what does not fill its block. */
	@Test
	void aPartialBlockHasTheSameCellsAroundIt() {
		put(Blocks.STONE_SLAB.defaultBlockState());
		assertPlaces(cell(0, 1, 0, Mount.FLOOR), 2, 2, 2, 0.5, 0.5, 0.5);
		put(Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
		assertPlaces(cell(0, -1, 0, Mount.CEILING), 2, -2, 2, 0.5, 0.5, 0.5);
		put(Blocks.GLASS_PANE.defaultBlockState().setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true));
		assertPlaces(cell(-1, 0, 0, Mount.WEST), -2, 0.5, 0.5, 0.4, 0.5, 0.5);
		assertPlaces(cell(1, 0, 0, Mount.EAST), 3, 0.5, 0.5, 0.6, 0.5, 0.5);
		put(Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.EAST, true));
		assertPlaces(cell(0, 0, -1, Mount.NORTH), 0.8, 0.85, -2, 0.8, 0.85, 0.4);
		assertPlaces(cell(0, 0, 1, Mount.SOUTH), 0.5, 0.5, 3, 0.5, 0.5, 0.6);
	}

	/** Nobody can jump over a fence, but it is not seen to be higher than it is. */
	@Test
	void theTopOfAFenceIsWhereItIsSeen() {
		put(Blocks.OAK_FENCE.defaultBlockState());
		assertPlaces(cell(0, 1, 0, Mount.FLOOR), 1.5, 3, 0.5, 0.5, 1, 0.5);
		blocks.put(new BlockPos(0, 1, 2), Blocks.STONE.defaultBlockState());
		assertPlaces(cell(0, 1, 1, Mount.NORTH), 0.5, 1.25, -1.5, 0.5, 1.25, 2);
	}

	@Test
	void bothStepsOfStairsLeadToTheCellAbove() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			put(Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing));
			double lowX = 0.5 - facing.getStepX() * 0.25;
			double lowZ = 0.5 - facing.getStepZ() * 0.25;
			assertPlaces(cell(0, 1, 0, Mount.FLOOR), lowX, 2, lowZ, lowX, 0.5, lowZ);
			double highX = 0.5 + facing.getStepX() * 0.25;
			double highZ = 0.5 + facing.getStepZ() * 0.25;
			assertPlaces(cell(0, 1, 0, Mount.FLOOR), highX, 2, highZ, highX, 1, highZ);
		}
	}

	@Test
	void whatHasNoCollisionIsLookedThrough() {
		blocks.put(new BlockPos(0, 1, 0), Blocks.SHORT_GRASS.defaultBlockState());
		blocks.put(new BlockPos(0, 2, 0), Blocks.WATER.defaultBlockState());
		put(Blocks.GRASS_BLOCK.defaultBlockState());
		assertPlaces(cell(0, 1, 0, Mount.FLOOR), 0.5, 3.5, 0.5, 0.5, 1, 0.5);
	}

	@Test
	void nothingIsFoundBeyondReachOrFromInsideABlock() {
		put(Blocks.STONE.defaultBlockState());
		assertNull(look(0.5, 5.6, 0.5, 0.5, 1, 0.5));
		assertEquals(cell(0, 1, 0, Mount.FLOOR), look(0.5, 5.4, 0.5, 0.5, 1, 0.5));
		assertNull(look(0.5, 0.5, 0.5, 0.5, 3, 0.5));
		assertNull(look(5, 5, 5, 6, 6, 6));
	}

	@Test
	void aPoleIsHeldOnlyByABlockWithCollisionBehindIt() {
		put(Blocks.STONE.defaultBlockState());
		assertTrue(PoleSurface.holds(level, cell(-1, 0, 0, Mount.WEST)));
		// In the air, beside the wall, and with the block before it and not behind.
		assertFalse(PoleSurface.holds(level, cell(-2, 0, 0, Mount.WEST)));
		assertFalse(PoleSurface.holds(level, cell(-1, 1, 0, Mount.WEST)));
		assertFalse(PoleSurface.holds(level, cell(-1, 0, 1, Mount.WEST)));
		assertFalse(PoleSurface.holds(level, cell(-1, 0, 0, Mount.EAST)));
		assertFalse(PoleSurface.holds(level, cell(0, 1, 0, Mount.CEILING)));
		put(Blocks.TORCH.defaultBlockState());
		assertFalse(PoleSurface.holds(level, cell(0, 1, 0, Mount.FLOOR)));
	}

	/** Such as a client of another kind could ask for. */
	@Test
	void aPlaceOffTheGridHoldsNoPole() {
		put(Blocks.STONE.defaultBlockState());
		assertTrue(PoleSurface.holds(level, new PolePosition(0, 8, 0, Mount.WEST, 0)));
		assertFalse(PoleSurface.holds(level, new PolePosition(0, 9, 0, Mount.WEST, 0)));
		assertTrue(PoleSurface.holds(level, PolePosition.onFloor(0, 16, 0)));
		assertFalse(PoleSurface.holds(level, PolePosition.onFloor(0, 17, 0)));
		blocks.put(new BlockPos(1, 0, 0), Blocks.STONE.defaultBlockState());
		assertFalse(PoleSurface.holds(level, new PolePosition(0, 8, 0, Mount.WEST, 7)));
	}
}
