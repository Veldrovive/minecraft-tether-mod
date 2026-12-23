package com.aidandevelops.tetherline.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.render.TetherStyle;

/**
 * Draws the {@link SpoolGauge}: an upright spool, two flanges and a core, with thread wound on it. The end of the thread
 * runs off toward the middle of the screen, unless a wall stops it. Made of rectangles whose edges are on whole screen
 * pixels at any GUI scale and any size in the settings.
 */
public final class SpoolHud implements HudElement {
	/** The spool's size and parts, in units that are one GUI pixel at the default size. */
	private static final int WIDTH = 12;
	private static final int HEIGHT = 14;
	private static final int MIDDLE = WIDTH / 2;
	private static final int FLANGE_RADIUS = 5;
	private static final int FLANGE_HEIGHT = 2;
	private static final int TOP_FLANGE = 1;
	private static final int THREAD_TOP = TOP_FLANGE + FLANGE_HEIGHT;
	private static final int WINDINGS = 4;
	private static final int WINDING_HEIGHT = 2;
	private static final int BOTTOM_FLANGE = THREAD_TOP + WINDINGS * WINDING_HEIGHT;
	private static final int CORE_RADIUS = 1;
	/** Thread on each side of the core. Even the last bit of line shows some, or its red could not be seen. */
	private static final int MIN_THREAD = 1;
	private static final int MAX_THREAD = 3;

	/** The line that runs off, a winding that goes on. What is beside the spool is measured from its middle. */
	private static final int LINE_TOP = THREAD_TOP + 2 * WINDING_HEIGHT;
	private static final int LINE_FADE_START = 10;
	/** The line fades out in steps of one unit, so that it seems to go on. */
	private static final int LINE_FADE_STEPS = 4;
	private static final int LINE_END = LINE_FADE_START + LINE_FADE_STEPS;
	private static final int WALL_START = 9;
	private static final int WALL_END = 11;
	private static final int WALL_TOP = 2;
	private static final int WALL_BOTTOM = HEIGHT - 2;
	/** The whole drawing: the spool, and the line on one side of it. */
	private static final int WIDTH_WITH_LINE = MIDDLE + LINE_END;

	private final TetherlineConfig config = TetherlineConfig.get();
	private final SpoolGauge gauge;

	private SpoolHud(SpoolGauge gauge) {
		this.gauge = gauge;
	}

	public static void register(SpoolGauge gauge) {
		// Below the chat and titles, and hidden together with the rest of the HUD.
		HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS,
				Identifier.fromNamespaceAndPath(TetherlineClient.MOD_ID, "spool"), new SpoolHud(gauge));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		SpoolGauge.State state = gauge.state(Util.getMillis());
		if (state == SpoolGauge.State.HIDDEN || !config.showSpool) {
			return;
		}
		int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		int unit = Math.max(1, Math.round(guiScale * config.spoolScale));
		boolean right = config.spoolCorner.right;
		int left = position(right, config.spoolOffsetX * guiScale, WIDTH_WITH_LINE * unit,
				graphics.guiWidth() * guiScale);
		int top = position(config.spoolCorner.bottom, config.spoolOffsetY * guiScale, HEIGHT * unit,
				graphics.guiHeight() * guiScale);
		// The spool itself is in the corner and the line on the side of the middle of the screen.
		int spoolLeft = right ? left + (WIDTH_WITH_LINE - WIDTH) * unit : left;
		int lineSide = right ? -1 : 1;

