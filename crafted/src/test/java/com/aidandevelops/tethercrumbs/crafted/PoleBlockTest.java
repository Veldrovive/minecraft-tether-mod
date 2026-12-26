package com.aidandevelops.tethercrumbs.crafted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.PoleKinds;

/** With the game's own blocks around a pole at the origin. */
class PoleBlockTest {
	private static final BlockPos CELL = BlockPos.ZERO;

	private final Map<BlockPos, BlockState> blocks = new HashMap<>();
	/** A level that knows its blocks and nothing else. */
	private final LevelReader level = (LevelReader) Proxy.newProxyInstance(getClass().getClassLoader(),
			new Class<?>[] {LevelReader.class}, (proxy, method, arguments) -> {
				if (method.getName().equals("getBlockState")) {
					return blocks.getOrDefault((BlockPos) arguments[0], Blocks.AIR.defaultBlockState());
				}
				return InvocationHandler.invokeDefault(proxy, method, arguments);
			});

	@BeforeAll
	static void fillRegistries() throws ReflectiveOperationException {
		GameRegistries.fill();
	}

	private static BlockState pole(Direction facing) {
		return CraftedBlocks.TORCH_TETHER.defaultBlockState().setValue(PoleBlock.FACING, facing);
	}

	private boolean stands(Direction facing, BlockState behind) {
		blocks.clear();
		blocks.put(CELL.relative(facing.getOpposite()), behind);
		return pole(facing).canSurvive(level, CELL);
	}

	@Test
	void aPoleStandsOnlyOnWhatItIsFixedTo() {
		for (Direction facing : Direction.values()) {
			assertTrue(stands(facing, Blocks.STONE.defaultBlockState()), facing.toString());
			assertFalse(stands(facing, Blocks.AIR.defaultBlockState()), facing.toString());
			blocks.clear();
			blocks.put(CELL.relative(facing), Blocks.STONE.defaultBlockState());
			assertFalse(pole(facing).canSurvive(level, CELL), "the block it points to does not hold it: " + facing);
		}
	}

	/** As a torch does on a fence, a lantern under one, and neither at its side. */
	@Test
	void theMiddleIsEnoughForAFloorAndACeilingButNotForAWall() {
		BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
		assertTrue(stands(Direction.UP, fence));
		assertTrue(stands(Direction.DOWN, fence));
		assertFalse(stands(Direction.NORTH, fence));
		BlockState slab = Blocks.STONE_SLAB.defaultBlockState();
		assertFalse(stands(Direction.UP, slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM)));
		assertTrue(stands(Direction.DOWN, slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM)));
	}

	@Test
	void itGoesWhenItsSupportDoesAndNotForAnotherNeighbour() {
		blocks.put(CELL.west(), Blocks.STONE.defaultBlockState());
		BlockState state = pole(Direction.EAST);
		assertSame(state, update(state, Direction.WEST));
		blocks.clear();
		assertSame(state, update(state, Direction.DOWN));
		assertTrue(update(state, Direction.WEST).isAir());
	}

	private BlockState update(BlockState state, Direction side) {
		return state.updateShape(level, null, CELL, side, CELL.relative(side), Blocks.AIR.defaultBlockState(), null);
	}

	@Test
	void theBlocksAreAsDesigned() {
		for (PoleBlock block : List.of(CraftedBlocks.TETHER, CraftedBlocks.TORCH_TETHER)) {
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				assertEquals(block == CraftedBlocks.TORCH_TETHER ? 14 : 0, state.getLightEmission());
				assertEquals(RenderShape.MODEL, state.getRenderShape());
				assertTrue(state.getCollisionShape(EmptyBlockGetter.INSTANCE, CELL).isEmpty());
				assertFalse(state.canOcclude());
				assertEquals(0.0F, state.getDestroySpeed(EmptyBlockGetter.INSTANCE, CELL));
				assertEquals(PushReaction.POPPED, state.getPistonPushReaction());
			}
			assertFalse(block.defaultBlockState().getValue(PoleBlock.ANCHOR));
			for (boolean anchor : new boolean[] {false, true}) {
				PoleItem item = CraftedBlocks.item(block, anchor);
				assertEquals(!anchor, block.asItem() == item);
				assertSame(block, item.getBlock());
				BlockState state = block.defaultBlockState().setValue(PoleBlock.ANCHOR, anchor);
				assertSame(item, state.getCloneItemStack(level, CELL, false).getItem());
			}
		}
		assertEquals(PoleKinds.TETHER, CraftedBlocks.TETHER.kind);
		assertEquals(PoleKinds.TORCH_TETHER, CraftedBlocks.TORCH_TETHER.kind);
		BlockState wet = CraftedBlocks.TETHER.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
		assertTrue(wet.getFluidState().isSourceOfType(Fluids.WATER));
		assertTrue(CraftedBlocks.TETHER.defaultBlockState().getFluidState().isEmpty());
		assertFalse(CraftedBlocks.TORCH_TETHER.defaultBlockState().hasProperty(BlockStateProperties.WATERLOGGED));
	}

	@Test
	void theOutlineFollowsTheAxis() {
		assertEquals(new AABB(0.25, 0, 0.25, 0.75, 1, 0.75), outline(Direction.UP));
		assertEquals(new AABB(0.25, 0, 0.25, 0.75, 1, 0.75), outline(Direction.DOWN));
		assertEquals(new AABB(0, 0.25, 0.25, 1, 0.75, 0.75), outline(Direction.WEST));
		assertEquals(new AABB(0.25, 0.25, 0, 0.75, 0.75, 1), outline(Direction.SOUTH));
	}

	private static AABB outline(Direction facing) {
		return pole(facing).getShape(EmptyBlockGetter.INSTANCE, CELL).bounds();
	}

	@Test
	void theLightOfALineIsLikeAir() {
		Block block = CraftedBlocks.LINE_LIGHT;
		BlockState state = block.defaultBlockState();
		assertEquals(10, state.getLightEmission());
		assertEquals(RenderShape.INVISIBLE, state.getRenderShape());
		assertTrue(state.getShape(EmptyBlockGetter.INSTANCE, CELL).isEmpty());
		assertTrue(state.getCollisionShape(EmptyBlockGetter.INSTANCE, CELL).isEmpty());
		assertTrue(state.canBeReplaced());
		assertTrue(state.propagatesSkylightDown());
		assertEquals(0, state.getLightDampening());
		assertEquals(PushReaction.POPPED, state.getPistonPushReaction());
		assertTrue(block.getLootTable().isEmpty());
		assertTrue(block.asItem().getDefaultInstance().isEmpty());
	}
}
