package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.ARGB;
import org.junit.jupiter.api.Test;

class TetherLookTest {
	@Test
	void greyedColoursAreDullerAndAsOpaque() {
		for (int color : new int[] {0xFF000000 | TetherLook.WARNING_COLOR, 0x8028D7FF, 0xFF000000 | TetherLook.SPOOL_COLOR}) {
			int greyed = TetherLook.greyed(color);
			assertEquals(ARGB.alpha(color), ARGB.alpha(greyed));
			assertTrue(range(greyed) <= range(color) / 3 + 1);
			assertTrue(ARGB.red(ARGB.greyscale(greyed)) < ARGB.red(ARGB.greyscale(color)));
		}
		assertTrue(range(TetherLook.greyed(0xFF000000 | TetherLook.WARNING_COLOR)) > 10, "red can still be told from the rest");
	}

	/** Between the strongest and the weakest part of a colour: 0 for a grey. */
	private static int range(int color) {
		int red = ARGB.red(color);
		int green = ARGB.green(color);
		int blue = ARGB.blue(color);
		return Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue));
	}
}
