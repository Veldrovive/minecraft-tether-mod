package com.aidandevelops.tetherline.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RibbonCurveTest {
	@Test
	void droopsMostInTheMiddleAndNotAtTheEnds() {
		double sag = RibbonCurve.sag(8);
		assertEquals(0.4, sag, 1e-9);
		assertEquals(0, RibbonCurve.offset(sag, 0), 0);
		assertEquals(0, RibbonCurve.offset(sag, 1), 0);
		assertEquals(-sag, RibbonCurve.offset(sag, 0.5), 1e-9);
		assertEquals(RibbonCurve.offset(sag, 0.2), RibbonCurve.offset(sag, 0.8), 1e-9);
	}

	@Test
	void droopIsLimited() {
		assertEquals(TetherStyle.MAX_SAG, RibbonCurve.sag(48));
	}

	@Test
	void slopeIsTheDerivativeOfTheOffset() {
		double step = 1e-6;
		for (double t = 0.1; t < 1; t += 0.2) {
			double measured = (RibbonCurve.offset(0.5, t + step) - RibbonCurve.offset(0.5, t - step)) / (2 * step);
			assertEquals(measured, RibbonCurve.slope(0.5, t), 1e-6);
		}
	}

	@Test
	void segmentsGrowWithLengthWithinLimits() {
		assertEquals(TetherStyle.MIN_SEGMENTS, RibbonCurve.segments(0));
		assertEquals(TetherStyle.MIN_SEGMENTS, RibbonCurve.segments(1));
		assertEquals(11, RibbonCurve.segments(16));
		assertEquals(TetherStyle.MAX_SEGMENTS, RibbonCurve.segments(1.0e6));
	}
}
