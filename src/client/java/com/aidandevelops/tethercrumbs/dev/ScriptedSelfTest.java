package com.aidandevelops.tethercrumbs.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** A self-test that is a {@link Script}, which each kind of test writes in its constructor. */
abstract class ScriptedSelfTest implements ClientTickEvents.EndTick {
	final Minecraft client = Minecraft.getInstance();
	final Script script = new Script();
	private final boolean onlyInWorld;

	/** @param onlyInWorld whether the script stands still while the player is in no world, or that is still loading */
	ScriptedSelfTest(boolean onlyInWorld) {
		this.onlyInWorld = onlyInWorld;
	}

	@Override
	public final void onEndTick(Minecraft client) {
		if (!onlyInWorld || TestWorld.isReady(client)) {
			tick();
		}
	}

	void tick() {
		script.tick();
	}
}
