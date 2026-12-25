package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.TetherCell;

class CellBoxTest {
	private static LongOpenHashSet newCells(long centre, int range, long oldCentre, int oldRange) {
		LongOpenHashSet found = new LongOpenHashSet();
		CellBox.forEachNew(centre, range, oldCentre, oldRange, cell -> assertTrue(found.add(cell), "visited twice"));
		return found;
	}

	@Test
	void exactlyTheCellsThatWereNotInTheOldBoxAreNew() {
		Random random = new Random(5);
		for (int i = 0; i < 500; i++) {
			int range = random.nextInt(5);
			int oldRange = random.nextInt(-1, 5);
			long centre = TetherCell.key(random.nextInt(-4, 4), random.nextInt(-4, 4), random.nextInt(-4, 4));
			long oldCentre = TetherCell.key(random.nextInt(-4, 4), random.nextInt(-4, 4), random.nextInt(-4, 4));
			LongOpenHashSet expected = new LongOpenHashSet();
			for (int x = -9; x <= 9; x++) {
				for (int y = -9; y <= 9; y++) {
					for (int z = -9; z <= 9; z++) {
						long cell = TetherCell.key(x, y, z);
						if (CellBox.contains(centre, range, cell) && !CellBox.contains(oldCentre, oldRange, cell)) {
							expected.add(cell);
						}
					}
				}
			}
			assertEquals(expected, newCells(centre, range, oldCentre, oldRange));
		}
	}

	@Test
	void aStepToTheNextCellTakesInOneLayer() {
		assertEquals(9 * 9, newCells(TetherCell.key(1, 0, 0), 4, TetherCell.key(0, 0, 0), 4).size());
		assertEquals(9 * 9 * 9, newCells(TetherCell.key(1, 0, 0), 4, 0, CellBox.NOTHING).size());
	}
}
