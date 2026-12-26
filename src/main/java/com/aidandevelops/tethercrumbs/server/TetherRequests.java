package com.aidandevelops.tethercrumbs.server;

import java.util.UUID;
import java.util.function.Predicate;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;
import com.aidandevelops.tethercrumbs.network.Refusal;
import com.aidandevelops.tethercrumbs.network.TetherPayloads;

/** What a player may do to a set, apart from what {@link TetherSet#place} looks at itself. */
final class TetherRequests {
	/**
	 * How far from the eyes a pole can be that is removed, switched or marked, or the base of one that is placed on a surface, in
	 * blocks. A client goes by 6 and by the player's reach; it can be a little ahead of what the server knows of them.
	 */
	private static final double REACH = 8.0;
	/** Reaches the top of either kind of pole, in blocks. */
	private static final double POLE_HEIGHT = 1.5;

	private TetherRequests() {
	}

	/** @return why a pole may not be removed, switched or marked by this player, or null if it may */
	static @Nullable Refusal checkChange(TetherSet tethers, int pole, UUID player, boolean operator, double eyeX,
			double eyeY, double eyeZ, ServerRules rules) {
		Refusal refusal = checkReach(tethers, pole, eyeX, eyeY, eyeZ);
		if (refusal != null) {
			return refusal;
		}
		return rules.allowChange(tethers.owner(pole), player, operator) ? null : Refusal.NOT_YOURS;
	}

	/** @return why a pole that is a block may not be broken, or null if it may: whose it is does not matter, as for any block */
	static @Nullable Refusal checkReach(TetherSet tethers, int pole, double eyeX, double eyeY, double eyeZ) {
		if (!tethers.contains(pole)) {
			return Refusal.GONE;
		}
		return isWithinReach(tethers.position(pole), POLE_HEIGHT, eyeX, eyeY, eyeZ) ? null : Refusal.OUT_OF_REACH;
	}

	/** @return why a player may not upload so many poles, or null if they may */
	static @Nullable Refusal checkUpload(int poles, ServerRules rules) {
		if (!rules.freePlacing()) {
			return Refusal.NO_FREE_PLACING;
		}
		return poles > TetherPayloads.MAX_UPLOADED_POLES ? Refusal.UPLOAD_TOO_LARGE : null;
	}

	/**
	 * @param hasSurface whether a pole can be fixed to something at a position; only asked near the eyes
	 * @return why a pole may not be placed at a position the player's client came up with, or null if it may
	 */
	static @Nullable Refusal checkPlace(PolePosition position, double eyeX, double eyeY, double eyeZ,
			Predicate<PolePosition> hasSurface) {
		if (!isWithinReach(position, 0.0, eyeX, eyeY, eyeZ)) {
			return Refusal.OUT_OF_REACH;
		}
		return hasSurface.test(position) ? null : Refusal.NO_SURFACE;
	}

	/** @param height how much of the pole counts, from its base, in blocks */
	private static boolean isWithinReach(PolePosition pole, double height, double eyeX, double eyeY, double eyeZ) {
		Mount mount = pole.mount();
		double dx = pole.baseX() - eyeX;
		double dy = pole.baseY() - eyeY;
		double dz = pole.baseZ() - eyeZ;
		// To the point of the pole that is nearest to the eyes.
		double along = Math.clamp(-(dx * mount.x + dy * mount.y + dz * mount.z), 0.0, height);
		dx += along * mount.x;
		dy += along * mount.y;
		dz += along * mount.z;
		// A position that is not a number is not within reach.
		return dx * dx + dy * dy + dz * dz <= REACH * REACH;
	}

	/**
	 * Adds the poles of another set, all of them as only drawn, as far as the rules let the player have them. One that would stand too close to a
	 * pole that is there already is taken to be that pole, which stays as it is, so doing it again adds nothing. Of the links those within the
	 * rules are kept; whether blocks are in their way is not looked at, because the land there need not be loaded.
	 *
	 * @param standing how many poles the player has already
	 * @return how many poles were added
	 */
	static int merge(TetherSet tethers, TetherSnapshot added, UUID player, int standing, ServerRules rules) {
		TetherSet source = new TetherSet(added);
		TetherRules placing = rules.placing();
		// Those that are there already come first, so that a new pole is linked to them whatever the order of the ids.
		Int2IntMap newIds = new Int2IntOpenHashMap();
		newIds.defaultReturnValue(TetherSet.NO_POLE);
		for (int pole = 0; pole < added.poleCount(); pole++) {
			int there = tethers.poleInTheWay(added.position(pole), placing);
			if (there != TetherSet.NO_POLE) {
				newIds.put(added.id(pole), there);
			}
		}
		int count = 0;
		for (int pole = 0; pole < added.poleCount() && rules.allowAnother(standing + count); pole++) {
			int id = added.id(pole);
			// Looked at again, because two poles of the other set can be closer than is allowed now, as in one cell.
			if (newIds.containsKey(id) || tethers.poleInTheWay(added.position(pole), placing) != TetherSet.NO_POLE) {
				continue;
			}
			IntList links = new IntArrayList();
			source.forEachNeighbour(id, neighbour -> {
				int there = newIds.get(neighbour);
				if (there != TetherSet.NO_POLE && links.size() < TetherSet.MAX_LINKS_TO_LOWER && !links.contains(there)
						&& source.length(id, neighbour) <= rules.linkDistance()) {
					links.add(there);
				}
			});
			int newId = tethers.nextId();
			newIds.put(id, newId);
			tethers.add(newId, added.position(pole), added.isAnchor(pole), player, links);
			tethers.setMark(newId, added.mark(pole));
			count++;
		}
		return count;
	}
}
