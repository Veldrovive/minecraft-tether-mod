package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.config.ServerRules.RemovePermission;

class BlockPolesTest {
	private static final ServerRules CRAFTED = new ServerRules(16, true, 0, RemovePermission.ANYONE, false);

	@Test
	void withoutTheItemsNothingMustBeCrafted() {
		assertFalse(BlockPoles.mustBeCrafted(false, false, null, true));
		assertFalse(BlockPoles.mustBeCrafted(false, true, CRAFTED, true));
	}

	@Test
	void inTheirOwnWorldThePlayerDecides() {
		assertTrue(BlockPoles.mustBeCrafted(true, false, null, true));
		assertFalse(BlockPoles.mustBeCrafted(true, false, null, false));
	}

	@Test
	void elsewhereTheServerDecidesAndWithoutTheModNobody() {
		assertTrue(BlockPoles.mustBeCrafted(true, true, CRAFTED, false));
		assertFalse(BlockPoles.mustBeCrafted(true, true, CRAFTED.withFreePlacing(), true));
		assertFalse(BlockPoles.mustBeCrafted(true, true, null, true));
	}
}
