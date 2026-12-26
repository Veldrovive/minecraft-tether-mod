package com.aidandevelops.tethercrumbs.io;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import it.unimi.dsi.fastutil.bytes.ByteArrays;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;

import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;

/**
 * The tether set as NBT, for files and the wire: a few arrays instead of a compound per pole, 13 bytes a pole and 4 a
 * link before compression, one more a pole if any is not on a floor, one more if any is a block, and one more if any is marked. Positions
 * are stored as steps from the previous pole and links as how many poles back they reach, which makes a trail nearly
 * the same few numbers over and over and compresses well.
 *
 * <p>Older formats are still read: in format 3 every pole is only drawn, format 2 has only poles on floors and without marks, and format 1, written before there was a server
 * side, no owners either.
 */
public final class TetherNbt {
	private static final int FORMAT = 4;
	private static final int FORMAT_WITHOUT_KINDS = 3;
	/** Nor marks. */
	private static final int FORMAT_WITHOUT_MOUNTS = 2;
	private static final int FORMAT_WITHOUT_OWNERS = 1;

	private static final String FORMAT_KEY = "format";
	private static final String NEXT_ID = "nextId";
	/** Pairs of first id and count: ids mostly run on without gaps. */
	private static final String ID_RUNS = "idRuns";
	private static final String X_STEPS = "x";
	/** In sixteenths of a block. */
	private static final String Y_STEPS = "y";
	private static final String Z_STEPS = "z";
	/** As {@link PolePosition#packedMount}, a byte a pole, or none at all if every pole is on a floor. */
	private static final String MOUNTS = "mounts";
	/** Each one of the {@link PoleKinds}, a byte a pole, or none at all if every pole is only drawn. */
	private static final String KINDS = "kinds";
	/** Each one of the {@link Marks}, a byte a pole, or none at all if no pole is marked. */
	private static final String MARKS = "marks";
	/** Pole numbers (not ids) of the anchors, which are few. */
	private static final String ANCHORS = "anchors";
	/** The players the poles belong to, as four numbers each. */
	private static final String OWNERS = "owners";
	/** Pairs of an index into the owners, or -1 for none, and a count of poles: neighbours in the list share an owner. */
	private static final String OWNER_RUNS = "ownerRuns";
	private static final int INTS_PER_OWNER = 4;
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
		byte[] mounts = new byte[poles];
		boolean turned = false;
		byte[] kinds = new byte[poles];
		boolean blocks = false;
		byte[] marks = new byte[poles];
		boolean marked = false;
		byte[] linkCounts = new byte[poles];
		int[] linksBack = new int[snapshot.linkCount()];
		IntArrayList anchors = new IntArrayList();
		IntArrayList idRuns = new IntArrayList();
		IntArrayList ownerRuns = new IntArrayList();
		int runStart = 0;
		int ownerRunStart = 0;
		for (int pole = 0; pole < poles; pole++) {
			boolean first = pole == 0;
			x[pole] = snapshot.blockX(pole) - (first ? 0 : snapshot.blockX(pole - 1));
			y[pole] = snapshot.ySixteenths(pole) - (first ? 0 : snapshot.ySixteenths(pole - 1));
			z[pole] = snapshot.blockZ(pole) - (first ? 0 : snapshot.blockZ(pole - 1));
			mounts[pole] = snapshot.packedMount(pole);
			turned |= mounts[pole] != 0;
			kinds[pole] = snapshot.kind(pole);
			blocks |= PoleKinds.isBlock(kinds[pole]);
			marks[pole] = snapshot.mark(pole);
			marked |= marks[pole] != Marks.NONE;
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
			if (pole + 1 == poles || snapshot.owner(pole + 1) != snapshot.owner(pole)) {
				ownerRuns.add(snapshot.owner(pole));
				ownerRuns.add(pole + 1 - ownerRunStart);
				ownerRunStart = pole + 1;
			}
		}

		IntArrayList owners = new IntArrayList();
		for (UUID owner : snapshot.owners()) {
			owners.addElements(owners.size(), UUIDUtil.uuidToIntArray(owner));
		}

