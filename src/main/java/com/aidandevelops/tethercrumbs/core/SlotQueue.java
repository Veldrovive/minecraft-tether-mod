package com.aidandevelops.tethercrumbs.core;

import it.unimi.dsi.fastutil.longs.LongHeapPriorityQueue;

/**
 * Pole slots in order of a non-negative key, lowest first, then by slot. An entry is one long: the key as a float in
 * the upper half (the bits of non-negative floats sort like the floats) and the slot in the lower. As a float the
 * key is exact for squared distances between poles up to 256 blocks apart; elsewhere it is close enough for order.
 */
final class SlotQueue {
	private final LongHeapPriorityQueue heap = new LongHeapPriorityQueue();

	void push(double key, int slot) {
		heap.enqueue((long) Float.floatToIntBits((float) key) << 32 | slot);
	}

	long pop() {
		return heap.dequeueLong();
	}

	boolean isEmpty() {
		return heap.isEmpty();
	}

	void clear() {
		heap.clear();
	}

	static int slot(long entry) {
		return (int) entry;
	}

	static boolean hasKey(long entry, double key) {
		return (int) (entry >> 32) == Float.floatToIntBits((float) key);
	}
}
