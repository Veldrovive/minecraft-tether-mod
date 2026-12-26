package com.aidandevelops.tethercrumbs.crafted;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.server.TetherServer;

/**
 * A pole that is really there. The game draws it from its model; the first mod draws its lines and its mark, from the set of
 * tethers, which this block tells when it comes, changes and goes. It holds like a torch: on a floor, on a wall and, as a
 * lantern does, under a ceiling.
 */
class PoleBlock extends Block {
	/** The way the pole points, away from what it is fixed to. */
	static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	static final BooleanProperty ANCHOR = BooleanProperty.create("anchor");

	private static final double WIDTH = 8.0;
	private static final double LOW = 8.0 - WIDTH / 2.0;
	private static final double HIGH = 8.0 + WIDTH / 2.0;
	private static final Map<Direction.Axis, VoxelShape> SHAPES = Map.of(
			Direction.Axis.X, Block.box(0.0, LOW, LOW, 16.0, HIGH, HIGH),
			Direction.Axis.Y, Block.box(LOW, 0.0, LOW, HIGH, 16.0, HIGH),
			Direction.Axis.Z, Block.box(LOW, LOW, 0.0, HIGH, HIGH, 16.0));

	/** One of the {@link PoleKinds}. */
	final int kind;

	PoleBlock(int kind, BlockBehaviour.Properties properties) {
		super(properties);
		this.kind = kind;
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(ANCHOR, false));
	}

	/** Where the pole of this block stands. */
	static PolePosition position(BlockState state, BlockPos cell) {
		return Facings.position(cell, state.getValue(FACING));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, ANCHOR);
	}

	/** @return null where it cannot stand, which leaves the item in the hand */
	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace());
		return canStandIn(context) && state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	/** Whether what is in the cell now lets it stand there. A fluid would wash it away. */
	boolean canStandIn(BlockPlaceContext context) {
		return context.getLevel().getFluidState(context.getClickedPos()).isEmpty();
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos cell) {
		Direction facing = state.getValue(FACING);
		BlockPos behind = cell.relative(facing.getOpposite());
		return facing.getAxis().isVertical() ? canSupportCenter(level, behind, facing)
				: level.getBlockState(behind).isFaceSturdy(level, behind, facing);
	}

	/** Air, which the game takes for breaking it with its drop, when what it is fixed to no longer holds it. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos cell,
			Direction side, BlockPos neighbour, BlockState neighbourState, RandomSource random) {
		return side == state.getValue(FACING).getOpposite() && !state.canSurvive(level, cell)
				? Blocks.AIR.defaultBlockState() : state;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos cell, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING).getAxis());
	}

	/** For picking the block. What it drops is in its loot table. */
	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos cell, BlockState state, boolean includeData) {
		return new ItemStack(CraftedBlocks.item(this, state.getValue(ANCHOR)));
	}

	// What the set of tethers is told

	/** Also called when only the water in the cell came or went, which is nothing to the pole. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos cell, BlockState oldState, boolean movedByPiston) {
		boolean stoodSo = oldState.is(this) && oldState.getValue(FACING) == state.getValue(FACING);
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (!stoodSo) {
			TetherServer.get().bodyPlaced(serverLevel, position(state, cell), kind, Placer.current().player(),
					state.getValue(ANCHOR));
		} else if (oldState.getValue(ANCHOR) != state.getValue(ANCHOR)) {
			TetherServer.get().bodyAnchor(serverLevel, position(state, cell), state.getValue(ANCHOR));
		}
	}

	/**
	 * Called when another block is in the cell. The game's commands do so only after that one's {@link #onPlace}, so if it is a
	 * pole as well, it has taken the place of this one in the set already.
	 */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos cell, boolean movedByPiston) {
		if (!(level.getBlockState(cell).getBlock() instanceof PoleBlock)) {
			TetherServer.get().bodyRemoved(level, position(state, cell));
		}
	}
}
