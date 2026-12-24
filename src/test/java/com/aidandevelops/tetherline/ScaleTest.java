package com.aidandevelops.tetherline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.function.IntConsumer;

import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.aidandevelops.tetherline.core.PathDistances;
import com.aidandevelops.tetherline.core.Placement;
import com.aidandevelops.tetherline.core.PolePosition;
import com.aidandevelops.tetherline.core.TestSets;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.core.TetherSnapshot;
import com.aidandevelops.tetherline.io.TetherNbt;

/**
 * Times the model with 100,000 poles and prints the numbers. The bounds only catch something becoming slower by an
 * order of magnitude; the figures to read are the printed ones.
 */
class ScaleTest {
	private static final int POLES = 100_000;

	@TempDir
	private Path folder;

	@Test
	void hundredThousandPoles() throws IOException {
		long start = System.nanoTime();
		TetherSet set = TestSets.world(POLES, 1);
		System.out.printf("build %,d poles, %,d links: %.0f ms%n", set.poleCount(), set.linkCount(),
				(System.nanoTime() - start) / 1e6);
		assertEquals(POLES, set.poleCount());

		// A trail well away from everything else, 12 blocks a step.
		time("extend a trail by one pole", 1000, 1.0, i ->
				set.place(PolePosition.onFloor(50_000 + 12 * i, 1024, 0), false, TetherRules.DEFAULT, TestSets.CLEAR));
		// Then an anchor at its start gives the whole trail its first distances.
		int trailStart = ((Placement.Placed) set.place(PolePosition.onFloor(50_000 - 12, 1024, 0), false, TetherRules.DEFAULT,
				TestSets.CLEAR)).id();
		time("anchor that lowers 1,000 poles", 1, 50, i -> set.setAnchor(trailStart, true));

		time("place in the built world", 1000, 1.0, i ->
				set.place(beside(set.position(i * 90), 3, 48), false, TetherRules.DEFAULT, TestSets.CLEAR));
		time("make an existing pole an anchor", 1000, 5, i -> set.setAnchor(i * 90 + 45, true));
		time("connection probe", 1000, 1.0, i ->
				set.probe(beside(set.position(i * 90), 5, 0), TetherRules.DEFAULT, TestSets.NO_SIGHT));
		time("remove a pole", 1000, 1.0, i -> set.remove(i * 90 + 20));

		time("snapshot", 20, 200, i -> set.snapshot());
		TetherSnapshot snapshot = set.snapshot();
		time("full recomputation from a snapshot", 20, 2000, i -> PathDistances.compute(snapshot));
		PathDistances distances = PathDistances.compute(snapshot);
		time("apply recomputed distances", 20, 200, i -> assertTrue(set.applyDistances(distances)));

		Path file = folder.resolve("scale.dat");
		time("encode and write compressed", 20, 5000, i -> unchecked(() ->
				NbtIo.writeCompressed(TetherNbt.encode(snapshot), file)));
		time("read and decode", 20, 5000, i -> unchecked(() ->
				TetherNbt.decode(NbtIo.readCompressed(file, NbtAccounter.uncompressedQuota()))));
		time("restore a set from a snapshot", 20, 2000, i -> new TetherSet(snapshot));

		double poles = snapshot.poleCount();
		System.out.printf("%,d poles, %.2f links a pole: %.2f bytes a pole in NBT, %.2f compressed%n",
				snapshot.poleCount(), snapshot.linkCount() / poles, TetherNbt.encode(snapshot).sizeInBytes() / poles,
				Files.size(file) / poles);
		assertTrue(Files.size(file) / poles < 20);
	}

	private static PolePosition beside(PolePosition pole, int sideways, int sixteenthsUp) {
		return PolePosition.onFloor(pole.blockX() + sideways, pole.ySixteenths() + sixteenthsUp, pole.blockZ() + sideways);
	}

	/** Runs an action a number of times and prints the first, the median and the slowest run. */
	private static void time(String what, int runs, double medianLimitMillis, IntConsumer action) {
		double[] millis = new double[runs];
		for (int run = 0; run < runs; run++) {
			long start = System.nanoTime();
			action.accept(run);
			millis[run] = (System.nanoTime() - start) / 1e6;
		}
		double first = millis[0];
		Arrays.sort(millis);
		double median = millis[runs / 2];
		System.out.printf("%s, %d runs: first %.4f ms, median %.4f ms, slowest %.4f ms%n", what, runs, first, median,
				millis[runs - 1]);
		assertTrue(median < medianLimitMillis, what + " took " + median + " ms");
	}

	private interface FileAction {
		void run() throws IOException;
	}

	private static void unchecked(FileAction action) {
		try {
			action.run();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
