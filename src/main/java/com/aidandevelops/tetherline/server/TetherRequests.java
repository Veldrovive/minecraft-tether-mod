package com.aidandevelops.tetherline.server;

import java.util.UUID;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.config.ServerRules;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.core.TetherSnapshot;
import com.aidandevelops.tetherline.network.Refusal;

/** What a player may do to a set, apart from what {@link TetherSet#place} looks at itself. */
final class TetherRequests {
	/**
	 * How far from the eyes a pole can be that is removed or switched, in blocks. A client goes by 6; it can be a little
	 * ahead of what the server knows of the player.
	 */
	private static final double REACH = 8.0;
	/** Reaches the top of either kind of pole, in blocks. */
	private static final double POLE_HEIGHT = 1.5;

	private TetherRequests() {
	}

	/** @return why a pole may not be removed or switched by this player, or null if it may */
	static @Nullable Refusal checkChange(TetherSet tethers, int pole, UUID player, boolean operator, double eyeX,
			double eyeY, double eyeZ, ServerRules rules) {
		if (!tethers.contains(pole)) {
			return Refusal.GONE;
		}
		double foot = tethers.ySixteenths(pole) / 16.0;
		double dx = tethers.blockX(pole) + 0.5 - eyeX;
		double dy = Math.clamp(eyeY, foot, foot + POLE_HEIGHT) - eyeY;
		double dz = tethers.blockZ(pole) + 0.5 - eyeZ;
		// The other way round, a position that is not a number would be within reach.
		if (!(dx * dx + dy * dy + dz * dz <= REACH * REACH)) {
			return Refusal.OUT_OF_REACH;
		}
		return rules.allowChange(tethers.owner(pole), player, operator) ? null : Refusal.NOT_YOURS;
	}

	/**
	 * Adds the poles of another set, as far as the rules let the player have them. One that would stand too close to a
	 * pole that is there already is taken to be that pole, so doing it again adds nothing. Of the links those within the
	 * rules are kept; whether blocks are in their way is not looked at, because the land there need not be loaded.
	 *
	 * @param standing how many poles the player has already
	 * @return how many poles were added
	 */
	static int merge(TetherSet tethers, TetherSnapshot added, UUID player, int standing, ServerRules rules) {
		TetherSet source = new TetherSet(added);
		double minSpacing = rules.placing().minSpacing();
		// Those that are there already come first, so that a new pole is linked to them whatever the order of the ids.
		Int2IntMap newIds = new Int2IntOpenHashMap();
		newIds.defaultReturnValue(TetherSet.NO_POLE);
		for (int pole = 0; pole < added.poleCount(); pole++) {
			int there = poleAt(tethers, added, pole, minSpacing);
			if (there != TetherSet.NO_POLE) {
				newIds.put(added.id(pole), there);
			}
		}
		int count = 0;
		for (int pole = 0; pole < added.poleCount() && rules.allowAnother(standing + count); pole++) {
			int id = added.id(pole);
			// Looked at again, because the other set may have been made with a smaller spacing.
			if (newIds.containsKey(id) || poleAt(tethers, added, pole, minSpacing) != TetherSet.NO_POLE) {
				continue;
			}
			IntList links = new IntArrayList();
			source.forEachNeighbour(id, neighbour -> {
				int there = newIds.get(neighbour);
				if (there != TetherSet.NO_POLE && links.size() < rules.linksPerPole() && !links.contains(there)
						&& source.length(id, neighbour) <= rules.linkDistance()) {
					links.add(there);
				}
			});
			newIds.put(id, tethers.nextId());
			tethers.add(tethers.nextId(), added.blockX(pole), added.ySixteenths(pole), added.blockZ(pole),
					added.isAnchor(pole), player, links);
			count++;
		}
		return count;
	}

	/** The pole of a set that is nearer to one of another set than two may be, or {@link TetherSet#NO_POLE}. */
	private static int poleAt(TetherSet tethers, TetherSnapshot added, int pole, double minSpacing) {
		IntList near = tethers.nearestPoles(added.blockX(pole) + 0.5, added.ySixteenths(pole) / 16.0,
				added.blockZ(pole) + 0.5, Math.nextDown(minSpacing), 1);
		return near.isEmpty() ? TetherSet.NO_POLE : near.getInt(0);
	}
}
