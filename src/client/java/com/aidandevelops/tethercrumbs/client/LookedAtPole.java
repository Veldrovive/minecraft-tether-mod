package com.aidandevelops.tethercrumbs.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.world.BlockSight;

/**
 * The pole that is the first thing under the crosshair, found once a tick. The keys, the attack click and the hint all go
 * by it, so they cannot disagree. Game thread only.
 */
public final class LookedAtPole {
	/** How far away a pole can be and still be looked at, in blocks. */
	private static final double REACH = 6.0;

	private final TetherWorld world;
	private int found = TetherSet.NO_POLE;

	/** The pole on the line of sight if nothing were in front of it, and what it was looked for with. */
	private int candidate = TetherSet.NO_POLE;
	private @Nullable TetherSet searchedSet;
	private long searchedVersion;
	private double eyeX;
	private double eyeY;
	private double eyeZ;
	private float pitch;
	private float yaw;

	public LookedAtPole(TetherWorld world) {
		this.world = world;
	}

	/** Its id, or {@link TetherSet#NO_POLE}, also when the pole found at the last tick has been removed since. */
	public int id() {
		if (found == TetherSet.NO_POLE) {
			return found;
		}
		TetherSet tethers = world.tethers();
		return tethers != null && tethers.contains(found) ? found : TetherSet.NO_POLE;
	}

	/** Must run after the world, so as to look in the set of the dimension the player is in now. */
	public void tick(Minecraft client) {
		found = TetherSet.NO_POLE;
		LocalPlayer player = client.player;
		// The crosshair is not the player's while a screen is open or the camera is somewhere else.
		if (player == null || !world.hasPolesNear(player) || client.gui.screen() != null
				|| client.getCameraEntity() != player) {
			searchedSet = null;
			return;
		}
		TetherSet tethers = world.tethers();
		search(tethers, player);
		if (candidate == TetherSet.NO_POLE) {
			return;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 direction = player.getViewVector(1.0F);
		double distance = PolePicker.distance(tethers, candidate, eye.x, eye.y, eye.z, direction.x, direction.y, direction.z);
		if (isBefore(distance, eye, entityOf(client.hitResult))
				// Not the block the game has under the crosshair: that can be grass, and poles stand in grass.
				&& isBefore(distance, eye, new BlockSight(player.level()).clip(eye, eye.add(direction.scale(distance))))) {
			found = candidate;
		}
	}

	/** Finds the candidate, unless the player looks from the same place in the same direction as the last time. */
	private void search(TetherSet tethers, LocalPlayer player) {
		float nowPitch = player.getViewXRot(1.0F);
		float nowYaw = player.getViewYRot(1.0F);
		if (tethers == searchedSet && tethers.version() == searchedVersion && player.getX() == eyeX && player.getEyeY() == eyeY
				&& player.getZ() == eyeZ && nowPitch == pitch && nowYaw == yaw) {
			return;
		}
		searchedSet = tethers;
		searchedVersion = tethers.version();
		eyeX = player.getX();
		eyeY = player.getEyeY();
		eyeZ = player.getZ();
		pitch = nowPitch;
		yaw = nowYaw;
		Vec3 direction = player.getViewVector(1.0F);
		candidate = PolePicker.pick(tethers, eyeX, eyeY, eyeZ, direction.x, direction.y, direction.z, REACH);
	}

	/** The entity the game has under the crosshair, or null: only this counts of what the game says. */
	static @Nullable HitResult entityOf(@Nullable HitResult target) {
		return target != null && target.getType() == HitResult.Type.ENTITY ? target : null;
	}

	/**
	 * Whether a pole comes before something else on a line of sight. A block that stops nobody, such as grass, a flower or
	 * a torch, must not be asked about.
	 *
	 * @param poleDistance from the eye
	 * @param other what else is on the line, or null for nothing
	 */
	static boolean isBefore(double poleDistance, Vec3 eye, @Nullable HitResult other) {
		return other == null || other.getType() == HitResult.Type.MISS || poleDistance <= eye.distanceTo(other.getLocation());
	}
}
