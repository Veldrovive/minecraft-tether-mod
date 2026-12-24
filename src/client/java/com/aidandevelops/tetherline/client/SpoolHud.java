package com.aidandevelops.tetherline.client;

import java.util.function.BooleanSupplier;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.render.TetherLook;

/**
 * Draws the {@link SpoolGauge}: an upright spool, two flanges and a core, with thread wound on it. The end of the thread
 * runs off toward the middle of the screen, unless a wall stops it. Made of rectangles, at a {@link SpoolPlace}.
 */
public final class SpoolHud implements HudElement {
	/** The spool's parts, in units. */
	private static final int MIDDLE = SpoolPlace.WIDTH / 2;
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
	private static final int LINE_END = SpoolPlace.WIDTH_WITH_LINE - MIDDLE;
	/** The line fades out in steps of one unit, so that it seems to go on. */
	private static final int LINE_FADE_STEPS = 4;
	private static final int LINE_FADE_START = LINE_END - LINE_FADE_STEPS;
	private static final int WALL_START = 9;
	private static final int WALL_END = 11;
	private static final int WALL_TOP = 2;
	private static final int WALL_BOTTOM = SpoolPlace.HEIGHT - 2;

	private final TetherlineConfig config = TetherlineConfig.get();
	private final SpoolGauge gauge;

	private final BooleanSupplier placeTaken;

	private @Nullable SpoolPlace place;
	private int placedScale;
	private int placedWidth;
	private int placedHeight;
	private float placedSize;
	private TetherlineConfig.@Nullable Corner placedCorner;
	private int placedOffsetX;
	private int placedOffsetY;
	/** As it was drawn last, which nearly always is how it is to be drawn again, and what it shows. */
	private @Nullable SpoolDrawing drawing;
	private SpoolGauge.@Nullable State drawnState;
	private int drawnThread;
	private int drawnThreadColor;

	private SpoolHud(SpoolGauge gauge, BooleanSupplier placeTaken) {
		this.gauge = gauge;
		this.placeTaken = placeTaken;
	}

	/** @param placeTaken whether something else is drawn where the spool would be */
	public static void register(SpoolGauge gauge, BooleanSupplier placeTaken) {
		// Below the chat and titles, and hidden together with the rest of the HUD.
		HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS,
				Identifier.fromNamespaceAndPath(Tetherline.MOD_ID, "spool"), new SpoolHud(gauge, placeTaken));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		SpoolGauge.State state = gauge.state(Util.getMillis());
		if (state == SpoolGauge.State.HIDDEN || !config.showSpool || placeTaken.getAsBoolean()) {
			return;
		}
		findPlace(Minecraft.getInstance().getWindow().getGuiScale(), graphics.guiWidth(), graphics.guiHeight());
		// In screen pixels, not units, so that it shrinks as smoothly as the screen allows.
		int thread = (int) Math.round((MIN_THREAD + (MAX_THREAD - MIN_THREAD) * gauge.lineLeft()) * place.unit());
		int threadColor = ARGB.opaque(gauge.isWarning() ? TetherLook.WARNING_COLOR : config.style.lineColor(config));

