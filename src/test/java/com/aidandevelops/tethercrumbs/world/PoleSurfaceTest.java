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

	@Test
	void eachSideOfABlockHasItsMount() {
		put(Blocks.STONE.defaultBlockState());
		assertPlaces(PolePosition.onFloor(0, 16, 0), 2, 3, 2, 0.1, 1, 0.9);
		assertPlaces(new PolePosition(0, 0, 0, Mount.CEILING, 0), 2, -2, 2, 0.9, 0, 0.2);
		assertPlaces(new PolePosition(0, 12, 0, Mount.WEST, 0), -3, 1.5, 0.5, 0, 0.76, 0.1);
		assertPlaces(new PolePosition(0, 4, 0, Mount.EAST, 0), 3, 1.5, 0.5, 1, 0.28, 0.9);
		assertPlaces(new PolePosition(0, 0, 0, Mount.NORTH, 0), 0.5, 1.5, -3, 0.5, 0.01, 0);
		// At the upper edge the pole must not come to be beside the block above.
		assertPlaces(new PolePosition(0, 15, 0, Mount.SOUTH, 0), 0.5, 1.5, 3, 0.5, 0.99, 1);
	}

	@Test
	void theSameHoldsWhereCoordinatesAreNegative() {
		blocks.put(new BlockPos(-3, -5, -7), Blocks.STONE.defaultBlockState());
		assertPlaces(PolePosition.onFloor(-3, -64, -7), -4, -2, -8, -2.5, -4, -6.5);
		assertPlaces(new PolePosition(-3, -72, -7, Mount.WEST, 0), -5, -4.5, -6.5, -3, -4.5, -6.5);
		assertPlaces(new PolePosition(-3, -72, -7, Mount.EAST, 0), 0, -4.5, -6.5, -2, -4.5, -6.5);
		assertPlaces(new PolePosition(-3, -72, -7, Mount.NORTH, 0), -2.5, -4.5, -9, -2.5, -4.5, -7);
		assertPlaces(new PolePosition(-3, -72, -7, Mount.SOUTH, 0), -2.5, -4.5, -4, -2.5, -4.5, -6);
	}

	@Test
	void aSlabIsFixedToWhereItEnds() {
		put(Blocks.STONE_SLAB.defaultBlockState());
		assertPlaces(PolePosition.onFloor(0, 8, 0), 2, 2, 2, 0.5, 0.5, 0.5);
		put(Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
		assertPlaces(new PolePosition(0, 8, 0, Mount.CEILING, 0), 2, -2, 2, 0.5, 0.5, 0.5);
	}

	@Test
	void aPaneAndAFenceCarryAPoleOnTheirOwnSides() {
		put(Blocks.GLASS_PANE.defaultBlockState().setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true));
		assertPlaces(new PolePosition(0, 8, 0, Mount.WEST, 7), -2, 0.5, 0.5, 0.4, 0.5, 0.5);
		assertPlaces(new PolePosition(0, 8, 0, Mount.EAST, 7), 3, 0.5, 0.5, 0.6, 0.5, 0.5);
		put(Blocks.OAK_FENCE.defaultBlockState());
		assertPlaces(new PolePosition(0, 8, 0, Mount.NORTH, 6), 0.5, 0.5, -2, 0.5, 0.5, 0.4);
		assertPlaces(new PolePosition(0, 8, 0, Mount.SOUTH, 6), 0.5, 0.5, 3, 0.5, 0.5, 0.6);
		// The game's outline of an arm is as wide as the post, though it is drawn a sixteenth thinner on each side.
		put(Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.EAST, true));
		assertPlaces(new PolePosition(0, 13, 0, Mount.NORTH, 6), 0.8, 0.85, -2, 0.8, 0.85, 0.4);
	}

	/** Nobody can jump over a fence, but it is not seen to be higher than it is. */
	@Test
	void theTopOfAFenceIsWhereItIsSeen() {
		put(Blocks.OAK_FENCE.defaultBlockState());
		assertPlaces(PolePosition.onFloor(0, 16, 0), 1.5, 3, 0.5, 0.5, 1, 0.5);
		blocks.put(new BlockPos(0, 1, 2), Blocks.STONE.defaultBlockState());
		assertPlaces(new PolePosition(0, 20, 2, Mount.NORTH, 0), 0.5, 1.25, -1.5, 0.5, 1.25, 2);
	}

	@Test
	void eachStepOfStairsCarriesAPole() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			put(Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing));
			double lowX = 0.5 - facing.getStepX() * 0.25;
			double lowZ = 0.5 - facing.getStepZ() * 0.25;
			assertPlaces(PolePosition.onFloor(0, 8, 0), lowX, 2, lowZ, lowX, 0.5, lowZ);
			double highX = 0.5 + facing.getStepX() * 0.25;
			double highZ = 0.5 + facing.getStepZ() * 0.25;
			assertPlaces(PolePosition.onFloor(0, 16, 0), highX, 2, highZ, highX, 1, highZ);
			// The upper half of the side, which ends in the middle of the block.
			boolean alongX = facing.getStepX() != 0;
			PolePosition side = new PolePosition(0, 12, 0, alongX ? Mount.NORTH : Mount.WEST, 0);
			assertPlaces(side, alongX ? highX : -2, 0.75, alongX ? -2 : highZ, alongX ? highX : 0, 0.75, alongX ? 0 : highZ);
		}
	}

	@Test
	void whatHasNoCollisionIsLookedThrough() {
		blocks.put(new BlockPos(0, 1, 0), Blocks.SHORT_GRASS.defaultBlockState());
		blocks.put(new BlockPos(0, 2, 0), Blocks.WATER.defaultBlockState());
		put(Blocks.GRASS_BLOCK.defaultBlockState());
		assertPlaces(PolePosition.onFloor(0, 16, 0), 0.5, 3.5, 0.5, 0.5, 1, 0.5);
	}

	@Test
	void nothingIsFoundBeyondReachOrFromInsideABlock() {
		put(Blocks.STONE.defaultBlockState());
		assertNull(look(0.5, 5.6, 0.5, 0.5, 1, 0.5));
		assertEquals(PolePosition.onFloor(0, 16, 0), look(0.5, 5.4, 0.5, 0.5, 1, 0.5));
		assertNull(look(0.5, 0.5, 0.5, 0.5, 3, 0.5));
		assertNull(look(5, 5, 5, 6, 6, 6));
	}

	@Test
	void aPoleIsHeldOnlyByASurfaceBehindItThatFacesItsWay() {
		put(Blocks.STONE.defaultBlockState());
		// In the air, before the wall and beside it.
		assertFalse(PoleSurface.holds(level, new PolePosition(-1, 8, 0, Mount.WEST, 0)));
		assertFalse(PoleSurface.holds(level, new PolePosition(0, 24, 0, Mount.WEST, 0)));
		assertFalse(PoleSurface.holds(level, new PolePosition(0, 8, 1, Mount.WEST, 0)));
		// On the right plane, but pointing into the block.
		assertFalse(PoleSurface.holds(level, new PolePosition(-1, 8, 0, Mount.EAST, 0)));
		assertFalse(PoleSurface.holds(level, new PolePosition(0, 16, 0, Mount.CEILING, 0)));
		assertFalse(PoleSurface.holds(level, PolePosition.onFloor(0, 0, 0)));
		// Inside the block.
		assertFalse(PoleSurface.holds(level, new PolePosition(0, 8, 0, Mount.WEST, 7)));
		assertFalse(PoleSurface.holds(level, PolePosition.onFloor(0, 8, 0)));
	}

	@Test
	void aSurfaceMayBeAnEighthOfABlockBehind() {
		put(Blocks.STONE.defaultBlockState());
		assertTrue(PoleSurface.holds(level, PolePosition.onFloor(0, 17, 0)));
		assertFalse(PoleSurface.holds(level, PolePosition.onFloor(0, 19, 0)));
		assertTrue(PoleSurface.holds(level, new PolePosition(-1, 8, 0, Mount.WEST, 15)));
		assertFalse(PoleSurface.holds(level, new PolePosition(-1, 8, 0, Mount.WEST, 13)));
	}
}
