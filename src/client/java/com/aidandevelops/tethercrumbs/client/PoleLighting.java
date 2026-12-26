package com.aidandevelops.tethercrumbs.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * Keeps the poles around the player and the lines between them lit where their light can be seen: where the world is darker
 * than they are bright. Each light that goes on or off has the world around it meshed again, by the game's own threads, and that
 * is by far the most that this mod costs. So a few times a second one of them does and no more, those that matter most
 * first. Does nothing without a mod that makes the light. Game thread only.
 */
public final class PoleLighting {
	private static final int TICKS_BETWEEN_UPDATES = 5;
	/** A light this near, in blocks, goes on before anything else happens. */
	private static final double NEXT_TO_PLAYER = 16.0;

	/** What makes the light. */
	public interface LightEngine {
		void add(TetherLight light);

		/** Does nothing if the engine has already let go of the light by itself. */
		void remove(TetherLight light);
	}

	/** How bright the world is without any of these lights: the greater of the light of blocks and that of the sky at this hour. */
	@FunctionalInterface
	public interface WorldLight {
		int at(BlockPos block);
	}

	private final List<TetherLight> lit = new ArrayList<>();
	private @Nullable LightEngine engine;
	private int ticksSinceUpdate;
	private boolean switchedLast;
	private boolean lastWentOn;

	/** The lights there can be in range, nearest first, and the blocks they come from. */
	private List<TetherLight> near = List.of();
	private final List<BlockPos> blocks = new ArrayList<>();
	/** Which of them are to be lit, as of the last update. */
	private final boolean[] wanted = new boolean[TetherLight.MAX_LIGHTS];

	/** What {@link #near} was worked out from. */
	private @Nullable TetherSet knownSet;
	private long knownVersion;
	private long knownBlock;
	private boolean polesCastLight;
	private int poleBrightness;
	private int anchorBrightness;
	private boolean linesCastLight;
	private int lineBrightness;

	/** May come before or after the mod's own start: which one the game does first is not known. */
	public void connect(LightEngine lightEngine) {
		engine = lightEngine;
	}

	/** How many lights are on, of poles and of lines. */
	public int lights() {
		return lit.size();
	}

	/**
	 * @param player where the player is, or null without one
	 * @param tethers those around the player, or null outside a world, while they are being loaded and
	 *                where the server does not allow light
	 * @param polesNear whether any of them is within {@link TetherLight#RANGE}; may be true if not
	 */
	public void tick(@Nullable Vec3 player, @Nullable TetherSet tethers, boolean polesNear, TetherCrumbsConfig config,
			WorldLight world) {
		if (engine == null) {
			return;
		}
		if (!polesNear && lit.isEmpty()) {
			knownSet = null;
			return;
		}
		if (tethers != knownSet) {
			// Another dimension, where even the same place is a new light: the engine forgets all lights on the way.
			lit.forEach(engine::remove);
			lit.clear();
			knownSet = tethers;
			knownVersion = -1;
			takeIn(config);
			ticksSinceUpdate = TICKS_BETWEEN_UPDATES;
		}
		if (tethers == null || player == null) {
			return;
		}
		ticksSinceUpdate++;
		boolean otherSettings = polesCastLight != config.polesCastLight || poleBrightness != config.poleBrightness
				|| anchorBrightness != config.anchorBrightness || linesCastLight != config.linesCastLight
				|| lineBrightness != config.lineBrightness;
		if (ticksSinceUpdate >= TICKS_BETWEEN_UPDATES || otherSettings
				|| !switchedLast && tethers.version() != knownVersion) {
			update(player, tethers, otherSettings, config, world);
		}
	}

	private void update(Vec3 player, TetherSet tethers, boolean otherSettings, TetherCrumbsConfig config, WorldLight world) {
		ticksSinceUpdate = 0;
		long block = BlockPos.asLong(Mth.floor(player.x), Mth.floor(player.y), Mth.floor(player.z));
		if (otherSettings || tethers.version() != knownVersion || block != knownBlock) {
			knownVersion = tethers.version();
			knownBlock = block;
			takeIn(config);
			near = TetherLight.around(tethers, player.x, player.y, player.z, config);
			blocks.clear();
			near.forEach(light -> blocks.add(light.block()));
		}
		for (int i = 0; i < near.size(); i++) {
			wanted[i] = world.at(blocks.get(i)) < near.get(i).brightness();
		}
		switchedLast = switchOne(player, tethers);
		// Someone who changes these settings looks at what they do.
		while (otherSettings && switchedLast) {
			switchedLast = switchOne(player, tethers);
		}
	}

