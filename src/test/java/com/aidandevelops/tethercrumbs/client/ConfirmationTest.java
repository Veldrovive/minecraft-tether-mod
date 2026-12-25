package com.aidandevelops.tethercrumbs.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ConfirmationTest {
	private final Confirmation confirmation = new Confirmation();

	@Test
	void needsTheSameRequestTwiceInTime() {
		assertFalse(confirmation.confirm("a", 0));
		assertTrue(confirmation.confirm("a", Confirmation.TIMEOUT_MILLIS));
		// And again from the start.
		assertFalse(confirmation.confirm("a", Confirmation.TIMEOUT_MILLIS + 1));
	}

	@Test
	void anotherRequestOrTooLongAWaitStartsOver() {
		assertFalse(confirmation.confirm("a", 0));
		assertFalse(confirmation.confirm("b", 1));
		assertFalse(confirmation.confirm("a", 2));
		assertFalse(confirmation.confirm("a", 3 + Confirmation.TIMEOUT_MILLIS));
		assertTrue(confirmation.confirm("a", 4 + Confirmation.TIMEOUT_MILLIS));
	}
}
