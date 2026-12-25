package com.aidandevelops.tethercrumbs.core;

import java.util.function.LongConsumer;
import java.util.function.LongPredicate;

import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;

/**
 * Which pole slots are in which {@link TetherCell}. Each cell is a linked list threaded through one array, so a pole
 * costs four bytes and no object.
 */
final class PoleGrid {
	static final int END = -1;

	private final Long2IntOpenHashMap firstInCell = new Long2IntOpenHashMap();
	private int[] nextInCell = IntArrays.EMPTY_ARRAY;

	PoleGrid() {
		firstInCell.defaultReturnValue(END);
	}

	void add(int slot, long cell) {
		nextInCell = IntArrays.grow(nextInCell, slot + 1, slot);
		nextInCell[slot] = firstInCell.put(cell, slot);
	}

	/** Costs a walk along the cell's list. */
	void remove(int slot, long cell) {
		int first = firstInCell.get(cell);
		if (first == slot) {
			if (nextInCell[slot] == END) {
				firstInCell.remove(cell);
			} else {
				firstInCell.put(cell, nextInCell[slot]);
			}
			return;
		}
		int previous = first;
		while (nextInCell[previous] != slot) {
			previous = nextInCell[previous];
		}
		nextInCell[previous] = nextInCell[slot];
	}

	int first(long cell) {
		return firstInCell.get(cell);
	}

	int next(int slot) {
		return nextInCell[slot];
	}

	/** How many cells hold a pole. */
	int cells() {
		return firstInCell.size();
	}

	/** Whether a cell that holds a pole is like this. */
	boolean anyCell(LongPredicate condition) {
		for (LongIterator cells = firstInCell.keySet().iterator(); cells.hasNext(); ) {
			if (condition.test(cells.nextLong())) {
				return true;
			}
		}
		return false;
	}

	void forEachCell(LongConsumer action) {
		firstInCell.keySet().forEach(action);
	}
}
