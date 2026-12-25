package com.aidandevelops.tethercrumbs.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.render.TetherLook;

/**
 * Where the settings put the spool on the screen, which is also where the inventory screens have their button. All
 * numbers are in screen pixels, not GUI pixels, so that edges are on whole pixels at any GUI scale and any size.
 *
 * @param unit the side of one square of the drawing
 * @param left where the spool itself starts, without the line that runs off it
 */
record SpoolPlace(int guiScale, int unit, int left, int top) {
	/** Whatever takes rectangles of one colour. */
	@FunctionalInterface
	interface Canvas {
		void fill(int x0, int y0, int x1, int y1, int color);
	}

	/** The spool's size, in units that are one GUI pixel at the default size. */
	static final int WIDTH = 12;
	static final int HEIGHT = 14;
	/** With the line that runs off it on one side. */
	static final int WIDTH_WITH_LINE = 20;

	/** @param guiWidth the size of the screen in GUI pixels, as is {@code guiHeight} */
	static SpoolPlace of(TetherCrumbsConfig config, int guiScale, int guiWidth, int guiHeight) {
		int unit = Math.max(1, Math.round(guiScale * config.spoolScale));
		boolean right = config.spoolCorner.right;
		int left = position(right, config.spoolOffsetX * guiScale, WIDTH_WITH_LINE * unit, guiWidth * guiScale);
		int top = position(config.spoolCorner.bottom, config.spoolOffsetY * guiScale, HEIGHT * unit,
				guiHeight * guiScale);
		// The spool itself is in the corner and the line on the side of the middle of the screen.
		return new SpoolPlace(guiScale, unit, right ? left + (WIDTH_WITH_LINE - WIDTH) * unit : left, top);
	}

	/** Where the drawing starts on one axis. A large offset on a small screen still leaves all of it visible. */
	private static int position(boolean fromFarEdge, int offset, int size, int screenSize) {
		int room = Math.max(0, screenSize - size);
		int kept = Math.min(offset, room);
		return fromFarEdge ? room - kept : kept;
	}

	/** From here on 0, 0 is the spool's corner and lengths are screen pixels. To be ended with {@code popMatrix}. */
	void push(GuiGraphicsExtractor graphics) {
		graphics.pose().pushMatrix();
		graphics.pose().scale(1.0F / guiScale);
		graphics.pose().translate(left, top);
	}

	/** Fills a rectangle given in units. */
	void fill(Canvas canvas, int left, int top, int right, int bottom, int color) {
		canvas.fill(left * unit, top * unit, right * unit, bottom * unit, color);
	}

	/** A rectangle, given in units, with a dark edge one unit wide around it that sets it off from any background. */
	void fillOutlined(Canvas canvas, int left, int top, int right, int bottom, int color) {
		fill(canvas, left - 1, top - 1, right + 1, bottom + 1, ARGB.opaque(TetherLook.SPOOL_OUTLINE_COLOR));
		fill(canvas, left, top, right, bottom, color);
	}
}
