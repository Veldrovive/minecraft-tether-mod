package com.aidandevelops.tethercrumbs.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * A light at the head of a pole or on the line between two. Known by its values alone, so that a light that is still
 * wanted as it was is equal to the one that is there, and one that changed is a different one.
 *
 * @param x with {@code y} and {@code z}, where its light comes from
 * @param brightness a light level, 1 to 15
 */
public record TetherLight(Source source, double x, double y, double z, int brightness) {
	/** More than this and the light engine would have too much to do. */
	static final int MAX_LIGHTS = 64;
	/** In blocks. Farther away the light on the ground is hardly seen. */
	static final double RANGE = 48.0;
	/** The lights of a line are no farther apart than this, nor from the poles at its ends, in blocks. */
	private static final double LINE_SPACING = 8.0;

	/**
	 * What gives the light, which stays the same however bright it is.
	 *
	 * @param pole     its id; for a line, that of the pole with the lower id
	 * @param linkedTo id of the pole at the other end of the line, or {@link TetherSet#NO_POLE} if it is the pole itself
	 * @param index    which of the lights of the line, from 0
	 */
	public record Source(int pole, int linkedTo, int index) {
		static Source of(int pole) {
			return new Source(pole, TetherSet.NO_POLE, 0);
		}

		boolean isOnLine() {
			return linkedTo != TetherSet.NO_POLE;
		}
	}

	/**
	 * What may give off light for someone at a point, nearest first, as far as the settings allow any. Of lines, those that
	 * lead to the poles nearest to that point.
	 */
	static List<TetherLight> around(TetherSet tethers, double x, double y, double z, TetherCrumbsConfig config) {
		if (!config.polesCastLight && !config.linesCastLight) {
			return List.of();
		}
		IntList poles = tethers.nearestPoles(x, y, z, RANGE, MAX_LIGHTS);
		List<TetherLight> lights = new ArrayList<>();
		if (config.polesCastLight) {
			poles.forEach(id -> {
				PolePosition pole = tethers.position(id);
				lights.add(new TetherLight(Source.of(id), pole.headX(), pole.headY(), pole.headZ(),
						tethers.isAnchor(id) ? config.anchorBrightness : config.poleBrightness));
			});
		}
		if (config.linesCastLight) {
			IntOpenHashSet done = new IntOpenHashSet(poles.size());
			poles.forEach(id -> {
				done.add(id);
				tethers.forEachNeighbour(id, neighbour -> {
					if (!done.contains(neighbour)) {
						addLine(lights, tethers, Math.min(id, neighbour), Math.max(id, neighbour), config.lineBrightness);
					}
				});
			});
			lights.removeIf(light -> light.source.isOnLine() && light.distanceToSquared(x, y, z) > RANGE * RANGE);
		}
		// Leaves equals in their order, so that a pole comes before a line.
		lights.sort(Comparator.comparingDouble(light -> light.distanceToSquared(x, y, z)));
		return lights.size() <= MAX_LIGHTS ? lights : List.copyOf(lights.subList(0, MAX_LIGHTS));
	}

	/** On the straight line between the heads, which is known to be clear, not on the drooping one that is drawn. */
	private static void addLine(List<TetherLight> lights, TetherSet tethers, int lowerId, int higherId, int brightness) {
		PolePosition from = tethers.position(lowerId);
		PolePosition to = tethers.position(higherId);
		int count = countOnLine(tethers.length(lowerId, higherId));
		for (int i = 0; i < count; i++) {
			double t = (i + 1.0) / (count + 1.0);
			lights.add(new TetherLight(new Source(lowerId, higherId, i), Mth.lerp(t, from.headX(), to.headX()),
					Mth.lerp(t, from.headY(), to.headY()), Mth.lerp(t, from.headZ(), to.headZ()), brightness));
		}
	}

	/** How many lights a line of this length has, all at equal distances from each other and from its ends. */
	public static int countOnLine(double length) {
		return Math.max(0, Mth.ceil(length / LINE_SPACING) - 1);
	}

	/** The block its light comes from. */
	BlockPos block() {
		return BlockPos.containing(x, y, z);
	}

	double distanceToSquared(double toX, double toY, double toZ) {
		return Mth.lengthSquared(x - toX, y - toY, z - toZ);
	}
}
