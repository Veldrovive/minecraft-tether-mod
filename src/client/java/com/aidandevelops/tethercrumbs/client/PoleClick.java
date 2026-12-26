package com.aidandevelops.tethercrumbs.client;

import java.util.function.BooleanSupplier;

import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Removes a pole that is only drawn with a click of the attack key. The game asks in every tick in which that key is down or was pressed,
 * and says how often it was pressed since the last one, which is 0 while it is only being held.
 */
public final class PoleClick implements ClientPreAttackCallback {
	private final BooleanSupplier removePole;
	/**
	 * Whether the press that is going on has removed a pole. The game would take the rest of it, a few ticks even of a
	 * quick click, as holding the button down to mine the block behind.
	 */
	private boolean pressUsedUp;

	/** @param removePole removes the pole that a click now would hit, and says whether there was one */
	public PoleClick(BooleanSupplier removePole) {
		this.removePole = removePole;
	}

	/** @return whether to keep the attack key from the game in this tick */
	@Override
	public boolean onClientPlayerPreAttack(Minecraft client, LocalPlayer player, int clickCount) {
		if (clickCount > 0) {
			pressUsedUp = removePole.getAsBoolean();
		}
		return pressUsedUp;
	}
}
