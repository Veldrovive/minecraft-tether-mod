package com.aidandevelops.tethercrumbs.server;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.core.LinkChanges;
import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;
import com.aidandevelops.tethercrumbs.io.TetherNbt;
import com.aidandevelops.tethercrumbs.network.Refusal;
import com.aidandevelops.tethercrumbs.network.TetherPayloads;
import com.aidandevelops.tethercrumbs.world.BlockSight;

/**
 * Keeps the tethers of a server: does what players ask for if the rules allow it, and tells everyone in the dimension
 * who has the mod. Players without it are sent nothing. Does nothing by itself between requests. Server thread only.
 */
public final class TetherServer {
	private static final TetherServer INSTANCE = new TetherServer();

	private final Path rulesFile = FabricLoader.getInstance().getConfigDir().resolve("tethercrumbs-server.json");
	private final Map<UUID, RateLimit> rateLimits = new HashMap<>();
	/** Who gave the command to upload and has not sent anything yet. */
	private final Set<UUID> uploading = new HashSet<>();
	/** The settings of the player whose game this is; null on a dedicated server. Set by the game thread. */
	private volatile @Nullable ServerRules hostRules;
	/** Set before there is any level. */
	private ServerRules rules;
	/** Null without the mod that has the blocks. */
	private @Nullable PoleBodies bodies;

	private TetherServer() {
	}

	/** There is one for as long as the game runs, for one world after another. */
	public static TetherServer get() {
		return INSTANCE;
	}

	/** For the mod that has the tether blocks, while the game starts. */
	public void setBodies(PoleBodies bodies) {
		if (this.bodies != null) {
			throw new IllegalStateException("There are tether blocks already");
		}
		this.bodies = bodies;
	}

