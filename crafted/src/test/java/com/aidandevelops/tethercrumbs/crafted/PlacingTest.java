package com.aidandevelops.tethercrumbs.crafted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Which tether is used up, and who is known to have placed it. */
class PlacingTest {
	private static String first(String mainHand, String offHand, String... inventory) {
		return CraftedBodies.firstTether(mainHand, offHand, List.of(inventory), item -> item.startsWith("tether"));
	}

	@Test
	void theHandsComeFirstAndThenTheInventoryInOrder() {
		assertEquals("tether main", first("tether main", "tether off", "tether 1"));
		assertEquals("tether off", first("pickaxe", "tether off", "tether 1", "pickaxe"));
		assertEquals("tether 2", first("pickaxe", "torch", "pickaxe", "tether 2", "tether 3"));
		assertNull(first("pickaxe", "torch", "pickaxe"));
	}

	@Test
	void thePlacerIsKnownOnlyWhilePlacing() {
		UUID player = new UUID(1, 2);
		Placer placer = new Placer(player, true);
		assertEquals(placer, placer.during(Placer::current));
		assertNull(Placer.current().player());
		assertThrows(IllegalStateException.class, () -> placer.during(() -> {
			assertTrue(Placer.current().anchor());
			throw new IllegalStateException();
		}));
		assertEquals(new Placer(null, false), Placer.current());
	}
}
