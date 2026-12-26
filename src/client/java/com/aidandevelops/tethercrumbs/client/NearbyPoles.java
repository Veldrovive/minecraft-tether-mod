package com.aidandevelops.tethercrumbs.client;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.TetherCell;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * Whether there is any pole that whatever goes by the player's surroundings could have to do with. Asked by all of it, and
 * before anything else, so that where there are no poles the mod costs a few comparisons a tick.
 */
final class NearbyPoles {
	/** At the least, in blocks: the farthest that a pole gives light, which is farther than it can be looked at. */
	private static final double MIN_REACH = TetherLight.RANGE;
	/** Added to the length of a link: it goes from head to head, and cells go by the bases. */
	private static final double SLACK = 8.0;

	private @Nullable TetherSet set;
	private long version;
	private long cell;
	private double linkDistance;
	private boolean any;

	/** Lets go of the set. */
	void forget() {
		set = null;
	}

	/**
	 * Looks only if the set has changed or the player is in another cell than the last time.
	 *
	 * @param linkDistance the longest link that a pole placed now could have
	 */
	boolean around(TetherSet tethers, double x, double y, double z, double linkDistance) {
		if (tethers.poleCount() == 0) {
			return false;
		}
		long now = TetherCell.containing(Mth.floor(x), Mth.floor(y * 16.0), Mth.floor(z));
		if (tethers != set || tethers.version() != version || now != cell || linkDistance != this.linkDistance) {
			set = tethers;
			version = tethers.version();
			cell = now;
			this.linkDistance = linkDistance;
			any = tethers.hasPolesAround(now, Mth.ceil(Math.max(MIN_REACH, linkDistance + SLACK) / TetherCell.SIZE));
		}
		return any;
	}
}
