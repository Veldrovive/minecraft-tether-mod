package com.aidandevelops.tethercrumbs.dev;

import java.util.Locale;

import it.unimi.dsi.fastutil.ints.IntArrayList;

import com.aidandevelops.tethercrumbs.core.TetherSet;

/** A tether set as text, one line a pole in order of id, so that two runs of the game can be compared. */
final class TetherDump {
	/**
	 * In the game folder: written at the end of {@code play}, {@code mounts}, {@code marks} and {@code crafted}, compared by
	 * {@code play-verify}.
	 */
	static final String FILE = "tethercrumbs-selftest.txt";

	private TetherDump() {
	}

	static String of(TetherSet set) {
		IntArrayList ids = new IntArrayList();
		set.forEachCell(cell -> set.forEachPoleIn(cell, ids::add));
		ids.sort(null);
		StringBuilder text = new StringBuilder();
		for (int id : ids) {
			IntArrayList neighbours = new IntArrayList();
			set.forEachNeighbour(id, neighbours::add);
			neighbours.sort(null);
			text.append(String.format(Locale.ROOT,
					"%d %s of kind %d at %s, mark %d, %.3f and %d links to the anchor, linked to %s%n", id,
					set.isAnchor(id) ? "anchor" : "pole", set.kind(id), set.position(id), set.mark(id), set.distance(id),
					set.hops(id), neighbours));
		}
		return text.toString();
	}
}
