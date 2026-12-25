package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Sizes are in GUI pixels. Whatever the scale, the game keeps to at least 320 by 240 unless the window is smaller. */
class MarkScreenTest {
	private static final int LINES = 1;

	@Test
	void theMenuIsBesideTheCrosshairAndAboveTheBars() {
		int panelHeight = MarkScreen.panelHeight(LINES);
		for (int width = 320; width <= 4000; width += 7) {
			int left = MarkScreen.left(width);
			assertEquals(width / 2 + MarkScreen.FROM_CROSSHAIR, left);
			assertTrue(left + MarkScreen.PANEL_WIDTH <= width);
		}
		for (int height = 240; height <= 2200; height++) {
			int top = MarkScreen.top(height, panelHeight);
			assertTrue(top >= 0 && top + panelHeight <= height - MarkScreen.BARS_HEIGHT, "at " + height);
		}
	}

	/** It then covers something, but starts on the screen. */
	@Test
	void aWindowThatIsTooSmallStillShowsTheMenusStart() {
		assertEquals(0, MarkScreen.top(150, MarkScreen.panelHeight(LINES)));
		assertEquals(200 - MarkScreen.PANEL_WIDTH, MarkScreen.left(200));
		assertEquals(0, MarkScreen.left(MarkScreen.PANEL_WIDTH - 1));
	}
}
