package com.aidandevelops.tetherline.core;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * Links that go and links that come, by the ids of their poles. Each list holds pairs, one after the other, the lower id
 * first in each, and no pair is in them twice.
 */
public record LinkChanges(IntList removed, IntList added) {
	public static final LinkChanges NONE = new LinkChanges(IntList.of(), IntList.of());

	/** @throws IllegalArgumentException if a list is not as described */
	public LinkChanges {
		LongOpenHashSet seen = new LongOpenHashSet();
		check(removed, seen);
		check(added, seen);
	}

	private static void check(IntList pairs, LongOpenHashSet seen) {
		if (pairs.size() % 2 != 0) {
			throw new IllegalArgumentException("A pair of poles is cut short");
		}
		for (int i = 0; i < pairs.size(); i += 2) {
			int lower = pairs.getInt(i);
			int higher = pairs.getInt(i + 1);
			if (lower < 0 || lower >= higher) {
				throw new IllegalArgumentException("Not the poles of a link: " + lower + " and " + higher);
			}
			if (!seen.add((long) lower << 32 | higher)) {
				throw new IllegalArgumentException("A link is repeated");
			}
		}
	}

	public boolean isEmpty() {
		return removed.isEmpty() && added.isEmpty();
	}

	public int removedCount() {
		return removed.size() / 2;
	}

	public int addedCount() {
		return added.size() / 2;
	}
}
