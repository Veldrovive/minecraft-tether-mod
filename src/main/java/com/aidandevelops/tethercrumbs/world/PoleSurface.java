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
 * half a block above it.
 */
final class PoleSurface {
	/** A surface can be this far behind a pole's base, in blocks. */
	private static final double DEPTH = 1.0 / 8.0;
	/** And this far in front of it, because a position is rounded to a sixteenth. */
	private static final double CLEARANCE = 1.0 / 16.0;
	/** Where to look for the surface beside the pole's middle, as on stairs, whose steps end there. */
	private static final double ASIDE = 1.0 / 4.0;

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
		return hit == null ? null : on(hit.getBlockPos(), hit.getDirection(), hit.getLocation());
	}

	/** The position on one side of a block for a pole whose base is at the height of a point on that side. */
	private static PolePosition on(BlockPos block, Direction side, Vec3 point) {
		return switch (side) {
			case UP -> new PolePosition(block.getX(), nearestSixteenth(point.y), block.getZ(), Mount.FLOOR, 0);
			case DOWN -> new PolePosition(block.getX(), nearestSixteenth(point.y), block.getZ(), Mount.CEILING, 0);
			case NORTH -> onLowSide(block, point.y, point.z, false, Mount.NORTH);
			case SOUTH -> onHighSide(block, point.y, point.z, false, Mount.SOUTH);
			case WEST -> onLowSide(block, point.y, point.x, true, Mount.WEST);
			case EAST -> onHighSide(block, point.y, point.x, true, Mount.EAST);
		};
	}

	private static PolePosition onLowSide(BlockPos block, double height, double surface, boolean alongX, Mount mount) {
		int sixteenths = nearestSixteenth(surface);
		return onWall(block, height, Math.floorDiv(sixteenths, 16), alongX, mount, Math.floorMod(sixteenths, 16));
	}

	private static PolePosition onHighSide(BlockPos block, double height, double surface, boolean alongX, Mount mount) {
		int sixteenths = nearestSixteenth(surface);
		return onWall(block, height, Math.ceilDiv(sixteenths, 16) - 1, alongX, mount, Math.floorMod(-sixteenths, 16));
	}

	/** @param column the block that the surface is in, along the axis the pole points along */
	private static PolePosition onWall(BlockPos block, double height, int column, boolean alongX, Mount mount,
			int inset) {
		// Downward, because at the upper edge of a block its side has ended.
		int ySixteenths = (int) Math.floor(height * 16.0);
		return new PolePosition(alongX ? column : block.getX(), ySixteenths, alongX ? block.getZ() : column, mount, inset);
	}

	private static int nearestSixteenth(double coordinate) {
		return (int) Math.round(coordinate * 16.0);
	}

	/** Whether there is a surface behind the base of a pole at this position that faces the way it points. */
	static boolean holds(BlockGetter blocks, PolePosition position) {
		if (facesAt(blocks, position, 0.0, 0.0)) {
			return true;
		}
		Mount mount = position.mount();
		for (double aside : new double[] {-ASIDE, ASIDE}) {
			if (mount.x == 0 && facesAt(blocks, position, aside, 0.0)
					|| mount.z == 0 && facesAt(blocks, position, 0.0, aside)) {
				return true;
			}
		}
		return false;
	}

	private static boolean facesAt(BlockGetter blocks, PolePosition position, double asideX, double asideZ) {
		Mount mount = position.mount();
		Vec3 base = new Vec3(position.baseX() + asideX, position.baseY(), position.baseZ() + asideZ);
		Vec3 out = new Vec3(mount.x, mount.y, mount.z);
		BlockHitResult hit = clip(blocks, base.add(out.scale(CLEARANCE)), base.subtract(out.scale(DEPTH)));
		return hit != null && hit.getDirection().getStepX() == mount.x && hit.getDirection().getStepY() == mount.y
				&& hit.getDirection().getStepZ() == mount.z;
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
			VoxelShape collision = state.getCollisionShape(blocks, position, CollisionContext.empty());
			return collision.isEmpty() ? collision : super.getBlockShape(state, blocks, position);
		}
	}
}
