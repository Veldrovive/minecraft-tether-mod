package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PickaxeClickTest {
	private boolean ready = true;
	private boolean shiftHeld;
	private boolean blockLookedAt = true;
	private int atFeet;
	private int onSurface;
	private final PickaxeClick click = new PickaxeClick(() -> ready, () -> shiftHeld, () -> blockLookedAt, () -> atFeet++,
			() -> onSurface++);

	private void assertPlaced(int expectedAtFeet, int expectedOnSurface) {
		assertEquals(expectedAtFeet, atFeet, "at the feet");
		assertEquals(expectedOnSurface, onSurface, "on the block looked at");
	}

	@Test
	void withShiftAClickOnABlockIsTakenAtOnceWithTheRestOfItsPress() {
		shiftHeld = true;
		assertTrue(click.takesUse(true));
		assertPlaced(0, 1);
		assertTrue(click.takesUse(false), "the rest of the press does not go to the other hand");
		shiftHeld = false;
		blockLookedAt = false;
		assertTrue(click.takesUse(false), "whatever has changed meanwhile");
		assertPlaced(0, 1);
	}

	@Test
	void theNextPressIsDecidedAnew() {
		shiftHeld = true;
		click.takesUse(true);
		assertTrue(click.takesUse(true));
		assertPlaced(0, 2);
		shiftHeld = false;
		assertFalse(click.takesUse(true));
		assertFalse(click.takesUse(false));
		assertPlaced(0, 2);
	}

	@Test
	void withoutShiftTheGameComesFirst() {
		assertFalse(click.takesUse(true));
		assertFalse(click.takesUse(false));
		assertPlaced(0, 0);
		click.clickUnused();
		assertPlaced(1, 0);
	}

	@Test
	void withShiftButNoBlockTheGameComesFirstToo() {
		shiftHeld = true;
		blockLookedAt = false;
		assertFalse(click.takesUse(true));
		assertPlaced(0, 0);
		click.clickUnused();
		assertPlaced(0, 1);
	}

	@Test
	void holdingTheKeyNeverPlacesAPole() {
		assertFalse(click.takesUse(true));
		shiftHeld = true;
		assertFalse(click.takesUse(false));
		assertPlaced(0, 0);
	}

	@Test
	void doesNothingWhenNotReady() {
		ready = false;
		for (boolean shift : new boolean[] {false, true}) {
			shiftHeld = shift;
			assertFalse(click.takesUse(true));
			click.clickUnused();
		}
		assertPlaced(0, 0);
	}
}
