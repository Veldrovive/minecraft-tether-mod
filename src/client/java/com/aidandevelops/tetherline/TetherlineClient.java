package com.aidandevelops.tetherline;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.client.InventoryButton;
import com.aidandevelops.tetherline.client.LookedAtPole;
import com.aidandevelops.tetherline.client.PickaxeClick;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.PoleClick;
import com.aidandevelops.tetherline.client.PoleHint;
import com.aidandevelops.tetherline.client.PoleLighting;
import com.aidandevelops.tetherline.client.PoleMarking;
import com.aidandevelops.tetherline.client.ServerTethers;
import com.aidandevelops.tetherline.client.SingleplayerImport;
import com.aidandevelops.tetherline.client.SpoolHud;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherCommand;
import com.aidandevelops.tetherline.client.TetherKeys;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.config.ServerRules;
import com.aidandevelops.tetherline.dev.DevSelfTest;
import com.aidandevelops.tetherline.render.TetherRenderer;
import com.aidandevelops.tetherline.server.TetherServer;

public final class TetherlineClient implements ClientModInitializer {
	private static final PoleLighting POLE_LIGHTING = new PoleLighting();
	private static final TetherRenderer RENDERER = new TetherRenderer();
	private static final TetherWorld WORLD = new TetherWorld(RENDERER);
	/** Null until the mod has started. */
	private static @Nullable PickaxeClick pickaxeClick;

	/** For whatever mod makes the light, which starts on its own. */
	public static PoleLighting poleLighting() {
		return POLE_LIGHTING;
	}

	/** What a server decides in place of the player's settings, or null where these count, as in their own world. */
	public static @Nullable ServerRules serverRules() {
		return Minecraft.getInstance().getSingleplayerServer() == null ? WORLD.serverRules() : null;
	}

	/** See {@link PickaxeClick#takesUse}. */
	public static boolean takesUse(boolean fresh) {
		return pickaxeClick != null && pickaxeClick.takesUse(fresh);
	}

	/** See {@link PickaxeClick#clickUnused}. */
	public static void useClickUnused() {
		if (pickaxeClick != null) {
			pickaxeClick.clickUnused();
		}
	}

	private static int brightnessWithoutPoles(BlockPos block) {
		return Minecraft.getInstance().level.getMaxLocalRawBrightness(block);
	}

	@Override
	public void onInitializeClient() {
		RENDERER.register();
		PlayerConnection connection = new PlayerConnection(WORLD, RENDERER);
		ServerTethers serverTethers = new ServerTethers(WORLD, connection.spool());
		serverTethers.register();
		SingleplayerImport.register();
		LookedAtPole lookedAt = new LookedAtPole(WORLD);
		TetherActions actions = new TetherActions(WORLD, lookedAt, connection.spool());
		TetherKeys keys = new TetherKeys(actions, new PoleMarking(WORLD, lookedAt, actions));
		PoleHint hint = new PoleHint(WORLD, lookedAt, keys);
		hint.register();
		InventoryButton inventoryButton = new InventoryButton(actions, keys);
		inventoryButton.register();
		SpoolHud.register(connection.spool(), inventoryButton::isShown);
		TetherlineConfig config = TetherlineConfig.get();
		pickaxeClick = PickaxeClick.of(Minecraft.getInstance(), config, connection.spool(), actions);
		TetherServer.get().useHostRules(config.hostRules(), null);
		config.onChange(() -> TetherServer.get().useHostRules(config.hostRules(),
				Minecraft.getInstance().getSingleplayerServer()));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			WORLD.tick(client);
			serverTethers.tick(client);
			lookedAt.tick(client);
			keys.tick(client);
			hint.tick(client);
			connection.tick(client);
			ServerRules rules = serverRules();
			boolean allowed = rules == null || rules.polesCastLight();
			POLE_LIGHTING.tick(client.player == null ? null : client.player.position(), allowed ? WORLD.tethers() : null,
					allowed && client.player != null && WORLD.hasPolesNear(client.player), config,
					TetherlineClient::brightnessWithoutPoles);
		});
		ClientPreAttackCallback.EVENT.register(
				new PoleClick(() -> config.clickRemovesPole && actions.removeLookedAt()));
		ClientCommandRegistrationCallback.EVENT.register(
				(dispatcher, buildContext) -> new TetherCommand(WORLD).register(dispatcher));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> WORLD.stop());
		DevSelfTest.registerIfRequested(RENDERER, WORLD, actions, connection, lookedAt, hint);
	}
}