	public void register() {
		// Before the first chunk is loaded, which can bring poles that are blocks.
		ServerLifecycleEvents.SERVER_STARTING.register(
				server -> rules = inForce(server.isDedicatedServer() ? ServerRules.read(rulesFile) : hostRules));
		ServerLifecycleEvents.SERVER_STARTED.register(this::reportStart);
		ServerLifecycleEvents.BEFORE_SAVE.register((server, flush, force) -> server.getAllLevels().forEach(
				level -> TetherData.of(level).reportSave(level)));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			sendRules(handler.player);
			sendTethers(handler.player, handler.player.level());
		});
		// Fabric calls this on a network thread if the connection was closed from the other end.
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> {
			rateLimits.remove(handler.player.getUUID());
			uploading.remove(handler.player.getUUID());
		}));
		// Also when someone who died in one dimension comes back in another.
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(
				(player, origin, destination) -> sendTethers(player, destination));
		receive(TetherPayloads.Place.TYPE, (player, request) -> place(player, request.anchor()));
		receive(TetherPayloads.PlaceAt.TYPE, (player, request) -> placeAt(player, request.position(), request.anchor()));
		receive(TetherPayloads.Remove.TYPE, (player, request) -> remove(player, request.id()));
		receive(TetherPayloads.SwitchAnchor.TYPE, (player, request) -> switchAnchor(player, request.id()));
		receive(TetherPayloads.Mark.TYPE, (player, request) -> mark(player, request.id(), request.mark()));
		receive(TetherPayloads.Upload.TYPE, this::upload);
		CommandRegistrationCallback.EVENT.register(
				(dispatcher, buildContext, selection) -> new ServerTetherCommand(this).register(dispatcher, selection));
	}

	/** Without blocks nothing can be crafted, so placing is free whatever the settings say. */
	private ServerRules inForce(ServerRules wanted) {
		return bodies == null ? wanted.withFreePlacing() : wanted;
	}

	private void reportStart(MinecraftServer server) {
		TetherCrumbs.LOGGER.info("Tether Crumbs keeps the tethers on this server for everyone. {}", rules);
		for (ServerLevel level : server.getAllLevels()) {
			TetherCrumbs.LOGGER.info("Tether Crumbs loaded tethers in {}: {}", level.dimension().identifier(),
					TetherData.of(level).tethers().poleCount());
		}
	}

	/**
	 * Makes a player's own world go by their settings. Called by the client, on its game thread.
	 *
	 * @param running the server of the world the player is in, if it is their own
	 */
	public void useHostRules(ServerRules settings, @Nullable MinecraftServer running) {
		hostRules = settings;
		if (running != null) {
			running.execute(() -> {
				ServerRules changed = inForce(settings);
				// Most changes are to settings that are no rules.
				if (!changed.equals(rules)) {
					rules = changed;
					sendRulesToAll(running);
				}
			});
		}
	}

	private <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type,
			BiConsumer<ServerPlayer, T> handler) {
		ServerPlayNetworking.registerGlobalReceiver(type, (request, context) -> {
			ServerPlayer player = context.player();
			long now = Util.getMillis();
			if (rateLimits.computeIfAbsent(player.getUUID(), id -> new RateLimit(now)).allow(now)) {
				handler.accept(player, request);
			} else {
				TetherCrumbs.LOGGER.debug("Ignored {} from {}: too many requests", type.id(),
						player.getPlainTextName());
			}
		});
	}

	// Requests

	private void place(ServerPlayer player, boolean anchor) {
		place(player, new BlockSight(player.level()).polePosition(player), anchor);
	}

	private void placeAt(ServerPlayer player, PolePosition position, boolean anchor) {
		Refusal refusal = TetherRequests.checkPlace(position, player.getX(), player.getEyeY(), player.getZ(),
				new BlockSight(player.level())::hasSurface);
		if (refusal == null) {
			place(player, position, anchor);
		} else {
			refuse(player, refusal);
		}
	}

	private void place(ServerPlayer player, PolePosition position, boolean anchor) {
		Refusal refusal = rules.freePlacing() ? placeDrawn(player, position, anchor)
				: bodies.place(player, position, anchor);
		if (refusal != null) {
			refuse(player, refusal);
		}
	}

	private @Nullable Refusal placeDrawn(ServerPlayer player, PolePosition position, boolean anchor) {
		if (!rules.allowAnother(standing(player))) {
			return Refusal.TOO_MANY;
		}
		ServerLevel level = player.level();
		if (TetherData.of(level).tethers().poleInTheWay(position, rules.placing()) != TetherSet.NO_POLE) {
			return Refusal.TOO_CLOSE;
		}
		add(level, position, PoleKinds.DRAWN, player.getUUID(), anchor);
		return null;
	}

	private void remove(ServerPlayer player, int pole) {
		ServerLevel level = player.level();
		TetherSet tethers = TetherData.of(level).tethers();
		if (!isBody(tethers, pole)) {
			if (mayChange(player, tethers, pole)) {
				take(level, pole);
			}
			return;
		}
		Refusal refusal = TetherRequests.checkReach(tethers, pole, player.getX(), player.getEyeY(), player.getZ());
		if (refusal == null) {
			refusal = bodies.breakPole(level, tethers.position(pole), player);
		}
		if (refusal != null) {
			refuse(player, refusal);
		}
	}

	/** Whether there is such a pole and it is a block. Without the mod that has the blocks, those left of it are only drawn. */
	private boolean isBody(TetherSet tethers, int pole) {
		return bodies != null && tethers.contains(pole) && PoleKinds.isBlock(tethers.kind(pole));
	}

	/** Puts a pole into the set where none is in its way. */
	private void add(ServerLevel level, PolePosition position, int kind, @Nullable UUID owner, boolean anchor) {
		TetherData data = TetherData.of(level);
		TetherSet tethers = data.tethers();
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		Placement.Placed placed = tethers.placeAnyway(position, kind, anchor, owner, rules.placing(), new BlockSight(level));
		LineChanges lines = recorder.stop();
		changed(level, data, placed.others(), new TetherPayloads.PolePlaced(placed.id(), position, kind, anchor, owner,
				placed.linkedTo(), placed.others()));
		tellBodies(level, tethers, lines, PoleKinds.isBlock(kind) ? position : null);
	}

	/** Takes a pole that is there out of the set. */
	private void take(ServerLevel level, int pole) {
		TetherData data = TetherData.of(level);
		TetherSet tethers = data.tethers();
		PolePosition body = PoleKinds.isBlock(tethers.kind(pole)) ? tethers.position(pole) : null;
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		LinkChanges others = tethers.remove(pole, rules.placing(), new BlockSight(level));
		LineChanges lines = recorder.stop();
		changed(level, data, others, new TetherPayloads.PoleRemoved(pole, others));
		tellBodies(level, tethers, lines, body);
	}

	// What the blocks tell

	/**
	 * The block of a pole is there, whatever put it there, so the pole is too: nothing is asked of the rules but how poles are
	 * linked, and poles that are in its way are removed, see {@link TetherSet#poleGivingWay}.
	 *
	 * @param position on the block grid
	 * @param kind     one of the {@link PoleKinds} that are blocks
	 * @param owner    who placed it, if that is known
	 */
	public void bodyPlaced(ServerLevel level, PolePosition position, int kind, @Nullable UUID owner, boolean anchor) {
		TetherSet tethers = TetherData.of(level).tethers();
		for (int pole = tethers.poleGivingWay(position, rules.placing()); pole != TetherSet.NO_POLE;
				pole = tethers.poleGivingWay(position, rules.placing())) {
			take(level, pole);
		}
		add(level, position, kind, owner, anchor);
	}

	/** The block of the pole in this position's cell is gone, whatever took it away. Does nothing if it has no such pole. */
	public void bodyRemoved(ServerLevel level, PolePosition position) {
		TetherSet tethers = TetherData.of(level).tethers();
		int pole = tethers.poleInCell(position.cellX(), position.cellY(), position.cellZ());
		if (isBody(tethers, pole)) {
			take(level, pole);
		}
	}

	/** The block of the pole in this position's cell shows this now. Does nothing if the set has no such pole or knows it. */
	public void bodyAnchor(ServerLevel level, PolePosition position, boolean anchor) {
		TetherData data = TetherData.of(level);
		int pole = data.tethers().poleInCell(position.cellX(), position.cellY(), position.cellZ());
		if (isBody(data.tethers(), pole)) {
			setAnchor(level, data, pole, anchor);
		}
	}

	private void tellBodies(ServerLevel level, TetherSet tethers, LineChanges lines, @Nullable PolePosition pole) {
		if (bodies != null && (pole != null || !lines.isEmpty())) {
			bodies.changed(level, tethers, lines, pole);
		}
	}

	// Other requests

	private void switchAnchor(ServerPlayer player, int pole) {
		TetherData data = TetherData.of(player.level());
		TetherSet tethers = data.tethers();
		if (!mayChange(player, tethers, pole)) {
			return;
		}
		boolean anchor = !tethers.isAnchor(pole);
		if (!isBody(tethers, pole)) {
			setAnchor(player.level(), data, pole, anchor);
			return;
		}
		Refusal refusal = bodies.setAnchor(player.level(), tethers.position(pole), anchor);
		if (refusal != null) {
			refuse(player, refusal);
		}
	}

	private void setAnchor(ServerLevel level, TetherData data, int pole, boolean anchor) {
		if (data.tethers().setAnchor(pole, anchor)) {
			changed(level, data, new TetherPayloads.AnchorSwitched(pole, anchor));
		}
	}

	private void mark(ServerPlayer player, int pole, int mark) {
		TetherData data = TetherData.of(player.level());
		if (mayChange(player, data.tethers(), pole) && data.tethers().setMark(pole, mark)) {
			changed(player.level(), data, new TetherPayloads.PoleMarked(pole, mark));
		}
	}

	private boolean mayChange(ServerPlayer player, TetherSet tethers, int pole) {
		Refusal refusal = TetherRequests.checkChange(tethers, pole, player.getUUID(), isOperator(player), player.getX(),
				player.getEyeY(), player.getZ(), rules);
		if (refusal != null) {
			refuse(player, refusal);
		}
		return refusal == null;
	}

	private void upload(ServerPlayer player, TetherPayloads.Upload request) {
		if (!uploading.remove(player.getUUID())) {
			TetherCrumbs.LOGGER.debug("Ignored an upload from {}: not asked for", player.getPlainTextName());
			return;
		}
		TetherSnapshot uploaded;
		try {
			uploaded = TetherNbt.decode(request.tethers());
		} catch (IOException e) {
			TetherCrumbs.LOGGER.debug("An upload is not in order", e);
			refuse(player, Refusal.UPLOAD_UNREADABLE);
			return;
		}
		Refusal refusal = TetherRequests.checkUpload(uploaded.poleCount(), rules);
		if (refusal != null) {
			refuse(player, refusal);
			return;
		}
		ServerLevel level = player.level();
		TetherData data = TetherData.of(level);
		TetherSet tethers = data.tethers();
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		int added = TetherRequests.merge(tethers, uploaded, player.getUUID(), standing(player), rules);
		LineChanges lines = recorder.stop();
		if (added > 0) {
			data.setDirty();
			sendTethersToAll(level);
			tellBodies(level, tethers, lines, null);
		}
		TetherCrumbs.LOGGER.info("Tether Crumbs: {} uploaded {} tethers to {}, of which {} were added",
				player.getPlainTextName(), uploaded.poleCount(), level.dimension().identifier(), added);
		player.sendSystemMessage(Component.translatable("tethercrumbs.command.upload.done", added,
				uploaded.poleCount()));
	}

	/** How many poles that are only drawn a player has in all dimensions, or 0 if the rules do not ask. */
	private int standing(ServerPlayer player) {
		int count = 0;
		if (rules.tethersPerPlayer() > 0) {
			for (ServerLevel level : player.level().getServer().getAllLevels()) {
				count += TetherData.of(level).tethers().countOwnedBy(player.getUUID());
			}
		}
		return count;
	}

	/** Whether someone may do what operators may, as the player whose own world it is always can. */
	static boolean isOperator(ServerPlayer player) {
		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
				|| player.level().getServer().isSingleplayerOwner(player.nameAndId());
	}

	// What the commands do

	public ServerRules rules() {
		return rules;
	}

	/** Only for a dedicated server. */
	void reloadRules(MinecraftServer server) {
		rules = inForce(ServerRules.read(rulesFile));
		TetherCrumbs.LOGGER.info("Tether Crumbs read its rules again. {}", rules);
		sendRulesToAll(server);
	}

	/**
	 * What came of clearing.
	 *
	 * @param removed   how many poles are gone
	 * @param returning how many are blocks in chunks that are not loaded, and come back with these
	 */
	record Cleared(int removed, int returning) {
	}

	Cleared clearAll(ServerLevel level) {
		TetherData data = TetherData.of(level);
		TetherSet tethers = data.tethers();
		int count = tethers.poleCount();
		if (count == 0) {
			return new Cleared(0, 0);
		}
		IntList all = new IntArrayList(count);
		tethers.forEachCell(cell -> tethers.forEachPoleIn(cell, all::add));
		List<PolePosition> blocks = bodiesAmong(tethers, all);
		LineChanges lines = LineChanges.allRemoved(tethers);
		data.replace(tethers.emptied());
		return cleared(level, data, count, blocks, lines);
	}

	/** Those within a radius. Links what is left around them anew. */
	Cleared clear(ServerLevel level, double x, double y, double z, int radius) {
		TetherData data = TetherData.of(level);
		TetherSet tethers = data.tethers();
		IntList within = tethers.nearestPoles(x, y, z, radius, Integer.MAX_VALUE);
		if (within.isEmpty()) {
			return new Cleared(0, 0);
		}
		List<PolePosition> blocks = bodiesAmong(tethers, within);
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		int count = tethers.clear(x, y, z, radius, rules.placing(), new BlockSight(level));
		LineChanges lines = recorder.stop();
		data.setDirty();
		return cleared(level, data, count, blocks, lines);
	}

	private List<PolePosition> bodiesAmong(TetherSet tethers, IntList poles) {
		List<PolePosition> found = new ArrayList<>();
		poles.forEach((int pole) -> {
			if (isBody(tethers, pole)) {
				found.add(tethers.position(pole));
			}
		});
		return found;
	}

	/** The poles are out of the set already, so that the hooks of their blocks find nothing more to do. */
	private Cleared cleared(ServerLevel level, TetherData data, int count, List<PolePosition> blocks, LineChanges lines) {
		sendTethersToAll(level);
		int returning = 0;
		for (PolePosition block : blocks) {
			if (!bodies.takeOut(level, block)) {
				returning++;
			}
		}
		tellBodies(level, data.tethers(), lines, null);
		return new Cleared(count - returning, returning);
	}

	/** Decides anew about the links of the poles within a radius, by the rules as they are now. */
	LinkChanges relink(ServerLevel level, double x, double y, double z, int radius) {
		TetherData data = TetherData.of(level);
		TetherSet tethers = data.tethers();
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		LinkChanges changes = tethers.relink(x, y, z, radius, rules.placing(), new BlockSight(level));
		LineChanges lines = recorder.stop();
		if (!changes.isEmpty()) {
			data.setDirty();
			sendTethersToAll(level);
			tellBodies(level, tethers, lines, null);
		}
		return changes;
	}

	/** @return whether the player has the mod, which will now send its tethers */
	boolean askForUpload(ServerPlayer player) {
		if (!ServerPlayNetworking.canSend(player, TetherPayloads.UploadWanted.TYPE)) {
			return false;
		}
		uploading.add(player.getUUID());
		send(player, new TetherPayloads.UploadWanted());
		return true;
	}

	// Telling players

	private void changed(ServerLevel level, TetherData data, LinkChanges others, CustomPacketPayload change) {
		if (TetherPayloads.canTell(others)) {
			changed(level, data, change);
		} else {
			data.setDirty();
			sendTethersToAll(level);
		}
	}

	private void changed(ServerLevel level, TetherData data, CustomPacketPayload change) {
		data.setDirty();
		PlayerLookup.level(level).forEach(player -> send(player, change));
	}

	private void refuse(ServerPlayer player, Refusal reason) {
		TetherCrumbs.LOGGER.debug("Refused {}: {}", player.getPlainTextName(), reason);
		send(player, new TetherPayloads.Refused(reason));
	}

	private void sendRules(ServerPlayer player) {
		send(player, new TetherPayloads.Hello(TetherPayloads.VERSION, rules));
	}

	private void sendRulesToAll(MinecraftServer server) {
		PlayerLookup.all(server).forEach(this::sendRules);
	}

	private void sendTethers(ServerPlayer player, ServerLevel level) {
		send(player, new TetherPayloads.WholeSet(TetherData.of(level).tethers().snapshot()));
	}

	/** After much has changed at once, which is rare and simpler to tell this way than change by change. */
	private void sendTethersToAll(ServerLevel level) {
		TetherPayloads.WholeSet all = new TetherPayloads.WholeSet(TetherData.of(level).tethers().snapshot());
		PlayerLookup.level(level).forEach(player -> send(player, all));
	}

	/** Only to those who have the mod, in a version that knows the payload. */
	private static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}
