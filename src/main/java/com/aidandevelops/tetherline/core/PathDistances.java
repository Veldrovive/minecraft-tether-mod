package com.aidandevelops.tetherline.core;

import java.util.Arrays;
import java.util.function.IntConsumer;

/**
 * The path distance of every pole in a {@link TetherSnapshot} to its nearest anchor, and the number of links on that way,
 * computed from scratch. Of ways that are equally long, the one with the fewest links counts, so both have one right
 * value, whatever order the poles are gone through in. Computing it needs nothing but the snapshot, so it can be done on
 * any thread; {@link TetherSet#applyDistances} then takes the result if the set has not changed since.
 */
public final class PathDistances {
	/** The version of the set the snapshot was taken from. */
	final long version;
	/** In the snapshot's order. */
	final double[] distance;
	/** As {@link TetherSet#hops}, in the snapshot's order. */
	final int[] hops;

	private PathDistances(long version, double[] distance, int[] hops) {
		this.version = version;
		this.distance = distance;
		this.hops = hops;
	}

	/** Dijkstra from all anchors at once: O((poles + links) log poles). */
	public static PathDistances compute(TetherSnapshot snapshot) {
		int poles = snapshot.poleCount();
		double[] distance = new double[poles];
		Arrays.fill(distance, TetherSet.UNREACHABLE);
		int[] hops = new int[poles];
		SlotQueue queue = new SlotQueue();
		for (int pole = 0; pole < poles; pole++) {
			if (snapshot.isAnchor(pole)) {
				distance[pole] = 0;
				queue.push(0, pole);
			}
		}
		relax(queue, snapshot.linkTable(), snapshot.x, snapshot.y, snapshot.z, snapshot.mount, distance,
				hops, pole -> { });
		return new PathDistances(snapshot.version, distance, hops);
	}

	/**
	 * Lowers distances outward from the queued poles until none can be lowered further, and with them the numbers of
	 * links. Only touches poles for which one of the two changes, and their direct neighbours.
	 *
	 * @param onLowered told each slot that was changed, possibly more than once
	 */
	static void relax(SlotQueue queue, LinkTable links, int[] x, int[] y, int[] z, byte[] mount, double[] distance,
			int[] hops, IntConsumer onLowered) {
		while (!queue.isEmpty()) {
			long entry = queue.pop();
			int pole = SlotQueue.slot(entry);
			// A pole lowered again after it was queued has a newer entry, which is the one to follow.
			if (!SlotQueue.hasKey(entry, distance[pole])) {
				continue;
			}
			for (int edge = links.first(pole); edge != LinkTable.END; edge = links.next(edge)) {
				int neighbour = links.target(edge);
				double through = distance[pole] + length(x, y, z, mount, pole, neighbour);
				if (isBetter(through, hops[pole] + 1, distance[neighbour], hops[neighbour])) {
					distance[neighbour] = through;
					hops[neighbour] = hops[pole] + 1;
					queue.push(through, neighbour);
					onLowered.accept(neighbour);
				}
			}
		}
	}

	/** Whether a way to an anchor is to be preferred to another: the shorter one, or of equal ones that with fewer links. */
	static boolean isBetter(double distance, int hops, double thanDistance, int thanHops) {
		return distance < thanDistance || distance == thanDistance && hops < thanHops;
	}

	/** Head to head, in blocks. The same in both directions to the last bit. */
	static double length(int[] x, int[] y, int[] z, byte[] mount, int a, int b) {
		return Math.sqrt(squaredLength(x, y, z, mount, a, b));
	}

	static double squaredLength(int[] x, int[] y, int[] z, byte[] mount, int a, int b) {
		return squaredLength(x[a], y[a], z[a], mount[a], x[b], y[b], z[b], mount[b]);
	}

	/** The mounts are packed, see {@link PolePosition#packedMount}. */
	static double length(int ax, int ay, int az, byte aMount, int bx, int by, int bz, byte bMount) {
		return Math.sqrt(squaredLength(ax, ay, az, aMount, bx, by, bz, bMount));
	}

	private static double squaredLength(int ax, int ay, int az, byte aMount, int bx, int by, int bz, byte bMount) {
		double dx = (double) ax - bx;
		double dy = ((double) ay - by) / 16;
		double dz = (double) az - bz;
		// Poles mounted alike, as nearly all are, are as far apart at their heads as they are at their bases.
		if (aMount != bMount) {
			PolePoints heads = PolePoints.HEADS;
			dx += heads.x[aMount] - heads.x[bMount];
			dy += heads.y[aMount] - heads.y[bMount];
			dz += heads.z[aMount] - heads.z[bMount];
		}
		return dx * dx + dy * dy + dz * dz;
	}
}
