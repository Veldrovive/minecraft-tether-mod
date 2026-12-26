package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PlayerConnectionTest {
	@Test
	void withoutATetherInTheHandShiftDecides() {
		assertFalse(PlayerConnection.goesByAim(false, false, false));
		assertTrue(PlayerConnection.goesByAim(false, true, false));
		assertFalse(PlayerConnection.goesByAim(false, true, true), "Shift in a screen has another meaning");
	}

	@Test
	void aTetherInTheHandComesBeforeAllElse() {
		for (boolean shiftDown : new boolean[] {false, true}) {
			for (boolean screenOpen : new boolean[] {false, true}) {
				assertTrue(PlayerConnection.goesByAim(true, shiftDown, screenOpen));
			}
		}
	}
}
