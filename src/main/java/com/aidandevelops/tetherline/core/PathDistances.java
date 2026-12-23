package com.aidandevelops.tetherline.core;

import java.util.Arrays;
import java.util.function.IntConsumer;

/**
 * The path distance of every pole in a {@link TetherSnapshot} to its nearest anchor, computed from scratch. Computing
 * it needs nothing but the snapshot, so it can be done on any thread; {@link TetherSet#applyDistances} then takes the
 * result if the set has not changed since.
 */
public final class PathDistances {
	/** The version of the set the snapshot was taken from. */
	final long version;
	/** In the snapshot's order. */
	final double[] distance;

	private PathDistances(long version, double[] distance) {
		this.version = version;
		this.distance = distance;
	}

	/** Dijkstra from all anchors at once: O((poles + links) log poles). */
	public static PathDistances compute(TetherSnapshot snapshot) {
		int poles = snapshot.poleCount();
		double[] distance = new double[poles];
		Arrays.fill(distance, TetherSet.UNREACHABLE);
		SlotQueue queue = new SlotQueue();
		for (int pole = 0; pole < poles; pole++) {
			if (snapshot.isAnchor(pole)) {
				distance[pole] = 0;
				queue.push(0, pole);
			}
		}
		relax(queue, snapshot.linkTable(), snapshot.x, snapshot.y, snapshot.z, distance, pole -> { });
		return new PathDistances(snapshot.version, distance);
	}

	/**
	 * Lowers distances outward from the queued poles until none can be lowered further. Only touches poles whose
	 * distance changes, and their direct neighbours.
	 *
	 * @param onLowered told each slot that was lowered, possibly more than once
	 */
	static void relax(SlotQueue queue, LinkTable links, int[] x, int[] y, int[] z, double[] distance,
			IntConsumer onLowered) {
		while (!queue.isEmpty()) {
			long entry = queue.pop();
			int pole = SlotQueue.slot(entry);
			// A pole lowered again after it was queued has a newer entry, which is the one to follow.
			if (!SlotQueue.hasKey(entry, distance[pole])) {
				continue;
			}
			for (int edge = links.first(pole); edge != LinkTable.END; edge = links.next(edge)) {
				int neighbour = links.target(edge);
				double through = distance[pole] + length(x, y, z, pole, neighbour);
				if (through < distance[neighbour]) {
					distance[neighbour] = through;
					queue.push(through, neighbour);
					onLowered.accept(neighbour);
				}
			}
		}
	}

	/** Head to head, in blocks. The same in both directions to the last bit. */
	static double length(int[] x, int[] y, int[] z, int a, int b) {
		double dx = (double) x[a] - x[b];
		double dy = ((double) y[a] - y[b]) / 16;
		double dz = (double) z[a] - z[b];
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
