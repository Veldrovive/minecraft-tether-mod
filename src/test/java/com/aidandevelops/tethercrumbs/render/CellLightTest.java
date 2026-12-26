package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Random;

import net.minecraft.util.Mth;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class CellLightTest {
	private final TetherCrumbsConfig config = new TetherCrumbsConfig();
	private final TetherSet set = new TetherSet();
	private int brighterX = Integer.MIN_VALUE;
	/** Another light in every block, so that a sample one block off shows. */
	private final LightSource light = (x, y, z) -> (Mth.floor(x) * 31 + Mth.floor(y)) * 31 + Mth.floor(z)
			+ (Mth.floor(x) == brighterX ? 1 << 20 : 0);

	private void assertSameAsTheMesh(String what) {
		CellLight cellLight = new CellLight();
		set.forEachCell(cell -> {
			try (CellGeometry geometry = CellGeometry.build(set, cell, config, false, light)) {
				assertEquals(geometry.lightSignature, cellLight.signature(set, cell, light), what);
			}
		});
	}

	/** Or a cell would be meshed again and again though nothing changes. */
	@Test
	void anUnchangedLightHasTheSignatureOfTheMesh() {
		config.style = TetherStyle.ROPE;
		Random random = new Random(3);
		for (int i = 0; i < 2_000; i++) {
			Mount mount = Mount.values()[random.nextInt(6)];
			set.place(new PolePosition(random.nextInt(-90, 90), random.nextInt(-600, 1500), random.nextInt(-90, 90), mount,
					mount.isWall() ? random.nextInt(16) : 0), random.nextInt(9) == 0, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		assertSameAsTheMesh("random");
	}

	@Test
	void anotherLightAnywhereAlongALinkChangesIt() {
		config.style = TetherStyle.ROPE;
		set.place(PolePosition.onFloor(1, 1024, 0), true, TetherRules.DEFAULT, TestSets.CLEAR);
		set.place(PolePosition.onFloor(13, 1024, 0), false, TetherRules.DEFAULT, TestSets.CLEAR);
		CellLight cellLight = new CellLight();
		long cell = set.cellOf(0);
		long before = cellLight.signature(set, cell, light);
		assertEquals(before, cellLight.signature(set, cell, light));
		int seen = 0;
		for (brighterX = 1; brighterX <= 13; brighterX++) {
			seen += cellLight.signature(set, cell, light) == before ? 0 : 1;
		}
		// As many blocks as there are joints on the link, both heads among them.
		assertEquals(Math.min(13, RibbonCurve.segments(12) + 1), seen);
		brighterX = 1;
		assertNotEquals(before, cellLight.signature(set, cell, light));
	}
}