		CompoundTag tag = new CompoundTag();
		tag.putInt(FORMAT_KEY, FORMAT);
		tag.putInt(NEXT_ID, snapshot.nextId());
		tag.putIntArray(ID_RUNS, idRuns.toIntArray());
		tag.putIntArray(X_STEPS, x);
		tag.putIntArray(Y_STEPS, y);
		tag.putIntArray(Z_STEPS, z);
		tag.putByteArray(MOUNTS, turned ? mounts : ByteArrays.EMPTY_ARRAY);
		tag.putByteArray(KINDS, blocks ? kinds : ByteArrays.EMPTY_ARRAY);
		tag.putByteArray(MARKS, marked ? marks : ByteArrays.EMPTY_ARRAY);
		tag.putIntArray(ANCHORS, anchors.toIntArray());
		tag.putIntArray(OWNERS, owners.toIntArray());
		tag.putIntArray(OWNER_RUNS, ownerRuns.toIntArray());
		tag.putByteArray(LINK_COUNTS, linkCounts);
		tag.putIntArray(LINKS_BACK, linksBack);
		return tag;
	}

	/** @throws IOException if the tag is not a valid tether set of a known format */
	public static TetherSnapshot decode(CompoundTag tag) throws IOException {
		int format = tag.getIntOr(FORMAT_KEY, 0);
		require(format >= FORMAT_WITHOUT_OWNERS && format <= FORMAT, "unknown format " + format);
		int[] x = runningSum(intArray(tag, X_STEPS));
		int[] y = runningSum(intArray(tag, Y_STEPS));
		int[] z = runningSum(intArray(tag, Z_STEPS));
		int poles = x.length;

		boolean plain = format <= FORMAT_WITHOUT_MOUNTS;
		byte[] mounts = plain ? new byte[poles] : bytesOrZeros(tag, MOUNTS, poles);
		byte[] kinds = format <= FORMAT_WITHOUT_KINDS ? new byte[poles] : bytesOrZeros(tag, KINDS, poles);
		byte[] marks = plain ? new byte[poles] : bytesOrZeros(tag, MARKS, poles);

		boolean[] anchor = new boolean[poles];
		for (int pole : intArray(tag, ANCHORS)) {
			require(pole >= 0 && pole < poles, "an anchor is not a pole");
			anchor[pole] = true;
		}

		int[] owner = new int[poles];
		List<UUID> owners = List.of();
		if (format == FORMAT_WITHOUT_OWNERS) {
			Arrays.fill(owner, TetherSnapshot.NO_OWNER);
		} else {
			owners = owners(intArray(tag, OWNERS));
			fillRuns(owner, intArray(tag, OWNER_RUNS), 0);
		}

		byte[] linkCounts = byteArray(tag, LINK_COUNTS);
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

		int[] ids = new int[poles];
		fillRuns(ids, intArray(tag, ID_RUNS), 1);
		try {
			return TetherSnapshot.of(tag.getIntOr(NEXT_ID, 0), ids, x, y, z, mounts, kinds, anchor, marks, owner, owners,
					linkStart, lowerPoles);
		} catch (IllegalArgumentException e) {
			throw new IOException(e.getMessage(), e);
		}
	}

	/**
	 * Writes out pairs of a first value and a count, one value a pole.
	 *
	 * @param step from one value of a run to the next
	 */
	private static void fillRuns(int[] values, int[] runs, int step) throws IOException {
		require(runs.length % 2 == 0, "a run is cut short");
		int pole = 0;
		for (int run = 0; run < runs.length; run += 2) {
			int count = runs[run + 1];
			require(count > 0 && count <= values.length - pole, "runs do not match the poles");
			for (int i = 0; i < count; i++) {
				values[pole++] = runs[run] + i * step;
			}
		}
		require(pole == values.length, "runs do not match the poles");
	}

	private static List<UUID> owners(int[] numbers) throws IOException {
		require(numbers.length % INTS_PER_OWNER == 0, "an owner is cut short");
		List<UUID> owners = new ArrayList<>();
		for (int start = 0; start < numbers.length; start += INTS_PER_OWNER) {
			owners.add(UUIDUtil.uuidFromIntArray(Arrays.copyOfRange(numbers, start, start + INTS_PER_OWNER)));
		}
		return owners;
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

	private static byte[] byteArray(CompoundTag tag, String key) throws IOException {
		return tag.getByteArray(key).orElseThrow(() -> new IOException("Missing " + key)).clone();
	}

	/** One a pole, all 0 if the array is left empty. */
	private static byte[] bytesOrZeros(CompoundTag tag, String key, int poles) throws IOException {
		byte[] bytes = byteArray(tag, key);
		return bytes.length == 0 ? new byte[poles] : bytes;
	}

	private static void require(boolean valid, String problem) throws IOException {
		if (!valid) {
			throw new IOException("Invalid tether data: " + problem);
		}
	}
}