		graphics.pose().pushMatrix();
		graphics.pose().scale(1.0F / guiScale);
		graphics.pose().translate(spoolLeft, top);
		drawSpool(graphics, unit, state == SpoolGauge.State.SNAPPED);
		if (state != SpoolGauge.State.SNAPPED) {
			drawThread(graphics, unit, lineSide, state == SpoolGauge.State.BLOCKED);
		}
		graphics.pose().popMatrix();
	}

	/** Where the drawing starts on one axis. A large offset on a small screen still leaves all of it visible. */
	private static int position(boolean fromFarEdge, int offset, int size, int screenSize) {
		int room = Math.max(0, screenSize - size);
		int kept = Math.min(offset, room);
		return fromFarEdge ? room - kept : kept;
	}

	private static void drawSpool(GuiGraphicsExtractor graphics, int unit, boolean red) {
		int color = ARGB.opaque(red ? TetherStyle.WARNING_COLOR : TetherStyle.SPOOL_COLOR);
		outlined(graphics, unit, MIDDLE - CORE_RADIUS, THREAD_TOP, MIDDLE + CORE_RADIUS, BOTTOM_FLANGE,
				ARGB.scaleRGB(color, 0.6F));
		drawFlange(graphics, unit, TOP_FLANGE, color);
		drawFlange(graphics, unit, BOTTOM_FLANGE, color);
	}

	private static void drawFlange(GuiGraphicsExtractor graphics, int unit, int top, int color) {
		int left = MIDDLE - FLANGE_RADIUS;
		int right = MIDDLE + FLANGE_RADIUS;
		outlined(graphics, unit, left, top, right, top + FLANGE_HEIGHT, color);
		int bottomEdge = top + FLANGE_HEIGHT - 1;
		graphics.fill(left * unit, bottomEdge * unit, right * unit, (bottomEdge + 1) * unit,
				ARGB.scaleRGB(color, 0.7F));
	}

	/** @param lineSide 1 if the line runs off to the right, -1 if to the left */
	private void drawThread(GuiGraphicsExtractor graphics, int unit, int lineSide, boolean blocked) {
		// In screen pixels, not units, so that it shrinks as smoothly as the screen allows.
		int thread = (int) Math.round((MIN_THREAD + (MAX_THREAD - MIN_THREAD) * gauge.lineLeft()) * unit);
		int radius = CORE_RADIUS * unit + thread;
		int left = MIDDLE * unit - radius;
		int right = MIDDLE * unit + radius;
		int color = ARGB.opaque(gauge.isWarning() ? TetherStyle.WARNING_COLOR : config.tetherColor);
		int shadow = ARGB.scaleRGB(color, 0.65F);
		graphics.fill(left - unit, THREAD_TOP * unit, right + unit, BOTTOM_FLANGE * unit,
				ARGB.opaque(TetherStyle.SPOOL_OUTLINE_COLOR));
		for (int winding = 0; winding < WINDINGS; winding++) {
			int top = (THREAD_TOP + winding * WINDING_HEIGHT) * unit;
			graphics.fill(left, top, right, top + unit, color);
			graphics.fill(left, top + unit, right, top + WINDING_HEIGHT * unit, shadow);
		}

		if (blocked) {
			drawLine(graphics, unit, lineSide, radius, WALL_START * unit, color, 1.0F);
			drawWall(graphics, unit, lineSide);
			return;
		}
		drawLine(graphics, unit, lineSide, radius, LINE_FADE_START * unit, color, 1.0F);
		for (int step = 0; step < LINE_FADE_STEPS; step++) {
			int start = (LINE_FADE_START + step) * unit;
			drawLine(graphics, unit, lineSide, start, start + unit, color, 1.0F - (step + 1.0F) / (LINE_FADE_STEPS + 1));
		}
	}

	/** A piece of the line with its dark edges, from one distance from the spool's middle to another in screen pixels. */
	private static void drawLine(GuiGraphicsExtractor graphics, int unit, int side, int from, int to, int color,
			float alpha) {
		int left = MIDDLE * unit + Math.min(side * from, side * to);
		int right = MIDDLE * unit + Math.max(side * from, side * to);
		int top = LINE_TOP * unit;
		int edge = ARGB.color(alpha, TetherStyle.SPOOL_OUTLINE_COLOR);
		graphics.fill(left, top - unit, right, top, edge);
		graphics.fill(left, top, right, top + unit, ARGB.color(alpha, color));
		graphics.fill(left, top + unit, right, top + 2 * unit, edge);
	}

	private static void drawWall(GuiGraphicsExtractor graphics, int unit, int side) {
		outlined(graphics, unit, MIDDLE + Math.min(side * WALL_START, side * WALL_END), WALL_TOP,
				MIDDLE + Math.max(side * WALL_START, side * WALL_END), WALL_BOTTOM, ARGB.opaque(TetherStyle.SPOOL_COLOR));
	}

	/** A rectangle, given in units, with a dark edge one unit wide around it that sets it off from any background. */
	private static void outlined(GuiGraphicsExtractor graphics, int unit, int left, int top, int right, int bottom,
			int color) {
		graphics.fill((left - 1) * unit, (top - 1) * unit, (right + 1) * unit, (bottom + 1) * unit,
				ARGB.opaque(TetherStyle.SPOOL_OUTLINE_COLOR));
		graphics.fill(left * unit, top * unit, right * unit, bottom * unit, color);
	}
}
