package com.aidandevelops.tethercrumbs.client;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * A pole that lights its surroundings. Known by its values alone, so that a light that is still wanted as it was is
 * equal to the one that is there, and one that changed is a different one.
 *
 * @param id of the pole
 * @param brightness a light level, 1 to 15
 */
public record PoleLight(int id, PolePosition position, int brightness) {
	/** More than this and the light engine would have too much to do. */
	static final int MAX_LIGHTS = 64;
	/** In blocks. Farther away the light on the ground is hardly seen. */
	static final double RANGE = 48.0;

	/** The poles that may give off light for someone at a point, nearest first, if the settings allow any. */
	static List<PoleLight> around(TetherSet tethers, double x, double y, double z, TetherCrumbsConfig config) {
		if (!config.polesCastLight) {
			return List.of();
		}
		IntList nearest = tethers.nearestPoles(x, y, z, RANGE, MAX_LIGHTS);
		List<PoleLight> lights = new ArrayList<>(nearest.size());
		for (int i = 0; i < nearest.size(); i++) {
			int id = nearest.getInt(i);
			lights.add(new PoleLight(id, tethers.position(id),
					tethers.isAnchor(id) ? config.anchorBrightness : config.poleBrightness));
		}
		return lights;
	}

	/** The block its light comes from. */
	BlockPos head() {
		return BlockPos.containing(position.headX(), position.headY(), position.headZ());
	}

	double distanceToSquared(double x, double y, double z) {
		double dx = position.baseX() - x;
		double dy = position.baseY() - y;
		double dz = position.baseZ() - z;
		return dx * dx + dy * dy + dz * dz;
	}
}
