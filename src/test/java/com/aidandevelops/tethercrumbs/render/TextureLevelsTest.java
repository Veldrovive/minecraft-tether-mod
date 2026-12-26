package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TextureLevelsTest {
	@Test
	void levelsGoDownToASingleTexel() {
		assertEquals(1, TextureLevels.count(1, 1));
		assertEquals(3, TextureLevels.count(4, 5));
		assertEquals(4, TextureLevels.count(3, 8));
		assertEquals(4, TextureLevels.count(3, 15));
		assertEquals(1, TextureLevels.size(3, 3));
		assertEquals(2, TextureLevels.size(5, 1));
	}

	@Test
	void theSmallestIsTheAverageWithoutTheHoles() {
		int[] pixels = {0xFF102030, 0x00FFFFFF, 0xFF304050, 0x00FFFFFF, 0x00FFFFFF, 0x00FFFFFF};
		assertArrayEquals(new int[] {0x55203040}, TextureLevels.shrink(pixels, 3, 2, 1));
		assertArrayEquals(new int[] {0}, TextureLevels.shrink(new int[] {0x00FFFFFF, 0x00FFFFFF}, 2, 1, 1));
	}

	@Test
	void ofAnOddSizeTheMiddleGoesHalfToEachSide() {
		int[] row = {0xFF000000, 0xFF000000, 0xFF646464, 0xFFC8C8C8, 0xFFC8C8C8};
		assertArrayEquals(new int[] {0xFF141414, 0xFFB4B4B4}, TextureLevels.shrink(row, 5, 1, 1));
	}
}
