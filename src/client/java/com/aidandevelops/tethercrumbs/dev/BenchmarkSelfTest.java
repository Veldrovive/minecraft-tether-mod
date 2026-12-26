package com.aidandevelops.tethercrumbs.dev;

import java.util.Arrays;
import java.util.Locale;

import com.mojang.blaze3d.systems.TimerQuery;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.render.CellGeometry;
import com.aidandevelops.tethercrumbs.render.LightSource;
import com.aidandevelops.tethercrumbs.render.TetherRenderer;

/**
 * Measures frame times without tethers, with many in view and with very many in the dimension, then quits. The cases
 * take turns over several rounds, so that anything else that changes while the game runs affects all of them alike.
 *
 * <p>macOS paces a window's frames to the display even without vsync, which hides costs from the frame time. The GPU
 * time of the main render pass and the CPU time of the mod's own code are not affected and are measured as well.
 */
final class BenchmarkSelfTest implements ClientTickEvents.EndTick {
	private static final int TICKS_FOR_CHUNKS = 1200;
	private static final double CAMERA_HEIGHT = 25.0;
	private static final int ROUNDS = 12;
	/** After a switch: the new meshes are built and the frame time settles. */
	private static final int WARM_UP_FRAMES = 200;
	private static final int FRAMES_PER_ROUND = 300;
	private static final int FRAMES_PER_TURN = WARM_UP_FRAMES + FRAMES_PER_ROUND;

	private static final int NEAR_POLES = 2_000;
	private static final int WIDE_POLES = 100_000;
	private static final double POLE_SPACING = 12.0;
	/** Puts {@link #NEAR_POLES} within about 220 blocks. */
	private static final double NEAR_ROW_SPACING = 8.0;
	private static final double WIDE_ROW_SPACING = 48.0;

	private static final class Case {
		final String name;
		final TestTethers tethers;
		final long[] frameNanos = new long[ROUNDS * FRAMES_PER_ROUND];
		final long[] ownNanos = new long[ROUNDS * FRAMES_PER_ROUND];
		/** The timer's latest result at each frame, an average of its last three queries. */
		final long[] gpuNanos = new long[ROUNDS * FRAMES_PER_ROUND];
		TetherRenderer.Stats stats;

		Case(String name, TestTethers tethers) {
			this.name = name;
			this.tethers = tethers;
		}
	}

	private final TetherRenderer renderer;
	private int ticks;
	private Case[] cases;
	private int frame;
	private long lastFrameEnd;
	private long ownStart;
	private long ownNanos;
	private TimerQuery gpuTimer;
	private boolean gpuTimerRunning;

