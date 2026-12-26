package com.aidandevelops.tethercrumbs.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;
import com.aidandevelops.tethercrumbs.io.TetherNbt;
import com.aidandevelops.tethercrumbs.network.Refusal;
import com.aidandevelops.tethercrumbs.network.TetherPayloads;

/**
 * Listens to a server that has the mod and keeps {@link TetherWorld} the same as what it says. Tells the spool of the poles
 * that this player has placed. Game thread only.
 */
public final class ServerTethers {
	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	private final SpoolGauge spool;
	/** Whether to tell the player that the server's version is another, once they can see it. */
	private boolean versionToTell;

	public ServerTethers(TetherWorld world, SpoolGauge spool) {
		this.world = world;
		this.spool = spool;
	}

	public void register() {
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.Hello.TYPE, (hello, context) -> greet(hello));
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.WholeSet.TYPE,
				(set, context) -> world.showServerSet(client, set.tethers()));
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.PolePlaced.TYPE,
				(pole, context) -> change(tethers -> {
					tethers.add(pole.id(), pole.position(), pole.kind(), pole.anchor(), pole.owner(), pole.linkedTo(),
							pole.others());
					if (context.player().getUUID().equals(pole.owner())) {
						spool.placed(!pole.linkedTo().isEmpty(), pole.anchor(), Util.getMillis());
					}
				}));
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.PoleRemoved.TYPE,
				(pole, context) -> change(tethers -> tethers.remove(pole.id(), pole.others())));
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.AnchorSwitched.TYPE,
				(pole, context) -> change(tethers -> tethers.setAnchor(pole.id(), pole.anchor())));
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.PoleMarked.TYPE,
				(pole, context) -> change(tethers -> tethers.setMark(pole.id(), pole.mark())));
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.Refused.TYPE,
				(refused, context) -> context.player().sendOverlayMessage(refused.reason().message()));
		ClientPlayNetworking.registerGlobalReceiver(TetherPayloads.UploadWanted.TYPE,
				(wanted, context) -> world.readOwn(client, this::upload));
	}

	public void tick(Minecraft client) {
		if (client.level == null) {
			versionToTell = false;
		} else if (versionToTell && client.player != null && client.gui.screen() == null
				&& client.gui.overlay() == null) {
			versionToTell = false;
			client.player.sendOverlayMessage(Component.translatable("tethercrumbs.message.other_version"));
		}
	}

	private void greet(TetherPayloads.Hello hello) {
		world.leaveToServer(client, hello.rules());
		if (hello.rules() == null) {
			TetherCrumbs.LOGGER.warn("The server speaks version {} of the mod's protocol and this client version {}: "
					+ "no tethers here", hello.version(), TetherPayloads.VERSION);
			versionToTell = true;
		} else {
			TetherCrumbs.LOGGER.info("The server keeps the tethers. {}", hello.rules());
		}
	}

	private interface Change {
		void applyTo(TetherSet tethers);
	}

	private void change(Change change) {
		TetherSet tethers = world.tethers();
		if (tethers == null) {
			return;
		}
		try {
			change.applyTo(tethers);
		} catch (IllegalArgumentException e) {
			TetherCrumbs.LOGGER.warn("The server's change does not fit what it sent before", e);
		}
	}

	private void upload(TetherSnapshot own) {
		LocalPlayer player = client.player;
		if (own.poleCount() == 0) {
			player.sendSystemMessage(Component.translatable("tethercrumbs.command.upload.none"));
		} else if (own.poleCount() > TetherPayloads.MAX_UPLOADED_POLES) {
			player.sendSystemMessage(Refusal.UPLOAD_TOO_LARGE.message());
		} else {
			ClientPlayNetworking.send(new TetherPayloads.Upload(TetherNbt.encode(own)));
		}
	}
}
