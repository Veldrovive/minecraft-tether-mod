package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class PoleClickTest {
	private boolean poleLookedAt;
	private int removed;
	private final PoleClick click = new PoleClick(() -> {
		if (!poleLookedAt) {
			return false;
		}
		poleLookedAt = false;
		removed++;
		return true;
	});

	/** @return whether the click is kept from the game */
	private boolean tick(int clickCount) {
		return click.onClientPlayerPreAttack(null, null, clickCount);
	}

	@Test
	void aFreshClickRemovesThePoleAndNothingElse() {
		poleLookedAt = true;
		assertTrue(tick(1));
		assertEquals(1, removed);
		assertTrue(tick(0), "the rest of the press does not mine the block behind");
		assertTrue(tick(0));
		assertFalse(tick(1), "the next one does");
		assertFalse(tick(0));
		assertEquals(1, removed);
	}

	@Test
	void aPoleThatIsABlockIsLeftToTheGame() {
		TetherSet set = new TetherSet();
		for (int kind : new int[] {PoleKinds.DRAWN, PoleKinds.TETHER, PoleKinds.TORCH_TETHER}) {
			set.place(PolePosition.onFloor(3 * kind, 0, 0), kind, false, null, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		assertTrue(TetherActions.isRemovedByClick(set, 0));
		assertFalse(TetherActions.isRemovedByClick(set, 1));
		assertFalse(TetherActions.isRemovedByClick(set, 2));
		assertFalse(TetherActions.isRemovedByClick(set, TetherSet.NO_POLE));
		assertFalse(TetherActions.isRemovedByClick(null, TetherSet.NO_POLE));
	}

	@Test
	void holdingTheButtonNeverRemovesAPole() {
		assertFalse(tick(1));
		poleLookedAt = true;
		assertFalse(tick(0));
		assertFalse(tick(0));
		assertEquals(0, removed);
	}

	@Test
	void theRestOfAPressRemovesNoSecondPole() {
		poleLookedAt = true;
		tick(1);
		poleLookedAt = true;
		assertTrue(tick(0));
		assertEquals(1, removed);
		assertTrue(tick(1));
		assertEquals(2, removed);
	}
}