	BenchmarkSelfTest(TetherRenderer renderer) {
		this.renderer = renderer;
		Identifier before = Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "benchmark_before");
		Identifier after = Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "benchmark_after");
		LevelRenderEvents.BEFORE_RENDER_PASS.addPhaseOrdering(before, Event.DEFAULT_PHASE);
		LevelRenderEvents.BEFORE_RENDER_PASS.addPhaseOrdering(Event.DEFAULT_PHASE, after);
		LevelRenderEvents.AFTER_SOLID_FEATURES.addPhaseOrdering(before, Event.DEFAULT_PHASE);
		LevelRenderEvents.AFTER_SOLID_FEATURES.addPhaseOrdering(Event.DEFAULT_PHASE, after);
		LevelRenderEvents.BEFORE_RENDER_PASS.register(before, context -> beginPass());
		LevelRenderEvents.BEFORE_RENDER_PASS.register(after, context -> ownNanos = System.nanoTime() - ownStart);
		LevelRenderEvents.AFTER_SOLID_FEATURES.register(before, context -> ownStart = System.nanoTime());
		LevelRenderEvents.AFTER_SOLID_FEATURES.register(after, context -> ownNanos += System.nanoTime() - ownStart);
		LevelRenderEvents.AFTER_RENDER_PASS.register(context -> endFrame());
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (!TestWorld.isReady(client)) {
			return;
		}
		ticks++;
		if (ticks == 1) {
			TestWorld.prepare(client);
			double x = client.player.getX();
			double z = client.player.getZ();
			double y = client.player.getY() + CAMERA_HEIGHT;
			TestWorld.lookFrom(client, x, y, z, x + 100.0, client.player.getY(), z + 100.0);
		} else if (ticks == TICKS_FOR_CHUNKS) {
			cases = createCases(client);
		} else if (cases != null && frame == ROUNDS * cases.length * FRAMES_PER_TURN) {
			for (Case measured : cases) {
				report(measured, cases[0]);
			}
			reportFullBuild(cases[cases.length - 1]);
			cases = null;
			gpuTimer.close();
			client.stop();
		}
	}

	private static Case[] createCases(Minecraft client) {
		double x = client.player.getX();
		double y = client.player.getY();
		double z = client.player.getZ();
		TestTethers none = new TestTethers(client.level, y);
		TestTethers near = new TestTethers(client.level, y);
		near.addField(x, z, NEAR_POLES, POLE_SPACING, NEAR_ROW_SPACING);
		TestTethers wide = new TestTethers(client.level, y);
		wide.addField(x, z, NEAR_POLES, POLE_SPACING, NEAR_ROW_SPACING);
		wide.addField(x, z, WIDE_POLES - NEAR_POLES, POLE_SPACING, WIDE_ROW_SPACING);
		return new Case[] {new Case("none", none), new Case("near", near), new Case("wide", wide)};
	}

	private void beginPass() {
		if (cases != null) {
			if (gpuTimer == null) {
				gpuTimer = new TimerQuery();
			}
			gpuTimerRunning = gpuTimer.getStatus() == TimerQuery.Status.NOT_RECORDING;
			if (gpuTimerRunning) {
				gpuTimer.beginProfile();
			}
		}
		ownStart = System.nanoTime();
	}

	private void endFrame() {
		if (gpuTimerRunning) {
			gpuTimer.endProfile();
			gpuTimerRunning = false;
		}
		if (cases == null || frame == ROUNDS * cases.length * FRAMES_PER_TURN) {
			return;
		}
		long now = System.nanoTime();
		int turn = frame / FRAMES_PER_TURN;
		int frameInTurn = frame % FRAMES_PER_TURN;
		Case current = cases[turn % cases.length];
		if (frameInTurn == 0) {
			renderer.show(current.tethers.set);
		} else if (frameInTurn >= WARM_UP_FRAMES) {
			int sample = turn / cases.length * FRAMES_PER_ROUND + frameInTurn - WARM_UP_FRAMES;
			current.frameNanos[sample] = now - lastFrameEnd;
			current.ownNanos[sample] = ownNanos;
			current.gpuNanos[sample] = gpuTimer.get();
			current.stats = renderer.stats();
		}
		lastFrameEnd = System.nanoTime();
		frame++;
	}

	private static void report(Case measured, Case baseline) {
		TetherCrumbs.LOGGER.info(String.format(Locale.ROOT,
				"Benchmark %s: %d poles, frame %s, %s; main pass on the GPU %s, %s; "
						+ "Tether Crumbs's own CPU time %s; %s",
				measured.name, measured.tethers.set.poleCount(), summary(measured.frameNanos),
				difference(measured.frameNanos, baseline.frameNanos), summary(measured.gpuNanos),
				difference(measured.gpuNanos, baseline.gpuNanos), summary(measured.ownNanos),
				measured.stats));
	}

	private static String summary(long[] nanos) {
		long[] sorted = nanos.clone();
		Arrays.sort(sorted);
		return String.format(Locale.ROOT, "avg %.3f ms, median %.3f ms, p99 %.3f ms",
				Arrays.stream(sorted).average().orElse(0.0) / 1.0e6, sorted[sorted.length / 2] / 1.0e6,
				sorted[sorted.length * 99 / 100] / 1.0e6);
	}

	/** Mean difference between the cases' turns in the same round, with its standard error: tells cost from noise. */
	private static String difference(long[] nanos, long[] baseline) {
		double[] rounds = new double[ROUNDS];
		for (int i = 0; i < nanos.length; i++) {
			rounds[i / FRAMES_PER_ROUND] += (nanos[i] - baseline[i]) / 1.0e6 / FRAMES_PER_ROUND;
		}
		double mean = Arrays.stream(rounds).average().orElse(0.0);
		double variance = Arrays.stream(rounds).map(round -> (round - mean) * (round - mean)).sum() / (ROUNDS - 1);
		return String.format(Locale.ROOT, "versus none %+.3f +/- %.3f ms", mean, Math.sqrt(variance / ROUNDS));
	}

	/** The renderer only builds cells in range; this is what the whole dimension would cost. */
	private static void reportFullBuild(Case measured) {
		int[] cells = {0};
		long start = System.nanoTime();
		measured.tethers.set.forEachCell(cell -> {
			CellGeometry.build(measured.tethers.set, cell, TetherCrumbsConfig.get(), BlockPoles.hasBlocks(), LightSource.NONE).close();
			cells[0]++;
		});
		TetherCrumbs.LOGGER.info("Benchmark {}: building the geometry of all {} cells took {} ms", measured.name,
				cells[0], (System.nanoTime() - start) / 1_000_000);
	}
}
