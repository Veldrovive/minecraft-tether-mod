package com.aidandevelops.tetherline.client;

import java.util.HashSet;
import java.util.Set;

import it.unimi.dsi.fastutil.ints.IntList;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * A pole that lights its surroundings. Known by its values alone, so that a light that is still wanted as it was is
 * equal to the one that is there, and one that changed is a different one.
 *
 * @param ySixteenths of the pole's base, as in {@link TetherSet}
 * @param brightness a light level, 1 to 15
 */
public record PoleLight(int blockX, int ySixteenths, int blockZ, int brightness) {
	/** More than this and the light engine would have too much to do. */
	static final int MAX_LIGHTS = 64;
	/** In blocks. Farther away the light on the ground is hardly seen. */
	static final double RANGE = 48.0;

	/** The poles that should give off light for someone at a point: the nearest ones, if the settings allow any. */
	static Set<PoleLight> around(TetherSet tethers, double x, double y, double z, TetherlineConfig config) {
		Set<PoleLight> lights = new HashSet<>();
		if (config.polesCastLight) {
			IntList nearest = tethers.nearestPoles(x, y, z, RANGE, MAX_LIGHTS);
			for (int i = 0; i < nearest.size(); i++) {
				int id = nearest.getInt(i);
				lights.add(new PoleLight(tethers.blockX(id), tethers.ySixteenths(id), tethers.blockZ(id),
						tethers.isAnchor(id) ? config.anchorBrightness : config.poleBrightness));
			}
		}
		return lights;
	}
}
