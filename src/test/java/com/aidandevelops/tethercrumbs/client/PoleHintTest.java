package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class PoleHintTest {
	private static final Component CLICK = Component.literal("Left Button");
	private static final Component J = Component.literal("J");
	private static final Component K = Component.literal("K");

	private static Component text(String name, Object... arguments) {
		return Component.translatable("tethercrumbs.hint." + name, arguments);
	}

	@Test
	void namesEveryKeyThatDoesSomething() {
		Component remove = text("remove", text("either_key", CLICK, J));
		assertEquals(text("both_actions", remove, text("make_anchor", K)), PoleHint.describe(false, CLICK, J, K));
		assertEquals(text("both_actions", remove, text("make_tether", K)), PoleHint.describe(true, CLICK, J, K));
	}

	@Test
	void withoutClickingOnlyTheKeyRemoves() {
		assertEquals(text("both_actions", text("remove", J), text("make_anchor", K)),
				PoleHint.describe(false, null, J, K));
		assertEquals(text("both_actions", text("remove", J), text("make_tether", K)),
				PoleHint.describe(true, null, J, K));
	}

	@Test
	void keysThatAreNotBoundAreLeftOut() {
		assertEquals(text("both_actions", text("remove", CLICK), text("make_anchor", K)),
				PoleHint.describe(false, CLICK, null, K));
		assertEquals(text("remove", text("either_key", CLICK, J)), PoleHint.describe(false, CLICK, J, null));
		assertEquals(text("make_anchor", K), PoleHint.describe(false, null, null, K));
		assertEquals(text("make_tether", K), PoleHint.describe(true, null, null, K));
		assertEquals(text("remove", J), PoleHint.describe(true, null, J, null));
	}

	@Test
	void withNoKeyAtAllThereIsNoHint() {
		assertNull(PoleHint.describe(false, null, null, null));
		assertNull(PoleHint.describe(true, null, null, null));
	}
}
