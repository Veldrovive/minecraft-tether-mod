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
 * Draws the {@link SpoolGauge}: an upright spool, two flanges and a core, with thread wound on it. Made of rectangles
 * whose edges are on whole screen pixels at any GUI scale and any size in the settings.
 */
public final class SpoolHud implements HudElement {
	/** The drawing's size and parts, in units that are one GUI pixel at the default size. */
	private static final int WIDTH = 18;
	private static final int HEIGHT = 20;
	private static final int FLANGE_LEFT = 1;
	private static final int FLANGE_RIGHT = WIDTH - 1;
	private static final int TOP_FLANGE = 2;
	private static final int FLANGE_HEIGHT = 3;
	private static final int THREAD_TOP = TOP_FLANGE + FLANGE_HEIGHT;
	private static final int WINDINGS = 5;
	private static final int WINDING_HEIGHT = 2;
	private static final int BOTTOM_FLANGE = THREAD_TOP + WINDINGS * WINDING_HEIGHT;
	private static final int CORE_RADIUS = 2;
	/** Thread on each side of the core. Even the last bit of line shows some, or its red could not be seen. */
	private static final int MIN_THREAD = 1;
	private static final int MAX_THREAD = 5;
	private static final int WALL_RADIUS = 1;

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
		int left = position(config.spoolCorner.right, config.spoolOffsetX * guiScale, WIDTH * unit,
				graphics.guiWidth() * guiScale);
		int top = position(config.spoolCorner.bottom, config.spoolOffsetY * guiScale, HEIGHT * unit,
				graphics.guiHeight() * guiScale);

		graphics.pose().pushMatrix();
		graphics.pose().scale(1.0F / guiScale);
		graphics.pose().translate(left, top);
		drawSpool(graphics, unit, state == SpoolGauge.State.SNAPPED);
		if (state != SpoolGauge.State.SNAPPED) {
			drawThread(graphics, unit);
		}
		if (state == SpoolGauge.State.BLOCKED) {
			drawWall(graphics, unit);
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
		int color = red ? TetherStyle.WARNING_COLOR : TetherStyle.SPOOL_COLOR;
		int middle = WIDTH / 2;
		outlined(graphics, unit, middle - CORE_RADIUS, THREAD_TOP, middle + CORE_RADIUS, BOTTOM_FLANGE,
				ARGB.scaleRGB(ARGB.opaque(color), 0.6F));
		drawFlange(graphics, unit, TOP_FLANGE, color);
		drawFlange(graphics, unit, BOTTOM_FLANGE, color);
	}

	private static void drawFlange(GuiGraphicsExtractor graphics, int unit, int top, int color) {
		outlined(graphics, unit, FLANGE_LEFT, top, FLANGE_RIGHT, top + FLANGE_HEIGHT, ARGB.opaque(color));
		int bottomEdge = top + FLANGE_HEIGHT - 1;
		graphics.fill(FLANGE_LEFT * unit, bottomEdge * unit, FLANGE_RIGHT * unit, (bottomEdge + 1) * unit,
				ARGB.scaleRGB(ARGB.opaque(color), 0.7F));
	}

	private void drawThread(GuiGraphicsExtractor graphics, int unit) {
		// In screen pixels, not units, so that it shrinks as smoothly as the screen allows.
		int thread = (int) Math.round((MIN_THREAD + (MAX_THREAD - MIN_THREAD) * gauge.lineLeft()) * unit);
		int left = (WIDTH / 2 - CORE_RADIUS) * unit - thread;
		int right = (WIDTH / 2 + CORE_RADIUS) * unit + thread;
		int color = ARGB.opaque(gauge.isWarning() ? TetherStyle.WARNING_COLOR : config.tetherColor);
		int shadow = ARGB.scaleRGB(color, 0.65F);
		for (int winding = 0; winding < WINDINGS; winding++) {
			int top = (THREAD_TOP + winding * WINDING_HEIGHT) * unit;
			graphics.fill(left, top, right, top + unit, color);
			graphics.fill(left, top + unit, right, top + WINDING_HEIGHT * unit, shadow);
		}
	}

	private static void drawWall(GuiGraphicsExtractor graphics, int unit) {
		outlined(graphics, unit, WIDTH / 2 - WALL_RADIUS, 1, WIDTH / 2 + WALL_RADIUS, HEIGHT - 1,
				ARGB.opaque(TetherStyle.SPOOL_COLOR));
	}

	/** A rectangle, given in units, with a dark edge one unit wide around it that sets it off from any background. */
	private static void outlined(GuiGraphicsExtractor graphics, int unit, int left, int top, int right, int bottom,
			int color) {
		graphics.fill((left - 1) * unit, (top - 1) * unit, (right + 1) * unit, (bottom + 1) * unit,
				ARGB.opaque(TetherStyle.SPOOL_OUTLINE_COLOR));
		graphics.fill(left * unit, top * unit, right * unit, bottom * unit, color);
	}
}
