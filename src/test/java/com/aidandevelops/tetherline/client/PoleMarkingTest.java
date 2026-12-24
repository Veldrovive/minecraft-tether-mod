package com.aidandevelops.tetherline.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.core.Marks;
import com.aidandevelops.tetherline.render.MarkColors;

class PoleMarkingTest {
	@Test
	void theLastColourIsPutOnOrTakenAwayAgain() {
		int red = MarkColors.markOf(DyeColor.RED);
		assertEquals(red, PoleMarking.afterRepeat(Marks.NONE, DyeColor.RED));
		assertEquals(red, PoleMarking.afterRepeat(MarkColors.markOf(DyeColor.WHITE), DyeColor.RED));
		assertEquals(Marks.NONE, PoleMarking.afterRepeat(red, DyeColor.RED));
	}
}
