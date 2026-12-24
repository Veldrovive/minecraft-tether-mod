package com.aidandevelops.tetherline.dev;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.systems.TimerQuery;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.resources.Identifier;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.render.TetherRenderer;

/**
 * Looks into the renderer from outside for {@link PerfSelfTest}, once a frame, and can leave out its drawing in turns to
 * see what that costs the GPU. Goes by the names of private fields, so that nothing in the mod itself is there for it.
 */
final class PerfProbe {
	/** Frames with the drawing and as many without, and how many of each are left for the timer to catch up. */
	private static final int TURN = 90;
	private static final int SETTLE = 30;
	/** As in the renderer. */
	private static final int MAX_MESHES_PER_FRAME = 8;

	private final TetherRenderer renderer;
	private final List<?> staleCells;
	private final List<?> visibleMeshes;

	private long frames;
	private long meshes;
	private long indices;
	private long draws;
	private int maxIndices;

	private boolean timing;
	private TimerQuery timer;
	private boolean timerRunning;
	private int turnFrame;
	private int samples;
	private final long[] withDrawing = new long[40_000];
	private final long[] withoutDrawing = new long[40_000];
	private int turns;
	private final double[] differences = new double[2_000];

	PerfProbe(TetherRenderer renderer) {
		this.renderer = renderer;
		staleCells = (List<?>) get(renderer, "staleCells");
		visibleMeshes = (List<?>) get(renderer, "visibleMeshes");
		Identifier before = Identifier.fromNamespaceAndPath(Tetherline.MOD_ID, "perf_before");
		Identifier after = Identifier.fromNamespaceAndPath(Tetherline.MOD_ID, "perf_after");
		LevelRenderEvents.BEFORE_RENDER_PASS.addPhaseOrdering(before, Event.DEFAULT_PHASE);
		LevelRenderEvents.BEFORE_RENDER_PASS.addPhaseOrdering(Event.DEFAULT_PHASE, after);
		LevelRenderEvents.BEFORE_RENDER_PASS.register(before, context -> {
			meshes += Math.min(MAX_MESHES_PER_FRAME, staleCells.size());
			startTimer();
		});
		LevelRenderEvents.BEFORE_RENDER_PASS.register(after, context -> prepared());
		LevelRenderEvents.AFTER_RENDER_PASS.register(context -> endFrame());
	}

	/** Of cells since the start. */
	long meshes() {
		return meshes;
	}

	private void startTimer() {
		if (!timing) {
			return;
		}
		if (timer == null) {
			timer = new TimerQuery();
		}
		timerRunning = timer.getStatus() == TimerQuery.Status.NOT_RECORDING;
		if (timerRunning) {
			timer.beginProfile();
		}
	}

	private void prepared() {
		frames++;
		for (Object mesh : visibleMeshes) {
			count((int) get(mesh, "ribbonIndices"));
			count((int) get(mesh, "poleIndices"));
		}
		Object ribbon = get(renderer, "playerRibbon");
		if (ribbon != null) {
			count((int) get(ribbon, "indices"));
		}
		if (timing && turnFrame >= TURN) {
			visibleMeshes.clear();
			if (ribbon != null) {
				set(ribbon, "indices", 0);
			}
		}
	}

	private void count(int drawn) {
		if (drawn > 0) {
			draws++;
			indices += drawn;
			maxIndices = Math.max(maxIndices, drawn);
		}
	}

	private void endFrame() {
		if (timerRunning) {
			timer.endProfile();
			timerRunning = false;
		}
		if (!timing) {
			return;
		}
		int frameOfHalf = turnFrame % TURN;
		if (frameOfHalf >= SETTLE && samples < withDrawing.length) {
			int sample = turns * (TURN - SETTLE) + frameOfHalf - SETTLE;
			if (sample < withDrawing.length) {
				(turnFrame < TURN ? withDrawing : withoutDrawing)[sample] = timer.get();
			}
		}
		if (++turnFrame == 2 * TURN) {
			turnFrame = 0;
			int from = turns * (TURN - SETTLE);
			int to = from + TURN - SETTLE;
			if (to <= withDrawing.length && turns < differences.length) {
				differences[turns] = (median(withDrawing, from, to) - median(withoutDrawing, from, to)) / 1.0e3;
				turns++;
				samples = to;
			}
		}
	}

	void startCounting() {
		frames = 0;
		indices = 0;
		draws = 0;
		maxIndices = 0;
	}

	/** A quad is four vertices and six indices. */
	String counted() {
		double perFrame = Math.max(1, frames);
		return String.format(Locale.ROOT,
				"%d frames; a frame: %.1f draws, %.0f vertices, %.0f triangles, most indices in a draw %d; %s", frames,
				draws / perFrame, indices / perFrame / 6 * 4, indices / perFrame / 3, maxIndices, renderer.stats());
	}

	void startTiming() {
		turnFrame = 0;
		turns = 0;
		samples = 0;
		timing = true;
	}

	/** The GPU time of the main pass with and without the mod's drawing. */
	String stopTiming() {
		timing = false;
		if (turns < 3) {
			return "too few turns: " + turns;
		}
		double[] sorted = Arrays.copyOf(differences, turns);
		Arrays.sort(sorted);
		return String.format(Locale.ROOT, "with %.1f us, without %.1f us; differences of %d turns: median %+.1f us, "
				+ "quartiles %+.1f to %+.1f us", median(withDrawing, 0, samples) / 1.0e3,
				median(withoutDrawing, 0, samples) / 1.0e3, turns, sorted[turns / 2], sorted[turns / 4],
				sorted[turns * 3 / 4]);
	}

	private static double median(long[] values, int from, int to) {
		long[] sorted = Arrays.copyOfRange(values, from, to);
		Arrays.sort(sorted);
		return sorted[sorted.length / 2];
	}

	private static Object get(Object owner, String field) {
		try {
			return field(owner, field).get(owner);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void set(Object owner, String field, Object value) {
		try {
			field(owner, field).set(owner, value);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static Field field(Object owner, String name) throws NoSuchFieldException {
		Field field = owner.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	static void call(Object owner, String name, Class<?>[] types, Object... arguments) {
		try {
			Method method = owner.getClass().getDeclaredMethod(name, types);
			method.setAccessible(true);
			method.invoke(owner, arguments);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
