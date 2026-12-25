package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WaveAnimationTest {
	@Test
	void autoGoesByTheStyle() {
		assertEquals(WaveAnimation.DIMMING, WaveAnimation.AUTO.inForce(TetherStyle.GLOW));
		assertEquals(WaveAnimation.WIGGLE, WaveAnimation.AUTO.inForce(TetherStyle.ROPE));
		assertEquals(WaveAnimation.WIGGLE, WaveAnimation.AUTO.inForce(TetherStyle.CHAIN));
	}

	@Test
	void linesDimOrWiggleOrDoBoth() {
		for (TetherStyle style : TetherStyle.values()) {
			assertMoves(true, false, WaveAnimation.DIMMING, style);
			assertMoves(false, true, WaveAnimation.WIGGLE, style);
			assertMoves(true, true, WaveAnimation.BOTH, style);
		}
		assertMoves(true, false, WaveAnimation.AUTO, TetherStyle.GLOW);
		assertMoves(false, true, WaveAnimation.AUTO, TetherStyle.ROPE);
		assertMoves(false, true, WaveAnimation.AUTO, TetherStyle.CHAIN);
	}

	private static void assertMoves(boolean dims, boolean wiggles, WaveAnimation animation, TetherStyle style) {
		assertEquals(dims, animation.dims(style));
		assertEquals(wiggles, animation.wiggles(style));
	}

	@Test
	void aChoiceHoldsInEveryStyle() {
		for (TetherStyle style : TetherStyle.values()) {
			assertEquals(WaveAnimation.DIMMING, WaveAnimation.DIMMING.inForce(style));
			assertEquals(WaveAnimation.WIGGLE, WaveAnimation.WIGGLE.inForce(style));
			assertEquals(WaveAnimation.BOTH, WaveAnimation.BOTH.inForce(style));
		}
	}
}
