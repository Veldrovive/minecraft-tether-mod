package com.aidandevelops.tetherline;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aidandevelops.tetherline.client.InventoryButton;
import com.aidandevelops.tetherline.client.LookedAtPole;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.PoleClick;
import com.aidandevelops.tetherline.client.PoleHint;
import com.aidandevelops.tetherline.client.PoleLighting;
import com.aidandevelops.tetherline.client.SpoolHud;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherCommand;
import com.aidandevelops.tetherline.client.TetherKeys;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.dev.DevSelfTest;
import com.aidandevelops.tetherline.render.TetherRenderer;

public final class TetherlineClient implements ClientModInitializer {
	public static final String MOD_ID = "tetherline";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static final PoleLighting POLE_LIGHTING = new PoleLighting();

	/** For whatever mod makes the light, which starts on its own. */
	public static PoleLighting poleLighting() {
		return POLE_LIGHTING;
	}

	@Override
	public void onInitializeClient() {
		LOGGER.info("Tetherline loaded");
		TetherRenderer renderer = new TetherRenderer();
		renderer.register();
		TetherWorld world = new TetherWorld(renderer);
		LookedAtPole lookedAt = new LookedAtPole(world);
		TetherActions actions = new TetherActions(world, lookedAt);
		TetherKeys keys = new TetherKeys(actions);
		PoleHint hint = new PoleHint(world, lookedAt, keys);
		hint.register();
		InventoryButton inventoryButton = new InventoryButton(actions, keys);
		inventoryButton.register();
		PlayerConnection connection = new PlayerConnection(world, renderer);
		SpoolHud.register(connection.spool(), inventoryButton::isShown);
		TetherlineConfig config = TetherlineConfig.get();
		config.onChange(POLE_LIGHTING::checkSoon);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			world.tick(client);
			lookedAt.tick(client);
			keys.tick(client);
			hint.tick(client);
			connection.tick(client);
			POLE_LIGHTING.tick(client.player == null ? null : client.player.position(), world.tethers(), config);
		});
		ClientPreAttackCallback.EVENT.register(
				new PoleClick(() -> config.clickRemovesPole && actions.removeLookedAt()));
		ClientCommandRegistrationCallback.EVENT.register(
				(dispatcher, buildContext) -> new TetherCommand(world).register(dispatcher));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> world.stop());
		DevSelfTest.registerIfRequested(renderer, world, actions, connection, lookedAt, hint);
	}
}
