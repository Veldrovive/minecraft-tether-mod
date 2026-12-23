package com.aidandevelops.tetherline.io;

import java.io.IOException;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.nbt.CompoundTag;

import com.aidandevelops.tetherline.core.TetherSnapshot;

/**
 * The tether set as NBT, for files and the wire: a few arrays instead of a compound per pole, 13 bytes a pole and 4 a
 * link before compression. Positions are stored as steps from the previous pole and links as how many poles back
 * they reach, which makes a trail nearly the same few numbers over and over and compresses well.
 */
public final class TetherNbt {
	private static final int FORMAT = 1;

	private static final String FORMAT_KEY = "format";
	private static final String NEXT_ID = "nextId";
	/** Pairs of first id and count: ids mostly run on without gaps. */
	private static final String ID_RUNS = "idRuns";
	private static final String X_STEPS = "x";
	/** In sixteenths of a block. */
	private static final String Y_STEPS = "y";
	private static final String Z_STEPS = "z";
	/** Pole numbers (not ids) of the anchors, which are few. */
	private static final String ANCHORS = "anchors";
	/** For each pole, the number of its links to poles before it. */
	private static final String LINK_COUNTS = "linkCounts";
	private static final String LINKS_BACK = "links";

	private TetherNbt() {
	}

	public static CompoundTag encode(TetherSnapshot snapshot) {
		int poles = snapshot.poleCount();
		int[] x = new int[poles];
		int[] y = new int[poles];
		int[] z = new int[poles];
		byte[] linkCounts = new byte[poles];
		int[] linksBack = new int[snapshot.linkCount()];
		IntArrayList anchors = new IntArrayList();
		IntArrayList idRuns = new IntArrayList();
		int runStart = 0;
		for (int pole = 0; pole < poles; pole++) {
			boolean first = pole == 0;
			x[pole] = snapshot.blockX(pole) - (first ? 0 : snapshot.blockX(pole - 1));
			y[pole] = snapshot.ySixteenths(pole) - (first ? 0 : snapshot.ySixteenths(pole - 1));
			z[pole] = snapshot.blockZ(pole) - (first ? 0 : snapshot.blockZ(pole - 1));
			if (snapshot.isAnchor(pole)) {
				anchors.add(pole);
			}
			int linkEnd = snapshot.linkStart(pole + 1);
			linkCounts[pole] = (byte) (linkEnd - snapshot.linkStart(pole));
			for (int link = snapshot.linkStart(pole); link < linkEnd; link++) {
				linksBack[link] = pole - snapshot.lowerPole(link);
			}
			if (pole + 1 == poles || snapshot.id(pole + 1) != snapshot.id(pole) + 1) {
				idRuns.add(snapshot.id(runStart));
				idRuns.add(pole + 1 - runStart);
				runStart = pole + 1;
			}
		}

		CompoundTag tag = new CompoundTag();
		tag.putInt(FORMAT_KEY, FORMAT);
		tag.putInt(NEXT_ID, snapshot.nextId());
		tag.putIntArray(ID_RUNS, idRuns.toIntArray());
		tag.putIntArray(X_STEPS, x);
		tag.putIntArray(Y_STEPS, y);
		tag.putIntArray(Z_STEPS, z);
		tag.putIntArray(ANCHORS, anchors.toIntArray());
		tag.putByteArray(LINK_COUNTS, linkCounts);
		tag.putIntArray(LINKS_BACK, linksBack);
		return tag;
	}

	/** @throws IOException if the tag is not a valid tether set of a known format */
	public static TetherSnapshot decode(CompoundTag tag) throws IOException {
		int format = tag.getIntOr(FORMAT_KEY, 0);
		require(format == FORMAT, "unknown format " + format);
		int[] x = runningSum(intArray(tag, X_STEPS));
		int[] y = runningSum(intArray(tag, Y_STEPS));
		int[] z = runningSum(intArray(tag, Z_STEPS));
		int poles = x.length;

		boolean[] anchor = new boolean[poles];
		for (int pole : intArray(tag, ANCHORS)) {
			require(pole >= 0 && pole < poles, "an anchor is not a pole");
			anchor[pole] = true;
		}

		byte[] linkCounts = tag.getByteArray(LINK_COUNTS).orElseThrow(() -> new IOException("Missing " + LINK_COUNTS));
		require(linkCounts.length == poles, "array lengths differ");
		int[] linksBack = intArray(tag, LINKS_BACK);
		int[] linkStart = new int[poles + 1];
		int[] lowerPoles = new int[linksBack.length];
		for (int pole = 0; pole < poles; pole++) {
			int linkEnd = linkStart[pole] + linkCounts[pole];
			require(linkCounts[pole] >= 0 && linkEnd <= linksBack.length, "link counts do not match the links");
			for (int link = linkStart[pole]; link < linkEnd; link++) {
				lowerPoles[link] = pole - linksBack[link];
			}
			linkStart[pole + 1] = linkEnd;
		}

		try {
			return TetherSnapshot.of(tag.getIntOr(NEXT_ID, 0), ids(intArray(tag, ID_RUNS), poles), x, y, z, anchor,
					linkStart, lowerPoles);
		} catch (IllegalArgumentException e) {
			throw new IOException(e.getMessage(), e);
		}
	}

	private static int[] ids(int[] runs, int poles) throws IOException {
		require(runs.length % 2 == 0, "an id run is cut short");
		int[] ids = new int[poles];
		int pole = 0;
		for (int run = 0; run < runs.length; run += 2) {
			int count = runs[run + 1];
			require(count > 0 && count <= poles - pole, "id runs do not match the poles");
			for (int i = 0; i < count; i++) {
				ids[pole++] = runs[run] + i;
			}
		}
		require(pole == poles, "id runs do not match the poles");
		return ids;
	}

	/** Turns steps into positions, in place. */
	private static int[] runningSum(int[] steps) {
		for (int i = 1; i < steps.length; i++) {
			steps[i] += steps[i - 1];
		}
		return steps;
	}

	private static int[] intArray(CompoundTag tag, String key) throws IOException {
		// Copied, because the tag hands out its own array and the caller's tag must not change.
		return tag.getIntArray(key).orElseThrow(() -> new IOException("Missing " + key)).clone();
	}

	private static void require(boolean valid, String problem) throws IOException {
		if (!valid) {
			throw new IOException("Invalid tether data: " + problem);
		}
	}
}
