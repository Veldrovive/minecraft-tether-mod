package com.aidandevelops.tetherline.client;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.Placement;
import com.aidandevelops.tetherline.core.TetherSet;

/** What the keys do. A refusal is explained above the hotbar. Game thread only. */
public final class TetherActions {
	/** How far away a pole can be and still be looked at, in blocks. */
	private static final double LOOK_REACH = 6.0;
	/** How far away a pole can be and still be removed without looking at it. */
	private static final double NEARBY = 3.0;

	private final TetherWorld world;

	public TetherActions(TetherWorld world) {
		this.world = world;
	}

	public void placeTether(LocalPlayer player) {
		TetherSet tethers = world.tethers();
		if (tethers != null) {
			place(player, tethers, false);
		}
	}

	/** Switches the pole looked at between tether and anchor, or places an anchor if there is none. */
	public void placeOrSwitchAnchor(LocalPlayer player) {
		TetherSet tethers = world.tethers();
		if (tethers == null) {
			return;
		}
		int lookedAt = poleLookedAt(player, tethers);
		if (lookedAt == TetherSet.NO_POLE) {
			place(player, tethers, true);
		} else {
			tethers.setAnchor(lookedAt, !tethers.isAnchor(lookedAt));
		}
	}

	/** Removes the pole looked at, or the nearest one if there is none. */
	public void remove(LocalPlayer player) {
		TetherSet tethers = world.tethers();
		if (tethers == null) {
			return;
		}
		int target = poleLookedAt(player, tethers);
		if (target == TetherSet.NO_POLE) {
			IntList nearest = tethers.nearestPoles(player.getX(), player.getY(), player.getZ(), NEARBY, 1);
			if (nearest.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("tetherline.message.nothing_to_remove"));
				return;
			}
			target = nearest.getInt(0);
		}
		tethers.remove(target);
	}

	private static void place(LocalPlayer player, TetherSet tethers, boolean anchor) {
		BlockSight sight = new BlockSight(player.level());
		PolePosition position = sight.polePosition(player);
		Placement placement = tethers.place(position.blockX(), position.ySixteenths(), position.blockZ(), anchor,
				TetherlineConfig.get().rules(), sight);
		if (placement instanceof Placement.TooClose) {
			player.sendOverlayMessage(Component.translatable("tetherline.message.too_close"));
		}
	}

	private static int poleLookedAt(LocalPlayer player, TetherSet tethers) {
		Vec3 eye = player.getEyePosition();
		Vec3 direction = player.getViewVector(1.0F);
		// A pole behind a wall is not drawn, so it is not looked at either.
		Vec3 end = new BlockSight(player.level()).clip(eye, eye.add(direction.scale(LOOK_REACH))).getLocation();
		return PolePicker.pick(tethers, eye.x, eye.y, eye.z, direction.x, direction.y, direction.z, eye.distanceTo(end));
	}
}
