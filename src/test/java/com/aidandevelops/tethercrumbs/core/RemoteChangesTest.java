package com.aidandevelops.tethercrumbs.core;

import static com.aidandevelops.tethercrumbs.core.TestSets.ALEX;
import static com.aidandevelops.tethercrumbs.core.TestSets.CLEAR;
import static com.aidandevelops.tethercrumbs.core.TestSets.STEVE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;

/** Changes that a server decided, and who owns a pole. */
class RemoteChangesTest {
	private final TetherSet set = new TetherSet();

	@Test
	void addsAPoleAsItIsTold() {
		set.add(4, PolePosition.onFloor(0, 0, 0), true, ALEX, IntList.of());
		// Nearer than the rules allow, farther than a link may be, and over a gap in the ids.
		set.add(9, new PolePosition(0, 0, 0, Mount.CEILING), false, null, IntList.of(4));
		set.add(10, PolePosition.onFloor(500, 0, 0), false, STEVE, IntList.of(9, 4));
		assertEquals(3, set.poleCount());
		assertEquals(3, set.linkCount());
		assertEquals(ALEX, set.owner(4));
		assertNull(set.owner(9));
		assertEquals(500.0, set.distance(10));
		assertEquals(11, set.nextId());
	}

	@Test
	void refusesWhatCannotBeAndChangesNothing() {
		set.add(4, PolePosition.onFloor(0, 0, 0), true, null, IntList.of());
		long version = set.version();
		assertThrows(IllegalArgumentException.class, () -> set.add(4, PolePosition.onFloor(9, 0, 0), false, null,
				IntList.of()));
		assertThrows(IllegalArgumentException.class, () -> set.add(5, PolePosition.onFloor(9, 0, 0), false, null,
				IntList.of(3)));
		assertThrows(IllegalArgumentException.class, () -> set.add(5, PolePosition.onFloor(9, 0, 0), false, null,
				IntList.of(5)));
		assertThrows(IllegalArgumentException.class, () -> set.add(5, PolePosition.onFloor(9, 0, 0), false, null,
				IntList.of(4, 4)));
		assertEquals(version, set.version());
		assertEquals(1, set.poleCount());
		assertEquals(5, set.nextId());
	}

	@Test
	void ownersAreCountedWithoutThePolesThatAreGone() {
		// Enough removals for the empty slots to be cleared out.
		for (int i = 0; i < 400; i++) {
			set.place(PolePosition.onFloor(i * 2, 0, 0), PoleKinds.DRAWN, false, i % 4 == 0 ? ALEX : STEVE, TetherRules.DEFAULT, CLEAR);
		}
		assertEquals(100, set.countOwnedBy(ALEX));
		for (int id = 0; id < 400; id++) {
			if (id % 8 != 0) {
				set.remove(id);
			}
		}
		assertEquals(50, set.countOwnedBy(ALEX));
		assertEquals(0, set.countOwnedBy(STEVE));
		assertEquals(ALEX, set.owner(392));
	}
}
