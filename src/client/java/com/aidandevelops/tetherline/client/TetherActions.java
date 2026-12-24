package com.aidandevelops.tetherline.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;

import com.aidandevelops.tetherline.core.Placement;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.network.Refusal;
import com.aidandevelops.tetherline.network.TetherPayloads;
import com.aidandevelops.tetherline.world.BlockSight;
import com.aidandevelops.tetherline.world.PolePosition;

/**
 * What the keys, the attack click and the inventory button do. A refusal is explained above the hotbar. If the server
 * keeps the tethers this only asks it: nothing changes here until it answers. Game thread only.
 */
public final class TetherActions {
	private final TetherWorld world;
	private final LookedAtPole lookedAt;

	public TetherActions(TetherWorld world, LookedAtPole lookedAt) {
		this.world = world;
		this.lookedAt = lookedAt;
	}

	/** Removes the pole looked at, or places a tether if there is none. */
	public void placeOrRemoveTether(LocalPlayer player) {
		if (!removeLookedAt()) {
			place(player, false);
		}
	}

	/** Switches the pole looked at between tether and anchor, or places an anchor if there is none. */
	public void placeOrSwitchAnchor(LocalPlayer player) {
		int pole = lookedAt.id();
		if (pole == TetherSet.NO_POLE) {
			placeAnchor(player);
		} else if (world.keptByServer()) {
			ClientPlayNetworking.send(new TetherPayloads.SwitchAnchor(pole));
		} else {
			TetherSet tethers = world.tethers();
			tethers.setAnchor(pole, !tethers.isAnchor(pole));
		}
	}

	public void placeAnchor(LocalPlayer player) {
		place(player, true);
	}

	/** @return whether a pole was looked at */
	public boolean removeLookedAt() {
		int pole = lookedAt.id();
		if (pole == TetherSet.NO_POLE) {
			return false;
		}
		if (world.keptByServer()) {
			ClientPlayNetworking.send(new TetherPayloads.Remove(pole));
		} else {
			world.tethers().remove(pole);
		}
		return true;
	}

	private void place(LocalPlayer player, boolean anchor) {
		TetherSet tethers = world.tethers();
		if (tethers == null) {
			return;
		}
		if (world.keptByServer()) {
			ClientPlayNetworking.send(new TetherPayloads.Place(anchor));
			return;
		}
		BlockSight sight = new BlockSight(player.level());
		PolePosition position = sight.polePosition(player);
		Placement placement = tethers.place(position.blockX(), position.ySixteenths(), position.blockZ(), anchor,
				world.rules(), sight);
		if (placement instanceof Placement.TooClose) {
			player.sendOverlayMessage(Refusal.TOO_CLOSE.message());
		}
	}
}
