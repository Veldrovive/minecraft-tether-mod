package com.aidandevelops.tethercrumbs.core;

import it.unimi.dsi.fastutil.ints.IntArrays;

/**
 * The links between pole slots. A link is a pair of directed edges, {@code e} and {@code e ^ 1}, and each pole has a
 * linked list of the edges leaving it. Everything lives in three int arrays: 4 bytes a pole and 16 a link.
 */
final class LinkTable {
	static final int END = -1;

	private int[] firstEdge = IntArrays.EMPTY_ARRAY;
	private int[] target = IntArrays.EMPTY_ARRAY;
	private int[] nextEdge = IntArrays.EMPTY_ARRAY;
	private int edgeEnd;
	/** Removed pairs, chained through {@code nextEdge} of their even edge. */
	private int firstFree = END;
	private int linkCount;

	/** Slots must be added in order, without gaps. */
	void addPole(int slot) {
		firstEdge = IntArrays.grow(firstEdge, slot + 1, slot);
		firstEdge[slot] = END;
	}

	void link(int a, int b) {
		int edge;
		if (firstFree != END) {
			edge = firstFree;
			firstFree = nextEdge[edge];
		} else {
			edge = edgeEnd;
			edgeEnd += 2;
			target = IntArrays.grow(target, edgeEnd, edge);
			nextEdge = IntArrays.grow(nextEdge, edgeEnd, edge);
		}
		attach(edge, a, b);
		attach(edge ^ 1, b, a);
		linkCount++;
	}

	private void attach(int edge, int from, int to) {
		target[edge] = to;
		nextEdge[edge] = firstEdge[from];
		firstEdge[from] = edge;
	}

	void removeLinksOf(int slot) {
		int edge = firstEdge[slot];
		while (edge != END) {
			int following = nextEdge[edge];
			detach(edge ^ 1, target[edge]);
			int pair = edge & ~1;
			nextEdge[pair] = firstFree;
			firstFree = pair;
			linkCount--;
			edge = following;
		}
		firstEdge[slot] = END;
	}

	/** The two must be linked. */
	void unlink(int a, int b) {
		int edge = firstEdge[a];
		while (target[edge] != b) {
			edge = nextEdge[edge];
		}
		detach(edge, a);
		detach(edge ^ 1, b);
		int pair = edge & ~1;
		nextEdge[pair] = firstFree;
		firstFree = pair;
		linkCount--;
	}

	boolean areLinked(int a, int b) {
		int edge = firstEdge[a];
		while (edge != END && target[edge] != b) {
			edge = nextEdge[edge];
		}
		return edge != END;
	}

	private void detach(int edge, int from) {
		if (firstEdge[from] == edge) {
			firstEdge[from] = nextEdge[edge];
			return;
		}
		int previous = firstEdge[from];
		while (nextEdge[previous] != edge) {
			previous = nextEdge[previous];
		}
		nextEdge[previous] = nextEdge[edge];
	}

	int first(int slot) {
		return firstEdge[slot];
	}

	int next(int edge) {
		return nextEdge[edge];
	}

	int target(int edge) {
		return target[edge];
	}

	int linkCount() {
		return linkCount;
	}
}
