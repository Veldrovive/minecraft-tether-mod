package com.aidandevelops.tethercrumbs;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.client.InventoryButton;
import com.aidandevelops.tethercrumbs.client.LookedAtPole;
import com.aidandevelops.tethercrumbs.client.PickaxeClick;
import com.aidandevelops.tethercrumbs.client.PlayerConnection;
import com.aidandevelops.tethercrumbs.client.PoleClick;
import com.aidandevelops.tethercrumbs.client.PoleHint;
import com.aidandevelops.tethercrumbs.client.PoleLighting;
import com.aidandevelops.tethercrumbs.client.PoleMarking;
import com.aidandevelops.tethercrumbs.client.ServerTethers;
import com.aidandevelops.tethercrumbs.client.SingleplayerImport;
import com.aidandevelops.tethercrumbs.client.SpoolHud;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherCommand;
import com.aidandevelops.tethercrumbs.client.TetherKeys;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.dev.DevSelfTest;
import com.aidandevelops.tethercrumbs.render.TetherRenderer;
import com.aidandevelops.tethercrumbs.server.TetherServer;

public final class TetherCrumbsClient implements ClientModInitializer {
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

	/**
	 * Whether every tether placed now, where the player is, is one that was crafted.
	 *
	 * @param setting what the player's settings say, which count in their own world
	 */
	public static boolean tethersMustBeCrafted(boolean setting) {
		Minecraft client = Minecraft.getInstance();
		return BlockPoles.mustBeCrafted(client.level != null && client.getSingleplayerServer() == null, serverRules(), setting);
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
		TetherCrumbsConfig config = TetherCrumbsConfig.get();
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
			// Torch tethers give real light, and other tethers are to give none.
			boolean allowed = (rules == null || rules.polesCastLight()) && !tethersMustBeCrafted(config.tethersMustBeCrafted);
			POLE_LIGHTING.tick(client.player == null ? null : client.player.position(), allowed ? WORLD.tethers() : null,
					allowed && client.player != null && WORLD.hasPolesNear(client.player), config,
					TetherCrumbsClient::brightnessWithoutPoles);
		});
		ClientPreAttackCallback.EVENT.register(
				new PoleClick(() -> config.clickRemovesPole && actions.removeClicked()));
		ClientCommandRegistrationCallback.EVENT.register(
				(dispatcher, buildContext) -> new TetherCommand(WORLD).register(dispatcher));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> WORLD.stop());
		DevSelfTest.registerIfRequested(RENDERER, WORLD, actions, connection, lookedAt, hint);
	}
}
