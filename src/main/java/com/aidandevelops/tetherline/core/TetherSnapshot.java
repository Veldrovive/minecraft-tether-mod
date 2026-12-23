package com.aidandevelops.tetherline.core;

import it.unimi.dsi.fastutil.booleans.BooleanArrays;
import it.unimi.dsi.fastutil.ints.IntArrays;

/**
 * An immutable copy of the poles and links of a {@link TetherSet}, for work on other threads: saving, sending and
 * recomputing path distances. Poles are numbered 0 to {@link #poleCount()} - 1 in order of id, and a link is listed
 * with its higher pole, as the number of the lower one.
 */
public final class TetherSnapshot {
	public static final TetherSnapshot EMPTY = new TetherSnapshot(0, 0, IntArrays.EMPTY_ARRAY, IntArrays.EMPTY_ARRAY,
			IntArrays.EMPTY_ARRAY, IntArrays.EMPTY_ARRAY, BooleanArrays.EMPTY_ARRAY, new int[1], IntArrays.EMPTY_ARRAY);

	/** The {@link TetherSet#version()} this was taken at. */
	final long version;
	final int nextId;
	final int[] ids;
	final int[] x;
	/** Sixteenths of a block. */
	final int[] y;
	final int[] z;
	final boolean[] anchor;
	/** The links listed with pole {@code i} are {@code lowerPoles[linkStart[i]]} up to {@code linkStart[i + 1]}. */
	final int[] linkStart;
	/** Ascending within each pole's part. */
	final int[] lowerPoles;

	TetherSnapshot(long version, int nextId, int[] ids, int[] x, int[] y, int[] z, boolean[] anchor, int[] linkStart,
			int[] lowerPoles) {
		this.version = version;
		this.nextId = nextId;
		this.ids = ids;
		this.x = x;
		this.y = y;
		this.z = z;
		this.anchor = anchor;
		this.linkStart = linkStart;
		this.lowerPoles = lowerPoles;
	}

	/**
	 * Builds a snapshot from data that came from outside, such as a file. The arrays are kept, not copied; their
	 * layout is that of the accessors below.
	 *
	 * @param linkStart  for each pole, where its links start in {@code lowerPoles}; one more element for the end
	 * @param lowerPoles pole numbers, ascending within each pole's links
	 * @throws IllegalArgumentException if the arrays do not describe a valid set
	 */
	public static TetherSnapshot of(int nextId, int[] ids, int[] x, int[] y, int[] z, boolean[] anchor,
			int[] linkStart, int[] lowerPoles) {
		int poles = ids.length;
		check(x.length == poles && y.length == poles && z.length == poles && anchor.length == poles
				&& linkStart.length == poles + 1, "array lengths differ");
		check(linkStart[0] == 0 && linkStart[poles] == lowerPoles.length, "link ranges do not cover the links");
		int previousId = -1;
		for (int pole = 0; pole < poles; pole++) {
			check(ids[pole] > previousId, "ids are not ascending");
			previousId = ids[pole];
			check(linkStart[pole] <= linkStart[pole + 1] && linkStart[pole + 1] <= lowerPoles.length,
					"link ranges are not ascending");
			int previousLower = -1;
			for (int link = linkStart[pole]; link < linkStart[pole + 1]; link++) {
				check(lowerPoles[link] > previousLower && lowerPoles[link] < pole, "a link is invalid or repeated");
				previousLower = lowerPoles[link];
			}
		}
		check(nextId > previousId, "the next id is already in use");
		return new TetherSnapshot(0, nextId, ids, x, y, z, anchor, linkStart, lowerPoles);
	}

	private static void check(boolean valid, String problem) {
		if (!valid) {
			throw new IllegalArgumentException("Invalid tether set: " + problem);
		}
	}

	/** The id the next pole will get, kept so that ids are never reused, even across a save. */
	public int nextId() {
		return nextId;
	}

	public int poleCount() {
		return ids.length;
	}

	public int linkCount() {
		return lowerPoles.length;
	}

	public int id(int pole) {
		return ids[pole];
	}

	public int blockX(int pole) {
		return x[pole];
	}

	public int ySixteenths(int pole) {
		return y[pole];
	}

	public int blockZ(int pole) {
		return z[pole];
	}

	public boolean isAnchor(int pole) {
		return anchor[pole];
	}

	/** Where the links from this pole to lower ones start; they end where those of {@code pole + 1} start. */
	public int linkStart(int pole) {
		return linkStart[pole];
	}

	/** The lower pole of a link, as a pole number. */
	public int lowerPole(int link) {
		return lowerPoles[link];
	}

	/** A new, separate table of the links, with pole numbers as slots. */
	LinkTable linkTable() {
		LinkTable links = new LinkTable();
		for (int pole = 0; pole < ids.length; pole++) {
			links.addPole(pole);
			for (int link = linkStart[pole]; link < linkStart[pole + 1]; link++) {
				links.link(pole, lowerPoles[link]);
			}
		}
		return links;
	}
}
