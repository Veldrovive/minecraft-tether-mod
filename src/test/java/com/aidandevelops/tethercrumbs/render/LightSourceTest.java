package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.LightCoordsUtil;
import org.junit.jupiter.api.Test;

class LightSourceTest {
	@Test
	void betweenTwoPlacesBlockAndSkyLightChangeEachOnItsOwn() {
		int torch = LightCoordsUtil.smoothPack(224, 0);
		int open = LightCoordsUtil.smoothPack(0, 240);
		assertEquals(torch, LightSource.between(0, torch, open));
		assertEquals(LightCoordsUtil.smoothPack(112, 120), LightSource.between(0.5, torch, open));
		assertEquals(open, LightSource.between(1, torch, open));
	}
}
