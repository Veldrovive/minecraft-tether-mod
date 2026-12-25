package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/** Looks along x at a pole whose near side is 2.7 blocks away. */
class LookedAtPoleTest {
	private static final Vec3 EYE = new Vec3(0.5, 0.5, 0.5);
	private static final Vec3 AHEAD = new Vec3(1, 0, 0);
	private static final HitResult NOTHING = BlockHitResult.miss(at(6), Direction.WEST, BlockPos.ZERO);

	private final TetherSet set = new TetherSet();
	private final int pole = ((Placement.Placed) set.place(PolePosition.onFloor(3, 0, 0), false, TetherRules.DEFAULT,
			(ax, ay, az, bx, by, bz) -> true)).id();

	private static Vec3 at(double distance) {
		return EYE.add(AHEAD.scale(distance));
	}

	private static HitResult block(double distance) {
		return new BlockHitResult(at(distance), Direction.WEST, BlockPos.containing(at(distance)), false);
	}

	private static HitResult entity(double distance) {
		return new EntityHitResult(null, at(distance));
	}

	private int find(HitResult target, HitResult wall) {
		int candidate = PolePicker.pick(set, EYE.x, EYE.y, EYE.z, AHEAD.x, AHEAD.y, AHEAD.z, 6);
		double distance = PolePicker.distance(set, candidate, EYE.x, EYE.y, EYE.z, AHEAD.x, AHEAD.y, AHEAD.z);
		return LookedAtPole.isBefore(distance, EYE, LookedAtPole.entityOf(target))
				&& LookedAtPole.isBefore(distance, EYE, wall) ? candidate : TetherSet.NO_POLE;
	}

	@Test
	void withNothingElseInSightThePoleIsLookedAt() {
		assertEquals(pole, find(NOTHING, NOTHING));
		assertEquals(pole, find(null, NOTHING));
	}

	@Test
	void aMissIsNotInTheWayHoweverNearItsPoint() {
		assertEquals(pole, find(NOTHING, BlockHitResult.miss(at(1), Direction.WEST, BlockPos.ZERO)));
	}

	@Test
	void aBlockWithoutCollisionIsNotInTheWay() {
		assertEquals(pole, find(block(1), NOTHING));
		assertEquals(pole, find(block(2.6), block(2.8)));
	}

	@Test
	void aWallOrAnEntityNearerThanThePoleWins() {
		assertEquals(TetherSet.NO_POLE, find(entity(2.6), NOTHING));
		assertEquals(TetherSet.NO_POLE, find(NOTHING, block(2.6)));
		assertEquals(TetherSet.NO_POLE, find(block(1), block(2.6)));
	}

	@Test
	void whatIsBehindThePoleDoesNot() {
		assertEquals(pole, find(block(2.8), block(2.8)));
		assertEquals(pole, find(entity(2.8), NOTHING));
	}
}
