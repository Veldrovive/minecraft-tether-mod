package com.aidandevelops.tetherline.render;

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
	void aChoiceHoldsInEveryStyle() {
		for (TetherStyle style : TetherStyle.values()) {
			assertEquals(WaveAnimation.DIMMING, WaveAnimation.DIMMING.inForce(style));
			assertEquals(WaveAnimation.WIGGLE, WaveAnimation.WIGGLE.inForce(style));
		}
	}
}
