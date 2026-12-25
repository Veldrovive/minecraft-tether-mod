package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

class SpoolPlaceTest {
	private static final int GUI_WIDTH = 400;
	private static final int GUI_HEIGHT = 200;

	private final TetherCrumbsConfig config = new TetherCrumbsConfig();

	private void assertPlace(int unit, int left, int top, int guiScale) {
		assertEquals(new SpoolPlace(guiScale, unit, left, top), SpoolPlace.of(config, guiScale, GUI_WIDTH, GUI_HEIGHT));
	}

	@Test
	void theSpoolItselfIsAtItsDistanceFromTheCorner() {
		assertPlace(1, 400 - 4 - 12, 200 - 4 - 14, 1);
		assertPlace(3, 3 * (400 - 4 - 12), 3 * (200 - 4 - 14), 3);
		config.spoolCorner = TetherCrumbsConfig.Corner.TOP_LEFT;
		config.spoolOffsetX = 7;
		config.spoolOffsetY = 9;
		assertPlace(2, 14, 18, 2);
		config.spoolCorner = TetherCrumbsConfig.Corner.TOP_RIGHT;
		assertPlace(2, 2 * (400 - 7 - 12), 18, 2);
	}

	@Test
	void aUnitIsAWholeNumberOfScreenPixelsAndAtLeastOne() {
		config.spoolScale = 1.25F;
		assertPlace(4, 3 * (400 - 4) - 4 * 12, 3 * (200 - 4) - 4 * 14, 3);
		config.spoolScale = 0.5F;
		assertPlace(1, 400 - 4 - 12, 200 - 4 - 14, 1);
	}

	@Test
	void aLargeDistanceLeavesRoomForTheSpoolAndItsLine() {
		config.spoolOffsetX = 200;
		config.spoolOffsetY = 200;
		assertEquals(new SpoolPlace(1, 1, 8, 0), SpoolPlace.of(config, 1, 100, 60));
		config.spoolCorner = TetherCrumbsConfig.Corner.BOTTOM_LEFT;
		assertEquals(new SpoolPlace(1, 1, 80, 0), SpoolPlace.of(config, 1, 100, 60));
	}
}