		place.push(graphics);
		if (drawing == null || state != drawnState || thread != drawnThread || threadColor != drawnThreadColor
				|| !drawing.fits(graphics)) {
			drawnState = state;
			drawnThread = thread;
			drawnThreadColor = threadColor;
			drawing = new SpoolDrawing(graphics);
			drawSpool(drawing, state == SpoolGauge.State.SNAPPED);
			if (state != SpoolGauge.State.SNAPPED) {
				drawThread(drawing, state == SpoolGauge.State.BLOCKED);
			}
		}
		drawing.submit(graphics);
		graphics.pose().popMatrix();
	}

	/** Works out {@link #place} if it is another than in the last frame. */
	private void findPlace(int guiScale, int guiWidth, int guiHeight) {
		if (place != null && guiScale == placedScale && guiWidth == placedWidth && guiHeight == placedHeight
				&& config.spoolScale == placedSize && config.spoolCorner == placedCorner
				&& config.spoolOffsetX == placedOffsetX && config.spoolOffsetY == placedOffsetY) {
			return;
		}
		placedScale = guiScale;
		placedWidth = guiWidth;
		placedHeight = guiHeight;
		placedSize = config.spoolScale;
		placedCorner = config.spoolCorner;
		placedOffsetX = config.spoolOffsetX;
		placedOffsetY = config.spoolOffsetY;
		place = SpoolPlace.of(config, guiScale, guiWidth, guiHeight);
		drawing = null;
	}

	private void drawSpool(SpoolDrawing drawing, boolean red) {
		int color = ARGB.opaque(red ? TetherLook.WARNING_COLOR : TetherLook.SPOOL_COLOR);
		place.fillOutlined(drawing, MIDDLE - CORE_RADIUS, THREAD_TOP, MIDDLE + CORE_RADIUS, BOTTOM_FLANGE,
				ARGB.scaleRGB(color, 0.6F));
		drawFlange(drawing, TOP_FLANGE, color);
		drawFlange(drawing, BOTTOM_FLANGE, color);
	}

	private void drawFlange(SpoolDrawing drawing, int top, int color) {
		int left = MIDDLE - FLANGE_RADIUS;
		int right = MIDDLE + FLANGE_RADIUS;
		place.fillOutlined(drawing, left, top, right, top + FLANGE_HEIGHT, color);
		int bottomEdge = top + FLANGE_HEIGHT - 1;
		place.fill(drawing, left, bottomEdge, right, bottomEdge + 1, ARGB.scaleRGB(color, 0.7F));
	}

	private void drawThread(SpoolDrawing drawing, boolean blocked) {
		int unit = place.unit();
		// 1 if the line runs off to the right, -1 if to the left.
		int lineSide = config.spoolCorner.right ? -1 : 1;
		int radius = CORE_RADIUS * unit + drawnThread;
		int left = MIDDLE * unit - radius;
		int right = MIDDLE * unit + radius;
		int color = drawnThreadColor;
		int shadow = ARGB.scaleRGB(color, 0.65F);
		drawing.fill(left - unit, THREAD_TOP * unit, right + unit, BOTTOM_FLANGE * unit,
				ARGB.opaque(TetherLook.SPOOL_OUTLINE_COLOR));
		for (int winding = 0; winding < WINDINGS; winding++) {
			int top = (THREAD_TOP + winding * WINDING_HEIGHT) * unit;
			drawing.fill(left, top, right, top + unit, color);
			drawing.fill(left, top + unit, right, top + WINDING_HEIGHT * unit, shadow);
		}

		if (blocked) {
			drawLine(drawing, unit, lineSide, radius, WALL_START * unit, color, 1.0F);
			drawWall(drawing, lineSide);
			return;
		}
		drawLine(drawing, unit, lineSide, radius, LINE_FADE_START * unit, color, 1.0F);
		for (int step = 0; step < LINE_FADE_STEPS; step++) {
			int start = (LINE_FADE_START + step) * unit;
			drawLine(drawing, unit, lineSide, start, start + unit, color, 1.0F - (step + 1.0F) / (LINE_FADE_STEPS + 1));
		}
	}

	/** A piece of the line with its dark edges, from one distance from the spool's middle to another in screen pixels. */
	private static void drawLine(SpoolDrawing drawing, int unit, int side, int from, int to, int color,
			float alpha) {
		int left = MIDDLE * unit + Math.min(side * from, side * to);
		int right = MIDDLE * unit + Math.max(side * from, side * to);
		int top = LINE_TOP * unit;
		int edge = ARGB.color(alpha, TetherLook.SPOOL_OUTLINE_COLOR);
		drawing.fill(left, top - unit, right, top, edge);
		drawing.fill(left, top, right, top + unit, ARGB.color(alpha, color));
		drawing.fill(left, top + unit, right, top + 2 * unit, edge);
	}

	private void drawWall(SpoolDrawing drawing, int side) {
		place.fillOutlined(drawing, MIDDLE + Math.min(side * WALL_START, side * WALL_END), WALL_TOP,
				MIDDLE + Math.max(side * WALL_START, side * WALL_END), WALL_BOTTOM, ARGB.opaque(TetherLook.SPOOL_COLOR));
	}
}
