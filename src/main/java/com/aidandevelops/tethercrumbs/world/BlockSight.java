package com.aidandevelops.tethercrumbs.world;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.SightTest;

/**
 * What stands in the way in a level: what blocks movement does, so grass, torches and water do not. Where a chunk is
 * not loaded nothing is known to be clear, so a line that may pass through one is not. Never loads a chunk.
 */
public record BlockSight(Level level) implements SightTest {
	@Override
	public boolean clear(double ax, double ay, double az, double bx, double by, double bz) {
		return isLoaded(ax, az, bx, bz)
				&& clip(new Vec3(ax, ay, az), new Vec3(bx, by, bz)).getType() == HitResult.Type.MISS;
	}

	@Override
	public boolean isKnown(double x, double z) {
		return isLoaded(x, z, x, z);
	}

	/** The first obstacle on a line, or a miss at its end. On a server the chunks it passes through must be loaded. */
	public HitResult clip(Vec3 from, Vec3 to) {
		// Without an entity, so that the answer depends on the blocks only.
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
				CollisionContext.empty()));
	}

	/** Where a pole stands that this player places on the block they look at, or null if none is within their reach. */
	public @Nullable PolePosition lookedAt(Player player) {
		return PoleSurface.lookedAt(level, player.getEyePosition(), player.getViewVector(1.0F),
				player.blockInteractionRange());
	}

	/** Whether a pole can be placed at this position: on the block grid, with something behind it to be fixed to. */
	public boolean hasSurface(PolePosition position) {
		// The surface can be in the next block, and that in the next chunk.
		return isLoaded(position.baseX() - 1.0, position.baseZ() - 1.0, position.baseX() + 1.0, position.baseZ() + 1.0)
				&& PoleSurface.holds(level, position);
	}

	/** Where a pole stands that this player places at their feet now. */
	public PolePosition polePosition(Player player) {
		return PoleFloor.under(player.getX(), player.getY(), player.getZ(), this::floorBelow);
	}

	private double floorBelow(double x, double y, double z, double maxDrop) {
		if (!isLoaded(x, z, x, z)) {
			return Double.NaN;
		}
		HitResult floor = clip(new Vec3(x, y, z), new Vec3(x, y - maxDrop, z));
		return floor.getType() == HitResult.Type.MISS ? Double.NaN : floor.getLocation().y;
	}

	/** Asks the chunk source, because {@code ClientLevel.hasChunk} is true everywhere. */
	private boolean isLoaded(double ax, double az, double bx, double bz) {
		for (int x = chunk(Math.min(ax, bx)); x <= chunk(Math.max(ax, bx)); x++) {
			for (int z = chunk(Math.min(az, bz)); z <= chunk(Math.max(az, bz)); z++) {
				if (level.getChunkSource().getChunkNow(x, z) == null) {
					return false;
				}
			}
		}
		return true;
	}

	private static int chunk(double coordinate) {
		return SectionPos.blockToSectionCoord(Mth.floor(coordinate));
	}
}
