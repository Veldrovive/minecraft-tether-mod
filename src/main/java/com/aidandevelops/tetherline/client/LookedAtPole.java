package com.aidandevelops.tetherline.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.core.TetherSet;

/**
 * The pole that is the first thing under the crosshair, found once a tick. The keys, the attack click and the hint all go
 * by it, so they cannot disagree. Game thread only.
 */
public final class LookedAtPole {
	/** How far away a pole can be and still be looked at, in blocks. */
	private static final double REACH = 6.0;

	private final TetherWorld world;
	private int found = TetherSet.NO_POLE;

	public LookedAtPole(TetherWorld world) {
		this.world = world;
	}

	/** Its id, or {@link TetherSet#NO_POLE}, also when the pole found at the last tick has been removed since. */
	public int id() {
		TetherSet tethers = world.tethers();
		return tethers != null && tethers.contains(found) ? found : TetherSet.NO_POLE;
	}

	/** Must run after the world, so as to look in the set of the dimension the player is in now. */
	public void tick(Minecraft client) {
		TetherSet tethers = world.tethers();
		LocalPlayer player = client.player;
		// The crosshair is not the player's while a screen is open or the camera is somewhere else.
		if (tethers == null || player == null || client.gui.screen() != null || client.getCameraEntity() != player) {
			found = TetherSet.NO_POLE;
			return;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 direction = player.getViewVector(1.0F);
		// The game itself looks for a target less far than a pole can be, so walls beyond that are looked for here.
		HitResult wall = new BlockSight(player.level()).clip(eye, eye.add(direction.scale(REACH)));
		found = find(tethers, eye, direction, client.hitResult, wall);
	}

	/**
	 * The first pole on a line of sight, unless something else comes before it.
	 *
	 * @param direction of length 1
	 * @param target what the game takes to be under the crosshair: a block or an entity
	 */
	static int find(TetherSet tethers, Vec3 eye, Vec3 direction, @Nullable HitResult target, HitResult wall) {
		double reach = Math.min(REACH, Math.min(distanceTo(target, eye), distanceTo(wall, eye)));
		return PolePicker.pick(tethers, eye.x, eye.y, eye.z, direction.x, direction.y, direction.z, reach);
	}

	private static double distanceTo(@Nullable HitResult hit, Vec3 eye) {
		return hit == null || hit.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY
				: eye.distanceTo(hit.getLocation());
	}
}
