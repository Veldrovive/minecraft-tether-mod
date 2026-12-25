package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.render.MarkColors;

class PoleMarkingTest {
	@Test
	void theLastColourIsPutOnOrTakenAwayAgain() {
		int red = MarkColors.markOf(DyeColor.RED);
		assertEquals(red, PoleMarking.afterRepeat(Marks.NONE, DyeColor.RED));
		assertEquals(red, PoleMarking.afterRepeat(MarkColors.markOf(DyeColor.WHITE), DyeColor.RED));
		assertEquals(Marks.NONE, PoleMarking.afterRepeat(red, DyeColor.RED));
	}
}
