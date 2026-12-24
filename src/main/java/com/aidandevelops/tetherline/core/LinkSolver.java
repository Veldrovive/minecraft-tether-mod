package com.aidandevelops.tetherline.core;

import java.util.Arrays;

import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongArrays;

/**
 * Chooses the links among some poles, the region, as if none of them had a link to another: shortest first, leaving out
 * those that would close too small a loop, those that are not needed where there are enough, and those without sight.
 * Links that lead out of the region stay and count. What comes out depends only on where the poles are, on what is in sight
 * and on those links, so choosing again among poles whose links were chosen this way changes nothing.
 *
 * <p>Changes nothing itself: afterwards {@link #removed} and {@link #added} say what to do. Meant to be reused, so that
 * choosing allocates nothing once the arrays have their size. Poles are slots of a {@link TetherSet}; within a solve
 * each also has a number, in order of the slots.
 */
final class LinkSolver {
	/**
	 * How many poles outside may be gone through to find out whether two are connected, for each {@link
	 * #POLES_PER_WALK_LIMIT} poles of the region. Only a network of thousands of poles can need more.
	 */
	private static final int WALK_LIMIT = 1 << 15;
	private static final int POLES_PER_WALK_LIMIT = 48;
	private static final int SEEN_TO_KEEP = 1024;
	/** What the file format can count. */
	private static final int MAX_LINKS = Byte.MAX_VALUE;
	private static final int OUTSIDE = -1;
	private static final int END = -1;

	private enum Connected {
		YES, NO, NOT_FOUND_OUT
	}

	/** Pairs of slots, one after the other, valid until the next {@link #begin}. */
	final IntArrayList removed = new IntArrayList();
	/** The same, shortest link first. */
	final IntArrayList added = new IntArrayList();

	private int[] x;
	private int[] y;
	private int[] z;
	private byte[] mount;
	private LinkTable links;

	private int size;
	private int[] slots = new int[64];
	private final Int2IntOpenHashMap numberOfSlot = new Int2IntOpenHashMap();
	/** Links to poles outside, and those plus the links kept so far. */
	private int[] linkCount = new int[64];
	/** A forest over the numbers: those with the same root are known to be connected. */
	private int[] parent = new int[64];
	/** For a root, whether any pole of its tree has a link to outside. */
	private boolean[] leadsOutside = new boolean[64];
	/** Whether a pole has as many links as it should that are shorter than all candidates still to come. */
	private boolean[] full = new boolean[64];

	/** The links kept, each as two directed edges {@code e} and {@code e ^ 1} in a list for each pole. */
	private int[] firstKept = new int[64];
	private int keptEnd;
	private int[] keptTarget = new int[256];
	private int[] nextKept = new int[256];

	private int candidateCount;
	/** The bits of the squared length, which sort as the number does. */
	private long[] candidateLength = new long[256];
	/** The lower number in the upper half. */
	private long[] candidatePoles = new long[256];

	private final IntOpenHashSet seen = new IntOpenHashSet();
	private final IntArrayList toVisit = new IntArrayList();
	private final Int2ByteOpenHashMap seenFrom = new Int2ByteOpenHashMap();
	private final IntArrayList toVisitFromOther = new IntArrayList();
	private int walkLeft;

	LinkSolver() {
		numberOfSlot.defaultReturnValue(OUTSIDE);
	}

	/**
	 * Starts anew. The arrays are those of the set, which must not change until the end.
	 *
	 * @param region slots, each once
	 */
	void begin(int[] x, int[] y, int[] z, byte[] mount, LinkTable links, IntArrayList region) {
		this.x = x;
		this.y = y;
		this.z = z;
		this.mount = mount;
		this.links = links;
		size = region.size();
		if (size > slots.length) {
			int capacity = Math.max(size, 2 * slots.length);
			slots = new int[capacity];
			linkCount = new int[capacity];
			parent = new int[capacity];
			leadsOutside = new boolean[capacity];
			full = new boolean[capacity];
			firstKept = new int[capacity];
		}
		region.getElements(0, slots, 0, size);
		IntArrays.quickSort(slots, 0, size);
		numberOfSlot.clear();
		for (int pole = 0; pole < size; pole++) {
			numberOfSlot.put(slots[pole], pole);
			parent[pole] = pole;
		}
		Arrays.fill(full, 0, size, false);
		Arrays.fill(firstKept, 0, size, END);
		keptEnd = 0;
		candidateCount = 0;
		removed.clear();
		added.clear();
	}

	/** Offers every pair within the distance, except those of one pole. */
	void addPairs(double linkDistance, int exceptSlot) {
		for (int lower = 0; lower < size; lower++) {
			if (slots[lower] != exceptSlot) {
				for (int higher = lower + 1; higher < size; higher++) {
					if (slots[higher] != exceptSlot) {
						double length = squaredLength(slots[lower], slots[higher]);
						if (length <= linkDistance * linkDistance) {
							addCandidate(lower, higher, length);
						}
					}
				}
			}
		}
	}

