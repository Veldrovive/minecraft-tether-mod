package com.aidandevelops.tethercrumbs.core;

import java.util.List;
import java.util.UUID;

import it.unimi.dsi.fastutil.booleans.BooleanArrays;
import it.unimi.dsi.fastutil.bytes.ByteArrays;
import it.unimi.dsi.fastutil.ints.IntArrays;

/**
 * An immutable copy of the poles and links of a {@link TetherSet}, for work on other threads: saving, sending and
 * recomputing path distances. Poles are numbered 0 to {@link #poleCount()} - 1 in order of id, and a link is listed
 * with its higher pole, as the number of the lower one.
 */
public final class TetherSnapshot {
	/** Instead of the index of an owner, for a pole that has none. */
	public static final int NO_OWNER = -1;
	public static final TetherSnapshot EMPTY = empty(0);

	/** The {@link TetherSet#version()} this was taken at. */
	final long version;
	final int nextId;
	final int[] ids;
	final int[] x;
	/** Sixteenths of a block. */
	final int[] y;
	final int[] z;
	/** As {@link PolePosition#packedMount}. */
	final byte[] mount;
	/** Each one of the {@link PoleKinds}. */
	final byte[] kind;
	final boolean[] anchor;
	/** Each one of the {@link Marks}. */
	final byte[] mark;
	/** Indices into {@code owners}, or {@link #NO_OWNER}. */
	final int[] owner;
	final List<UUID> owners;
	/** The links listed with pole {@code i} are {@code lowerPoles[linkStart[i]]} up to {@code linkStart[i + 1]}. */
	final int[] linkStart;
	/** Ascending within each pole's part. */
	final int[] lowerPoles;

	TetherSnapshot(long version, int nextId, int[] ids, int[] x, int[] y, int[] z, byte[] mount, byte[] kind,
			boolean[] anchor, byte[] mark, int[] owner, List<UUID> owners, int[] linkStart, int[] lowerPoles) {
		this.version = version;
		this.nextId = nextId;
		this.ids = ids;
		this.x = x;
		this.y = y;
		this.z = z;
		this.mount = mount;
		this.kind = kind;
		this.anchor = anchor;
		this.mark = mark;
		this.owner = owner;
		this.owners = owners;
		this.linkStart = linkStart;
		this.lowerPoles = lowerPoles;
	}

	/** No poles, and the id that the first one will get. */
	static TetherSnapshot empty(int nextId) {
		return new TetherSnapshot(0, nextId, IntArrays.EMPTY_ARRAY, IntArrays.EMPTY_ARRAY, IntArrays.EMPTY_ARRAY,
				IntArrays.EMPTY_ARRAY, ByteArrays.EMPTY_ARRAY, ByteArrays.EMPTY_ARRAY, BooleanArrays.EMPTY_ARRAY,
				ByteArrays.EMPTY_ARRAY, IntArrays.EMPTY_ARRAY, List.of(), new int[1], IntArrays.EMPTY_ARRAY);
	}

	/**
	 * Builds a snapshot from data that came from outside, such as a file. The arrays are kept, not copied; their
	 * layout is that of the accessors below.
	 *
	 * @param mount      for each pole, as {@link PolePosition#packedMount}
	 * @param kind       for each pole, one of the {@link PoleKinds}
	 * @param mark       for each pole, one of the {@link Marks}
	 * @param owner      for each pole, an index into {@code owners} or {@link #NO_OWNER}
	 * @param owners     players, each once
	 * @param linkStart  for each pole, where its links start in {@code lowerPoles}; one more element for the end
	 * @param lowerPoles pole numbers, ascending within each pole's links
	 * @throws IllegalArgumentException if the arrays do not describe a valid set
	 */
	public static TetherSnapshot of(int nextId, int[] ids, int[] x, int[] y, int[] z, byte[] mount, byte[] kind,
			boolean[] anchor, byte[] mark, int[] owner, List<UUID> owners, int[] linkStart, int[] lowerPoles) {
		int poles = ids.length;
		check(x.length == poles && y.length == poles && z.length == poles && mount.length == poles
				&& kind.length == poles && anchor.length == poles && mark.length == poles && owner.length == poles
				&& linkStart.length == poles + 1, "array lengths differ");
		check(linkStart[0] == 0 && linkStart[poles] == lowerPoles.length, "link ranges do not cover the links");
		int previousId = -1;
		for (int pole = 0; pole < poles; pole++) {
			check(ids[pole] > previousId, "ids are not ascending");
			previousId = ids[pole];
			check(PolePosition.isPackedMount(mount[pole]), "a mount is not known");
			check(PoleKinds.isKind(kind[pole]), "a kind is not known");
			check(Marks.isMark(mark[pole]), "a mark is not known");
			check(owner[pole] >= NO_OWNER && owner[pole] < owners.size(), "an owner is not known");
			check(linkStart[pole] <= linkStart[pole + 1] && linkStart[pole + 1] <= lowerPoles.length,
					"link ranges are not ascending");
			int previousLower = -1;
			for (int link = linkStart[pole]; link < linkStart[pole + 1]; link++) {
				check(lowerPoles[link] > previousLower && lowerPoles[link] < pole, "a link is invalid or repeated");
				previousLower = lowerPoles[link];
			}
		}
		check(nextId > previousId, "the next id is already in use");
		return new TetherSnapshot(0, nextId, ids, x, y, z, mount, kind, anchor, mark, owner, List.copyOf(owners),
				linkStart, lowerPoles);
	}

	/** The same poles, all of them placed by one player. */
	public TetherSnapshot ownedBy(UUID player) {
		int[] first = new int[poleCount()];
		return new TetherSnapshot(version, nextId, ids, x, y, z, mount, kind, anchor, mark, first, List.of(player),
				linkStart, lowerPoles);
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

	/** As {@link PolePosition#packedMount}. */
	public byte packedMount(int pole) {
		return mount[pole];
	}

	public PolePosition position(int pole) {
		return PolePosition.of(x[pole], y[pole], z[pole], mount[pole]);
	}

	public boolean isAnchor(int pole) {
		return anchor[pole];
	}

	/** One of the {@link PoleKinds}. */
	public byte kind(int pole) {
		return kind[pole];
	}

	/** One of the {@link Marks}. */
	public byte mark(int pole) {
		return mark[pole];
	}

	/** An index into {@link #owners()}, or {@link #NO_OWNER}. */
	public int owner(int pole) {
		return owner[pole];
	}

	public List<UUID> owners() {
		return owners;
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
