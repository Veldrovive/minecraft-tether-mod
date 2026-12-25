package com.aidandevelops.tethercrumbs.dev;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

import com.sun.management.ThreadMXBean;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.PoleHint;
import com.aidandevelops.tethercrumbs.client.SpoolGauge;
import com.aidandevelops.tethercrumbs.client.SpoolHud;
import com.aidandevelops.tethercrumbs.render.TetherRenderer;

/** Time and memory of what the mod does in a frame, by doing it many times over within one, for {@link PerfSelfTest}. */
final class PerfFrame {
	private static final int WARM_UP = 1_000;
	private static final int CALLS = 1_000;

	/** Something to measure, after whatever it needs has been made. */
	private interface Call {
		void run(GuiGraphicsExtractor graphics) throws ReflectiveOperationException;
	}

	private final TetherRenderer renderer;
	private final PoleHint hint;
	private final SpoolHud spool;
	private final Method prepare;
	private BiConsumer<String, String> log;
	private String worldWanted;
	private String hudWanted;

	PerfFrame(TetherRenderer renderer, PoleHint hint, SpoolGauge gauge) {
		this.renderer = renderer;
		this.hint = hint;
		try {
			Constructor<SpoolHud> constructor = SpoolHud.class.getDeclaredConstructor(SpoolGauge.class, BooleanSupplier.class);
			constructor.setAccessible(true);
			spool = constructor.newInstance(gauge, (BooleanSupplier) () -> false);
			prepare = TetherRenderer.class.getDeclaredMethod("prepare", LevelTerrainRenderContext.class);
			prepare.setAccessible(true);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		Identifier first = Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "perf_micro");
		LevelRenderEvents.BEFORE_RENDER_PASS.addPhaseOrdering(first,
				Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "perf_before"));
		LevelRenderEvents.BEFORE_RENDER_PASS.register(first, context -> {
			if (worldWanted != null) {
				String name = worldWanted;
				worldWanted = null;
				measure(name, "TetherRenderer.prepare", graphics -> prepare.invoke(renderer, context));
			}
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
				Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "perf_micro"), new HudElement() {
					@Override
					public void extractRenderState(GuiGraphicsExtractor graphics) {
						if (hudWanted != null) {
							String name = hudWanted;
							hudWanted = null;
							measure(name, "SpoolHud", spool::extractRenderState);
							measure(name, "PoleHint draw", PerfFrame.this.hint::extractRenderState);
						}
					}
				});
	}

	/** In the next frame. */
	void measureNext(String name, BiConsumer<String, String> logger) {
		log = logger;
		worldWanted = name;
		hudWanted = name;
	}

	private void measure(String name, String what, Call call) {
		ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
		Minecraft client = Minecraft.getInstance();
		long[] nanos = new long[CALLS];
		long[] bytes = new long[CALLS];
		try {
			for (int i = -WARM_UP; i < CALLS; i++) {
				GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0);
				// The game's own lists are there in a real frame.
				graphics.fill(0, 0, 1, 1, 0xFF000000);
				long allocated = threads.getCurrentThreadAllocatedBytes();
				long start = System.nanoTime();
				call.run(graphics);
				long end = System.nanoTime();
				if (i >= 0) {
					nanos[i] = end - start;
					bytes[i] = threads.getCurrentThreadAllocatedBytes() - allocated;
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		Arrays.sort(nanos);
		Arrays.sort(bytes);
		log.accept(name + " micro", String.format(Locale.ROOT, "%s: median %.2f us, p99 %.2f us, median %d bytes a call", what,
				nanos[CALLS / 2] / 1.0e3, nanos[CALLS * 99 / 100] / 1.0e3, bytes[CALLS / 2]));
	}
}
