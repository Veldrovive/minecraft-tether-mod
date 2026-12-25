package com.aidandevelops.tethercrumbs.render;

import java.util.function.IntConsumer;

import it.unimi.dsi.fastutil.HashCommon;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherCell;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * Asks for the light that a cell's mesh would have in it, at the same places and in the same order as {@link CellGeometry},
 * and makes one number of it. While that is the number of the mesh there is, a new one would be the same.
 */
final class CellLight implements TetherSet.LinkConsumer, IntConsumer {
	private @Nullable TetherSet set;
	private @Nullable LightSource light;
	private int originX;
	private int originY;
	private int originZ;
	private long signature;

	long signature(TetherSet tethers, long cell, LightSource source) {
		set = tethers;
		light = source;
		originX = TetherCell.x(cell) * TetherCell.SIZE;
		originY = TetherCell.y(cell) * TetherCell.SIZE;
		originZ = TetherCell.z(cell) * TetherCell.SIZE;
		signature = 0;
		tethers.forEachLinkIn(cell, this);
		tethers.forEachPoleIn(cell, this);
		// Not to keep a world that was left.
		set = null;
		light = null;
		return signature;
	}

	/** The signature of what came before and one more sample. */
	static long next(long signature, int light) {
		return HashCommon.mix(signature + light + 1);
	}

	@Override
	public void accept(int lowerId, int higherId) {
		PolePosition from = set.position(lowerId);
		PolePosition to = set.position(higherId);
		double fromX = from.headX() - originX;
		double fromY = from.headY() - originY;
		double fromZ = from.headZ() - originZ;
		double toX = to.headX() - originX;
		double toY = to.headY() - originY;
		double toZ = to.headZ() - originZ;
		int segments = RibbonCurve.segments(set.length(lowerId, higherId));
		for (int joint = 0; joint <= segments; joint++) {
			signature = next(signature, onLink(light, originX, originY, originZ, fromX, fromY, fromZ, toX, toY, toZ,
					(double) joint / segments));
		}
	}

	@Override
	public void accept(int id) {
		PolePosition pole = set.position(id);
		signature = next(signature, light.at(pole.headX(), pole.headY(), pole.headZ()));
	}

	/**
	 * The light at a point of a link between two heads that are given relative to an origin. On the straight line, which is
	 * known to be clear: the droop may dip into a block, where it is dark.
	 */
	static int onLink(LightSource light, int originX, int originY, int originZ, double fromX, double fromY, double fromZ,
			double toX, double toY, double toZ, double t) {
		return light.at(originX + fromX + (toX - fromX) * t, originY + fromY + (toY - fromY) * t,
				originZ + fromZ + (toZ - fromZ) * t);
	}
}