	/** Offers a pair of slots, once at most. One with a pole outside the region is not taken. */
	void addPair(int slot, int other) {
		int number = numberOfSlot.get(slot);
		int otherNumber = numberOfSlot.get(other);
		if (number != OUTSIDE && otherNumber != OUTSIDE) {
			addCandidate(Math.min(number, otherNumber), Math.max(number, otherNumber), squaredLength(slot, other));
		}
	}

	private void addCandidate(int lower, int higher, double squaredLength) {
		candidateLength = LongArrays.grow(candidateLength, candidateCount + 1, candidateCount);
		candidatePoles = LongArrays.grow(candidatePoles, candidateCount + 1, candidateCount);
		candidateLength[candidateCount] = Double.doubleToLongBits(squaredLength);
		candidatePoles[candidateCount++] = (long) lower << 32 | higher;
	}

	private double squaredLength(int slot, int other) {
		return PathDistances.squaredLength(x, y, z, mount, slot, other);
	}

	void solve(TetherRules rules, SightTest sight) {
		walkLeft = WALK_LIMIT * (1 + size / POLES_PER_WALK_LIMIT);
		for (int pole = 0; pole < size; pole++) {
			linkCount[pole] = countLinksToOutside(pole);
			leadsOutside[pole] = linkCount[pole] > 0;
		}
		LongArrays.quickSort(candidateLength, candidatePoles, 0, candidateCount);
		for (int candidate = 0; candidate < candidateCount; candidate++) {
			consider((int) (candidatePoles[candidate] >> 32), (int) candidatePoles[candidate],
					Double.longBitsToDouble(candidateLength[candidate]), rules, sight);
		}
		for (int pole = 0; pole < size; pole++) {
			for (int edge = links.first(slots[pole]); edge != LinkTable.END; edge = links.next(edge)) {
				int other = numberOfSlot.get(links.target(edge));
				if (other > pole && !isKept(pole, other)) {
					removed.add(slots[pole]);
					removed.add(slots[other]);
				}
			}
		}
	}

	private int countLinksToOutside(int pole) {
		int count = 0;
		for (int edge = links.first(slots[pole]); edge != LinkTable.END; edge = links.next(edge)) {
			if (numberOfSlot.get(links.target(edge)) == OUTSIDE) {
				count++;
			}
		}
		return count;
	}

	private void consider(int a, int b, double squaredLength, TetherRules rules, SightTest sight) {
		if (linkCount[a] >= MAX_LINKS || linkCount[b] >= MAX_LINKS) {
			return;
		}
		boolean undecided = false;
		if (isFull(a, squaredLength, rules.maxLinksPerPole()) || isFull(b, squaredLength, rules.maxLinksPerPole())) {
			switch (areConnected(a, b, squaredLength)) {
				case YES -> {
					return;
				}
				case NO -> { }
				case NOT_FOUND_OUT -> undecided = true;
			}
		}
		if (closesSmallLoop(a, b, rules.smallestLoop())) {
			return;
		}
		boolean linked = links.areLinked(slots[a], slots[b]);
		if (!linked) {
			// Where it is not known whether a link is needed, all stays as it is.
			if (undecided || !inSight(slots[b], slots[a], sight)) {
				return;
			}
			added.add(slots[a]);
			added.add(slots[b]);
		}
		keep(a, b);
	}

	private boolean inSight(int slot, int other, SightTest sight) {
		PolePosition from = PolePosition.of(x[slot], y[slot], z[slot], mount[slot]);
		PolePosition to = PolePosition.of(x[other], y[other], z[other], mount[other]);
		return sight.clear(from.headX(), from.headY(), from.headZ(), to.headX(), to.headY(), to.headZ());
	}

	private void keep(int a, int b) {
		int edge = keptEnd;
		keptEnd += 2;
		keptTarget = IntArrays.grow(keptTarget, keptEnd, edge);
		nextKept = IntArrays.grow(nextKept, keptEnd, edge);
		attach(edge, a, b);
		attach(edge + 1, b, a);
		connect(a, b);
	}

	private void attach(int edge, int from, int to) {
		keptTarget[edge] = to;
		nextKept[edge] = firstKept[from];
		firstKept[from] = edge;
		linkCount[from]++;
	}

	private boolean isKept(int pole, int other) {
		for (int edge = firstKept[pole]; edge != END; edge = nextKept[edge]) {
			if (keptTarget[edge] == other) {
				return true;
			}
		}
		return false;
	}

	/** Whether a pole has so many links that are shorter. Once it has, it has them for every longer candidate. */
	private boolean isFull(int pole, double squaredLength, int maxLinks) {
		if (!full[pole] && linkCount[pole] >= maxLinks) {
			int slot = slots[pole];
			int shorter = 0;
			for (int edge = links.first(slot); edge != LinkTable.END; edge = links.next(edge)) {
				int target = links.target(edge);
				if (numberOfSlot.get(target) == OUTSIDE && squaredLength(slot, target) < squaredLength) {
					shorter++;
				}
			}
			for (int edge = firstKept[pole]; edge != END; edge = nextKept[edge]) {
				if (squaredLength(slot, slots[keptTarget[edge]]) < squaredLength) {
					shorter++;
				}
			}
			full[pole] = shorter >= maxLinks;
		}
		return full[pole];
	}

