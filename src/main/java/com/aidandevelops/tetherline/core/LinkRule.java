package com.aidandevelops.tetherline.core;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;

/**
 * Which poles are linked: two that are within the link distance and in sight of each other, unless there is a witness, a
 * third pole in sight of both that is nearer to each of them than they are to each other. So the longest side of a
 * triangle is left out, and whatever could be connected stays connected the shortest way. Of sides equally long, where the
 * poles stand decides which counts as longer, see {@link #isBefore}.
 *
 * <p>Whether two poles are linked depends on nothing but where the poles near them stand, never on other links or on ids.
 * So a pole that comes or goes changes only links around it, and the order of changes does not matter. The exception is a
 * crowd in which one of the two bounds below is reached.
 *
 * <p>Changes nothing itself: afterwards {@link #removed} and {@link #added} say what to do. Meant to be reused, so that it
 * allocates nothing once the lists have their size. Asks for sight as late as it can and once for each pair at most; two
 * poles that are linked are taken to be in sight. Poles are slots of the set.
 */
final class LinkRule {
	/** So many of the nearest poles are looked at for links when one comes or goes. It only bounds the work. */
	private static final int MAX_POLES = 48;
	/** How often a pole that comes or goes can ask for sight. Pairs that are not decided by then stay as they are. */
	static final int MAX_RAYS = 256;

	private static final byte UNKNOWN = 0;
	private static final byte CLEAR = 1;
	private static final byte BLOCKED = 2;

	private final TetherSet set;
	private final LinkTable links;
	private final SightTest sight;
	private final double linkDistance;

	/** Pairs of slots, one after the other, the lower one first. */
	final IntArrayList removed;
	/** The same; the links of a new pole nearest first. */
	final IntArrayList added;
	private final Scratch scratch;
	private int newPole = TetherSet.NO_POLE;
	private int raysLeft = Integer.MAX_VALUE;
	/** Whether sight was asked for with no rays left, so that what was being decided is not. */
	private boolean outOfRays;

	/** What can be kept from one change to the next. */
	static final class Scratch {
		private final IntArrayList removed = new IntArrayList();
		private final IntArrayList added = new IntArrayList();
		private final IntArrayList near = new IntArrayList();
		/** Pairs of poles, and the bits of their squared lengths. */
		private final LongArrayList pairs = new LongArrayList();
		private final LongArrayList lengths = new LongArrayList();
		private final Long2ByteOpenHashMap seen = new Long2ByteOpenHashMap();
		/** The poles that can be linked to {@link #aroundPole}, nearest first. */
		private final IntArrayList around = new IntArrayList();
		private int aroundPole = TetherSet.NO_POLE;
	}

	LinkRule(TetherSet set, LinkTable links, double linkDistance, SightTest sight, Scratch scratch) {
		this.set = set;
		this.links = links;
		this.linkDistance = linkDistance;
		this.sight = sight;
		this.scratch = scratch;
		removed = scratch.removed;
		added = scratch.added;
		removed.clear();
		added.clear();
		scratch.seen.clear();
		scratch.aroundPole = TetherSet.NO_POLE;
	}

	/** After a pole was added without links. It gets its own, and takes away those that it is a witness against. */
	void poleAdded(int pole) {
		newPole = pole;
		raysLeft = MAX_RAYS;
		gatherAround(pole);
		IntArrayList around = scratch.around;
		for (int i = 0; i < around.size() && i < MAX_POLES; i++) {
			int other = around.getInt(i);
			if (shouldLink(pole, other)) {
				added.add(other);
				added.add(pole);
			}
		}
		for (int i = 0; i < around.size(); i++) {
			int a = around.getInt(i);
			for (int edge = links.first(a); edge != LinkTable.END; edge = links.next(edge)) {
				int b = links.target(edge);
				if (b > a && set.isWithin(pole, b, linkDistance) && set.isKnown(b, sight)
						&& isBetween(pole, a, b, set.squaredLength(a, b)) && isSeenByBoth(pole, a, b)) {
					removed.add(a);
					removed.add(b);
				}
			}
		}
	}

	/** After a pole was taken away with its links. Pairs that it was between may now be linked, the shortest first. */
	void poleRemoved(int pole) {
		raysLeft = MAX_RAYS;
		IntArrayList near = scratch.near;
		LongArrayList pairs = scratch.pairs;
		LongArrayList lengths = scratch.lengths;
		set.findKnownPolesAround(pole, linkDistance, sight, near);
		pairs.clear();
		lengths.clear();
		int count = Math.min(near.size(), MAX_POLES);
		for (int i = 1; i < count; i++) {
			int a = near.getInt(i);
			for (int k = 0; k < i; k++) {
				int b = near.getInt(k);
				double length = set.squaredLength(a, b);
				if (length <= linkDistance * linkDistance && isBetween(pole, a, b, length) && !links.areLinked(a, b)) {
					pairs.add(pair(a, b));
					// The bits of positive numbers are in the order of the numbers.
					lengths.add(Double.doubleToRawLongBits(length));
				}
			}
		}
		LongArrays.quickSort(lengths.elements(), pairs.elements(), 0, pairs.size());
		for (int i = 0; i < pairs.size() && !outOfRays; i++) {
			int a = (int) (pairs.getLong(i) >> 32);
			int b = (int) pairs.getLong(i);
			if (shouldLink(a, b)) {
				add(a, b);
			}
		}
	}

