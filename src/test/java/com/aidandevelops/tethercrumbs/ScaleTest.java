package com.aidandevelops.tethercrumbs;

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

import com.aidandevelops.tethercrumbs.core.PathDistances;
import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.SightTest;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;
import com.aidandevelops.tethercrumbs.io.TetherNbt;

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
		int[] rays = {0};
		time("remove a pole", 1000, 1.0, i -> set.remove(i * 90 + 20, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> {
			rays[0]++;
			return true;
		}));
		System.out.printf("  rays a removal: %.2f%n", rays[0] / 1000.0);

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

	/** 400 poles, 2 blocks apart, each in reach of up to 200. */
	@Test
	void denseCluster() {
		TetherSet cluster = cluster(400, 20, 2);
		System.out.printf("400 poles 2 apart: %d links%n", cluster.linkCount());
		int[] rays = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			rays[0]++;
			return true;
		};
		int[] ids = new int[361];
		int[] most = {0, 0};
		for (int round = 0; round < 6; round++) {
			rays[0] = 0;
			time("place in the cluster, round " + round, 361, 1.0, i -> {
				int before = rays[0];
				ids[i] = place(cluster, i, counting);
				most[0] = Math.max(most[0], rays[0] - before);
			});
			System.out.printf("  rays a placement: %.2f, at most %d%n", rays[0] / 361.0, most[0]);
			rays[0] = 0;
			time("remove from the cluster, round " + round, 361, 10.0, i -> {
				int before = rays[0];
				cluster.remove(ids[i], TetherRules.DEFAULT, counting);
				most[1] = Math.max(most[1], rays[0] - before);
			});
			System.out.printf("  rays a removal: %.2f, at most %d%n", rays[0] / 361.0, most[1]);
		}
		// One at a time, so that the cluster has always the same poles.
		double[] millis = new double[361];
		for (int i = 0; i < 361; i++) {
			long start = System.nanoTime();
			int id = place(cluster, i, TestSets.CLEAR);
			millis[i] = (System.nanoTime() - start) / 1e6;
			cluster.remove(id, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		Arrays.sort(millis);
		System.out.printf("place into just the 400: median %.4f ms, slowest %.4f ms%n", millis[180], millis[360]);
	}

	private static int place(TetherSet cluster, int i, SightTest sight) {
		return ((Placement.Placed) cluster.place(PolePosition.onFloor(i % 19 * 2 + 1, 0, i / 19 * 2 + 1), false,
				TetherRules.DEFAULT, sight)).id();
	}

	private static TetherSet cluster(int poles, int wide, int apart) {
		TetherSet cluster = new TetherSet();
		for (int i = 0; i < poles; i++) {
			cluster.place(PolePosition.onFloor(i % wide * apart, 0, i / wide * apart), i == 0, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		return cluster;
	}

	/** What it takes to have the distances right after a pole was put into the middle of a trail. */
	@Test
	void distancesAfterAPoleInTheMiddle() {
		for (int poles : new int[] {5_000, 100_000}) {
			TetherSet set = TestSets.world(poles, 2);
			set.recomputeDistances();
			int[] stale = {0};
			for (int i = 0; i < 300; i++) {
				set.place(beside(set.position(i * 16 + 7), 3, 48), false, TetherRules.DEFAULT, TestSets.CLEAR);
				stale[0] += set.distancesStale() ? 1 : 0;
				set.recomputeDistances();
			}
			System.out.printf("%d of 300 poles beside others among %,d left distances stale%n", stale[0], poles);
			time("  snapshot", 30, 50, i -> set.snapshot());
			TetherSnapshot snapshot = set.snapshot();
			time("  recomputation, on another thread", 30, 200, i -> PathDistances.compute(snapshot));
			PathDistances computed = PathDistances.compute(snapshot);
			time("  taking it over", 30, 50, i -> set.applyDistances(computed));
		}
	}

	@Test
	void relinkingFiveThousandPoles() {
		TetherSnapshot spread = TestSets.world(5_000, 3).snapshot();
		time("relink 5,000 poles of trails and bases", 20, 500, i ->
				new TetherSet(spread).relink(0, 0, 0, 1e6, TetherRules.DEFAULT, TestSets.CLEAR));
		TetherSet packed = new TetherSet();
		for (int i = 0; i < 5_000; i++) {
			PolePosition position = PolePosition.onFloor(i % 71 * 3, 0, i / 71 * 3);
			// As the first rule had it: to the four nearest that are there.
			packed.add(i, position, false, null, packed.nearestPoles(position.baseX(), position.baseY(), position.baseZ(), 16, 4));
		}
		TetherSnapshot web = packed.snapshot();
		int[] rays = {0};
		SightTest counting = (ax, ay, az, bx, by, bz) -> {
			rays[0]++;
			return true;
		};
		time("relink 5,000 poles 3 apart from a web of " + web.linkCount() + " links", 10, 2000, i ->
				new TetherSet(web).relink(0, 0, 0, 1e6, TetherRules.DEFAULT, counting));
		System.out.printf("  rays: %,d%n", rays[0] / 10);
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