	private void takeIn(TetherCrumbsConfig config) {
		polesCastLight = config.polesCastLight;
		poleBrightness = config.poleBrightness;
		anchorBrightness = config.anchorBrightness;
		linesCastLight = config.linesCastLight;
		lineBrightness = config.lineBrightness;
	}

	/** @return whether there was anything to switch */
	private boolean switchOne(Vec3 player, TetherSet tethers) {
		int on = nearestToGoOn();
		int over = nearestOver(player, tethers);
		int off = farthestToGoOff(player);
		if (lit.size() >= TetherLight.MAX_LIGHTS && (over >= 0 || off >= 0)) {
			return over >= 0 ? putOut(over) : putOut(off);
		}
		double onDistance = on < 0 ? Double.POSITIVE_INFINITY : distanceSquared(near.get(on), player);
		double overDistance = over < 0 ? Double.POSITIVE_INFINITY : distanceSquared(lit.get(over), player);
		if (on >= 0 && onDistance <= NEXT_TO_PLAYER * NEXT_TO_PLAYER && onDistance < overDistance) {
			return light(on);
		}
		if (over >= 0) {
			return putOut(over);
		}
		if (on >= 0 && (off < 0 || !lastWentOn)) {
			return light(on);
		}
		return off >= 0 && putOut(off);
	}

	private static double distanceSquared(TetherLight light, Vec3 player) {
		return light.distanceToSquared(player.x, player.y, player.z);
	}

	private boolean light(int index) {
		TetherLight light = near.get(index);
		lit.add(light);
		engine.add(light);
		lastWentOn = true;
		return true;
	}

	/** Also puts on the light of the same source as it is now, if it is to be: what is around it is meshed again only once for both. */
	private boolean putOut(int index) {
		TetherLight before = lit.remove(index);
		engine.remove(before);
		lastWentOn = false;
		for (int i = 0; i < near.size(); i++) {
			if (wanted[i] && near.get(i).source().equals(before.source()) && !lit.contains(near.get(i))) {
				lit.add(near.get(i));
				engine.add(near.get(i));
			}
		}
		return true;
	}

	/** The index in {@link #near}, or -1. */
	private int nearestToGoOn() {
		for (int i = 0; i < near.size(); i++) {
			if (wanted[i] && !isLit(near.get(i).source())) {
				return i;
			}
		}
		return -1;
	}

	/** Of the lights whose pole or line is gone, or is another than it was: the index in {@link #lit}, or -1. */
	private int nearestOver(Vec3 player, TetherSet tethers) {
		int nearest = -1;
		double nearestDistance = Double.POSITIVE_INFINITY;
		for (int i = 0; i < lit.size(); i++) {
			TetherLight light = lit.get(i);
			double distance = distanceSquared(light, player);
			if (distance < nearestDistance && isOver(light, tethers)) {
				nearest = i;
				nearestDistance = distance;
			}
		}
		return nearest;
	}

	private boolean isOver(TetherLight light, TetherSet tethers) {
		TetherLight.Source source = light.source();
		if (source.isOnLine()) {
			return !linesCastLight || light.brightness() != lineBrightness
					|| !tethers.areLinked(source.pole(), source.linkedTo());
		}
		return !tethers.contains(source.pole())
				|| light.brightness() != (tethers.isAnchor(source.pole()) ? anchorBrightness : poleBrightness);
	}

	/** Of the lights that nobody would miss: the index in {@link #lit}, or -1. */
	private int farthestToGoOff(Vec3 player) {
		int farthest = -1;
		double farthestDistance = -1;
		for (int i = 0; i < lit.size(); i++) {
			double distance = distanceSquared(lit.get(i), player);
			if (distance > farthestDistance && !isWanted(lit.get(i).source())) {
				farthest = i;
				farthestDistance = distance;
			}
		}
		return farthest;
	}

	private boolean isWanted(TetherLight.Source source) {
		for (int i = 0; i < near.size(); i++) {
			if (near.get(i).source().equals(source)) {
				return wanted[i];
			}
		}
		return false;
	}

	private boolean isLit(TetherLight.Source source) {
		for (int i = 0; i < lit.size(); i++) {
			if (lit.get(i).source().equals(source)) {
				return true;
			}
		}
		return false;
	}
}