	/** Goes through all pairs with at least one of these poles, whose blocks must be known. */
	void relink(IntArrayList poles) {
		IntOpenHashSet chosen = new IntOpenHashSet(poles);
		for (int i = 0; i < poles.size(); i++) {
			int a = poles.getInt(i);
			for (int edge = links.first(a); edge != LinkTable.END; edge = links.next(edge)) {
				int b = links.target(edge);
				if (!(b < a && chosen.contains(b)) && !set.isWithin(a, b, linkDistance) && set.isKnown(b, sight)) {
					remove(a, b);
				}
			}
			gatherAround(a);
			IntArrayList around = scratch.around;
			for (int k = 0; k < around.size(); k++) {
				int b = around.getInt(k);
				if (b < a && chosen.contains(b)) {
					continue;
				}
				boolean linked = links.areLinked(a, b);
				if (shouldLink(a, b) != linked) {
					if (linked) {
						remove(a, b);
					} else {
						add(a, b);
					}
				}
			}
		}
	}

	private void remove(int a, int b) {
		removed.add(Math.min(a, b));
		removed.add(Math.max(a, b));
	}

	private void add(int a, int b) {
		int higher = Math.max(a, b);
		if (hasRoomForLower(higher)) {
			added.add(Math.min(a, b));
			added.add(higher);
		}
	}

	private boolean hasRoomForLower(int pole) {
		int count = 0;
		for (int edge = links.first(pole); edge != LinkTable.END; edge = links.next(edge)) {
			if (links.target(edge) < pole) {
				count++;
			}
		}
		if (count + added.size() / 2 >= TetherSet.MAX_LINKS_TO_LOWER) {
			for (int i = 1; i < added.size(); i += 2) {
				if (added.getInt(i) == pole) {
					count++;
				}
			}
		}
		return count < TetherSet.MAX_LINKS_TO_LOWER;
	}

	/** The rule itself, for two poles within the link distance; no if the rays run out. What costs nothing comes first. */
	private boolean shouldLink(int a, int b) {
		double length = set.squaredLength(a, b);
		// Most often a pole linked to one of them is a witness.
		if (hasWitnessLinkedTo(a, b, length, false) || hasWitnessLinkedTo(b, a, length, false)
				|| hasWitnessLinkedTo(a, b, length, true) || hasWitnessLinkedTo(b, a, length, true) || !isSeen(a, b)) {
			return false;
		}
		gatherAround(a);
		return !hasWitnessAround(a, b, length, false) && !hasWitnessAround(a, b, length, true) && !outOfRays;
	}

	/** @param ask whether to ask for sight, or go by what is known */
	private boolean hasWitnessLinkedTo(int a, int b, double length, boolean ask) {
		if (a == newPole) {
			for (int i = 0; i < added.size(); i += 2) {
				if (isWitness(added.getInt(i), a, b, length, ask)) {
					return true;
				}
			}
			return false;
		}
		for (int edge = links.first(a); edge != LinkTable.END; edge = links.next(edge)) {
			if (isWitness(links.target(edge), a, b, length, ask)) {
				return true;
			}
		}
		return false;
	}

	private boolean hasWitnessAround(int a, int b, double length, boolean ask) {
		IntArrayList around = scratch.around;
		for (int i = 0; i < around.size(); i++) {
			int pole = around.getInt(i);
			if (set.squaredLength(a, pole) > length) {
				return false;
			}
			if (isWitness(pole, a, b, length, ask)) {
				return true;
			}
		}
		return false;
	}

	private boolean isWitness(int pole, int a, int b, double length, boolean ask) {
		if (pole == b || !isBetween(pole, a, b, length) || !set.isKnown(pole, sight)) {
			return false;
		}
		return ask ? isSeenByBoth(pole, a, b) : known(pole, a) == CLEAR && known(pole, b) == CLEAR;
	}

	/** Whether a pole is nearer to each of two others than they are to each other. */
	private boolean isBetween(int pole, int a, int b, double length) {
		return isBefore(pole, b, a, length) && isBefore(pole, a, b, length);
	}

	/**
	 * Whether a pole is nearer to an end than another pole is, whose squared distance from it is given. Of two equally far
	 * away the nearer is the one whose position comes first. For all pairs of poles this is one order, by length and then by
	 * the positions of the ends, first the one that comes first: as the pairs have an end in common, the other ends decide.
	 */
	private boolean isBefore(int pole, int other, int end, double length) {
		double distance = set.squaredLength(pole, end);
		return distance < length || distance == length && set.comparePositions(pole, other) < 0;
	}

	private boolean isSeenByBoth(int pole, int a, int b) {
		return known(pole, a) != BLOCKED && known(pole, b) != BLOCKED && isSeen(pole, a) && isSeen(pole, b);
	}

	private byte known(int a, int b) {
		byte result = scratch.seen.get(pair(a, b));
		return result == UNKNOWN && links.areLinked(a, b) ? CLEAR : result;
	}

	private boolean isSeen(int a, int b) {
		byte result = known(a, b);
		if (result == UNKNOWN) {
			if (raysLeft == 0) {
				outOfRays = true;
				return false;
			}
			raysLeft--;
			result = set.isInSight(a, b, sight) ? CLEAR : BLOCKED;
			scratch.seen.put(pair(a, b), result);
		}
		return result == CLEAR;
	}

	private static long pair(int a, int b) {
		return (long) Math.min(a, b) << 32 | Math.max(a, b);
	}

	private void gatherAround(int pole) {
		if (scratch.aroundPole != pole) {
			set.findKnownPolesAround(pole, linkDistance, sight, scratch.around);
			scratch.aroundPole = pole;
		}
	}
}
