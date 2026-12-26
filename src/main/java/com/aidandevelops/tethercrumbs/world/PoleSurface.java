package com.aidandevelops.tethercrumbs.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;

/**
 * The surfaces of blocks that a pole can be fixed to. Blocks without collision, such as grass, torches and water, have
 * none. The others have the outline that the game shows around them, not their collision shape, which for a fence goes on
 * half a block above it. A pole takes the cell next to the block, so on one that does not fill its own it stands off it.
 */
final class PoleSurface {
	private PoleSurface() {
	}

	/**
	 * Where a pole stands that is placed on the first surface on a line of sight.
	 *
	 * @param direction of length 1
	 * @param reach how far to look, in blocks
	 * @return null if there is no surface within reach
	 */
	static @Nullable PolePosition lookedAt(BlockGetter blocks, Vec3 eye, Vec3 direction, double reach) {
		BlockHitResult hit = clip(blocks, eye, eye.add(direction.scale(reach)));
		return hit == null ? null : on(hit.getBlockPos(), hit.getDirection());
	}

	/** The position in the cell next to one side of a block, fixed to that side. */
	private static PolePosition on(BlockPos block, Direction side) {
		BlockPos cell = block.relative(side);
		return PolePosition.inCell(cell.getX(), cell.getY(), cell.getZ(), switch (side) {
			case UP -> Mount.FLOOR;
			case DOWN -> Mount.CEILING;
			case NORTH -> Mount.NORTH;
			case SOUTH -> Mount.SOUTH;
			case WEST -> Mount.WEST;
			case EAST -> Mount.EAST;
		});
	}

	/**
	 * Whether a pole can be placed at this position: it is on the block grid, and the block behind it is one that {@link
	 * #lookedAt} finds.
	 */
	static boolean holds(BlockGetter blocks, PolePosition position) {
		Mount mount = position.mount();
		BlockPos behind = new BlockPos(position.cellX() - mount.x, position.cellY() - mount.y, position.cellZ() - mount.z);
		return position.isOnGrid() && !collisionShape(blocks.getBlockState(behind), blocks, behind).isEmpty();
	}

	private static VoxelShape collisionShape(BlockState state, BlockGetter blocks, BlockPos position) {
		return state.getCollisionShape(blocks, position, CollisionContext.empty());
	}

	/** The first side of a block on a line, or null if there is none or the line starts inside a block. */
	private static @Nullable BlockHitResult clip(BlockGetter blocks, Vec3 from, Vec3 to) {
		BlockHitResult hit = blocks.clip(new OutlineOfSolids(from, to));
		return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit;
	}

	private static final class OutlineOfSolids extends ClipContext {
		OutlineOfSolids(Vec3 from, Vec3 to) {
			super(from, to, Block.OUTLINE, Fluid.NONE, CollisionContext.empty());
		}

		@Override
		public VoxelShape getBlockShape(BlockState state, BlockGetter blocks, BlockPos position) {
			VoxelShape collision = collisionShape(state, blocks, position);
			return collision.isEmpty() ? collision : super.getBlockShape(state, blocks, position);
		}
	}
}
