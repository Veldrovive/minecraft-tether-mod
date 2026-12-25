package com.aidandevelops.tethercrumbs.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RateLimitTest {
	private final RateLimit limit = new RateLimit(1000);

	private int allowed(int requests, long nowMillis) {
		int allowed = 0;
		for (int i = 0; i < requests; i++) {
			if (limit.allow(nowMillis)) {
				allowed++;
			}
		}
		return allowed;
	}

	@Test
	void aFloodIsCutOffAndRecoversWithTime() {
		assertEquals(20, allowed(1000, 1000));
		assertEquals(5, allowed(1000, 1500));
		assertEquals(20, allowed(1000, 1_000_000));
	}

	@Test
	void pressingAKeyFiveTimesASecondIsNeverCutOff() {
		for (int press = 0; press < 1000; press++) {
			assertTrue(limit.allow(1000 + press * 200L));
		}
	}
}
