package com.aidandevelops.tethercrumbs.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.network.Refusal;
import com.aidandevelops.tethercrumbs.network.TetherPayloads;
import com.aidandevelops.tethercrumbs.world.BlockSight;

/**
 * What the keys, the clicks and the inventory button do. A refusal is explained above the hotbar. If the server
 * keeps the tethers this only asks it: nothing changes here until it answers. Game thread only.
 */
public final class TetherActions {
	private final TetherWorld world;
	private final LookedAtPole lookedAt;
	private final SpoolGauge spool;

	public TetherActions(TetherWorld world, LookedAtPole lookedAt, SpoolGauge spool) {
		this.world = world;
		this.lookedAt = lookedAt;
		this.spool = spool;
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

	/** Whatever pole is looked at. */
	public void placeTether(LocalPlayer player) {
		place(player, false);
	}

	void placeAnchor(LocalPlayer player) {
		place(player, true);
	}

	/**
	 * What a click of the attack key does. A pole that is a block is left to the game, which breaks it as any other.
	 *
	 * @return whether a pole was looked at that the click removes
	 */
	public boolean removeClicked() {
		return isRemovedByClick(world.tethers(), lookedAt.id()) && removeLookedAt();
	}

	/** @param pole its id, or {@link TetherSet#NO_POLE} */
	static boolean isRemovedByClick(@Nullable TetherSet tethers, int pole) {
		return pole != TetherSet.NO_POLE && !PoleKinds.isBlock(tethers.kind(pole));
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
			world.tethers().remove(pole, world.rules(), new BlockSight(world.level()));
		}
		return true;
	}

	/** @param mark one of the {@link Marks} */
	void mark(int pole, int mark) {
		if (world.keptByServer()) {
			ClientPlayNetworking.send(new TetherPayloads.Mark(pole, mark));
		} else if (world.tethers() != null) {
			world.tethers().setMark(pole, mark);
		}
	}

	private void place(LocalPlayer player, boolean anchor) {
		if (world.tethers() == null) {
			return;
		}
		if (world.keptByServer()) {
			ClientPlayNetworking.send(new TetherPayloads.Place(anchor));
			return;
		}
		BlockSight sight = new BlockSight(player.level());
		place(player, sight.polePosition(player), anchor, sight);
	}

	/** Places a pole on the side of a block the player looks at, whatever pole is there to be looked at. */
	void placeOnSurface(LocalPlayer player, boolean anchor) {
		if (world.tethers() == null) {
			return;
		}
		BlockSight sight = new BlockSight(player.level());
		PolePosition position = sight.lookedAt(player);
		if (position == null) {
			player.sendOverlayMessage(Component.translatable("tethercrumbs.message.look_at_block"));
		} else if (world.keptByServer()) {
			ClientPlayNetworking.send(new TetherPayloads.PlaceAt(position, anchor));
		} else if (sight.hasSurface(position)) {
			place(player, position, anchor, sight);
		} else {
			player.sendOverlayMessage(Refusal.NO_SURFACE.message());
		}
	}

	/** In this client's own set. */
	private void place(LocalPlayer player, PolePosition position, boolean anchor, BlockSight sight) {
		switch (world.tethers().place(position, anchor, world.rules(), sight)) {
			case Placement.TooClose tooClose -> player.sendOverlayMessage(Refusal.TOO_CLOSE.message());
			case Placement.Placed placed -> spool.placed(!placed.linkedTo().isEmpty(), anchor, Util.getMillis());
		}
	}
}