	/** Whether there is a way between two poles with too few links for one more to be allowed. */
	private boolean closesSmallLoop(int a, int b, int smallestLoop) {
		int goal = slots[b];
		seen.clear();
		toVisit.clear();
		seen.add(slots[a]);
		toVisit.add(slots[a]);
		int next = 0;
		// Two poles that are not linked are at least two links apart.
		for (int links = 1; links <= smallestLoop - 2 && smallestLoop > TetherRules.MIN_SMALLEST_LOOP; links++) {
			for (int end = toVisit.size(); next < end; next++) {
				int slot = toVisit.getInt(next);
				int number = numberOfSlot.get(slot);
				for (int edge = this.links.first(slot); edge != LinkTable.END; edge = this.links.next(edge)) {
					int target = this.links.target(edge);
					if ((number == OUTSIDE || numberOfSlot.get(target) == OUTSIDE) && seen.add(target)) {
						if (target == goal) {
							return true;
						}
						toVisit.add(target);
					}
				}
				if (number != OUTSIDE) {
					for (int edge = firstKept[number]; edge != END; edge = nextKept[edge]) {
						int target = slots[keptTarget[edge]];
						if (seen.add(target)) {
							if (target == goal) {
								return true;
							}
							toVisit.add(target);
						}
					}
				}
			}
		}
		return false;
	}

	/** By links that come before the candidate, as all kept so far do, but some to poles outside may not. */
	private Connected areConnected(int a, int b, double squaredLength) {
		int root = root(a);
		int otherRoot = root(b);
		if (root == otherRoot) {
			return Connected.YES;
		}
		if (!leadsOutside[root] || !leadsOutside[otherRoot]) {
			return Connected.NO;
		}
		Connected result = walkFromBoth(slots[a], slots[b], squaredLength);
		if (result == Connected.YES) {
			connect(a, b);
		}
		return result;
	}

	/** In turns from either end, so that it is over when the smaller of two separate networks has been gone through. */
	private Connected walkFromBoth(int slot, int other, double squaredLength) {
		seenFrom.clear();
		// Clearing takes as long as it is large, which one walk through a large network makes it.
		seenFrom.trim(SEEN_TO_KEEP);
		toVisit.clear();
		toVisitFromOther.clear();
		seenFrom.put(slot, (byte) 1);
		seenFrom.put(other, (byte) 2);
		toVisit.add(slot);
		toVisitFromOther.add(other);
		for (int next = 0; next < toVisit.size() && next < toVisitFromOther.size(); next++) {
			walkLeft -= 2;
			if (walkLeft < 0) {
				return Connected.NOT_FOUND_OUT;
			}
			if (step(toVisit, next, (byte) 1, slot, other, squaredLength)
					|| step(toVisitFromOther, next, (byte) 2, slot, other, squaredLength)) {
				return Connected.YES;
			}
		}
		return Connected.NO;
	}

	/** @return whether a pole was met that the other side has seen */
	private boolean step(IntArrayList visited, int next, byte side, int a, int b, double squaredLength) {
		int slot = visited.getInt(next);
		int number = numberOfSlot.get(slot);
		for (int edge = links.first(slot); edge != LinkTable.END; edge = links.next(edge)) {
			int target = links.target(edge);
			if ((number == OUTSIDE || numberOfSlot.get(target) == OUTSIDE)
					&& comesBefore(slot, target, a, b, squaredLength) && meet(visited, target, side)) {
				return true;
			}
		}
		if (number != OUTSIDE) {
			for (int edge = firstKept[number]; edge != END; edge = nextKept[edge]) {
				if (meet(visited, slots[keptTarget[edge]], side)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean meet(IntArrayList visited, int slot, byte side) {
		byte before = seenFrom.putIfAbsent(slot, side);
		if (before == 0) {
			visited.add(slot);
		}
		return before != 0 && before != side;
	}

	/** Whether a link comes before the candidate from slot a to b in the order of candidates. */
	private boolean comesBefore(int slot, int other, int a, int b, double squaredLength) {
		double length = squaredLength(slot, other);
		if (length != squaredLength) {
			return length < squaredLength;
		}
		int lower = Math.min(slot, other);
		return lower < a || lower == a && Math.max(slot, other) < b;
	}

	private int root(int pole) {
		while (parent[pole] != pole) {
			parent[pole] = parent[parent[pole]];
			pole = parent[pole];
		}
		return pole;
	}

	private void connect(int a, int b) {
		int root = root(a);
		int other = root(b);
		parent[other] = root;
		leadsOutside[root] |= leadsOutside[other];
	}
}
