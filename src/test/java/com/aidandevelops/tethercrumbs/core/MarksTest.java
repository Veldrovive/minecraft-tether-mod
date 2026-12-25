package com.aidandevelops.tethercrumbs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;

class MarksTest {
	@Test
	void aMarkIsSetReplacedAndCleared() {
		TetherSet set = new TetherSet();
		int pole = TestSets.pole(set, 0, 0);
		int anchor = TestSets.anchor(set, 9, 0);
		IntArrayList heard = new IntArrayList();
		set.setListener(new TetherListener() {
			@Override
			public void markChanged(int id) {
				heard.add(id);
			}
		});
		assertEquals(Marks.NONE, set.mark(pole));
		assertTrue(set.setMark(pole, 1));
		assertTrue(set.setMark(anchor, Marks.COLORS));
		assertTrue(set.setMark(pole, 2));
		assertEquals(2, set.mark(pole));
		assertEquals(Marks.COLORS, set.mark(anchor));
		assertTrue(set.setMark(pole, Marks.NONE));
		assertEquals(Marks.NONE, set.mark(pole));
		assertEquals(IntList.of(pole, anchor, pole, pole), heard);
		assertEquals(9, set.distance(pole));
		assertEquals(1, set.linkCount());
	}

	/** So nothing is saved or sent. */
	@Test
	void whatChangesNothingIsNoChange() {
		TetherSet set = new TetherSet();
		int pole = TestSets.pole(set, 0, 0);
		set.setMark(pole, 4);
		var version = set.version();
		assertFalse(set.setMark(pole, 4));
		assertFalse(set.setMark(pole + 1, 4));
		assertEquals(version, set.version());
		set.setMark(pole, 5);
		assertTrue(version != set.version());
		assertThrows(IllegalArgumentException.class, () -> set.setMark(pole, -1));
		assertThrows(IllegalArgumentException.class, () -> set.setMark(pole, Marks.COLORS + 1));
	}

	/** Also when the set tidies up the gaps; and new poles that take the place of others start without a mark. */
	@Test
	void marksStayWithTheirPolesWhileOthersComeAndGo() {
		Random random = new Random(8);
		TetherSet set = TestSets.world(3000, 21);
		Map<Integer, Integer> expected = new HashMap<>();
		for (int id : TestSets.ids(set)) {
			int mark = random.nextInt(Marks.COLORS + 1);
			set.setMark(id, mark);
			expected.put(id, mark);
		}
		for (int id : TestSets.ids(set)) {
			if (random.nextInt(4) != 0) {
				set.remove(id);
				expected.remove(id);
			}
		}
		for (int i = 0; i < 200; i++) {
			expected.put(TestSets.pole(set, 100_000 + i * 5, 0), Marks.NONE);
		}
		assertMarks(expected, set);
		assertMarks(expected, new TetherSet(set.snapshot()));
	}

	private static void assertMarks(Map<Integer, Integer> expected, TetherSet set) {
		assertEquals(expected.size(), set.poleCount());
		expected.forEach((id, mark) -> assertEquals(mark, set.mark(id)));
	}
}
