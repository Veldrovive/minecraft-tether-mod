package com.aidandevelops.tethercrumbs.core;

import static com.aidandevelops.tethercrumbs.core.TestSets.ALEX;
import static com.aidandevelops.tethercrumbs.core.TestSets.CLEAR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;

/** What poles that are blocks need of a set: their kind, and to be found by where their block is. */
class PoleKindsTest {
	private final TetherSet set = new TetherSet();

	private int place(PolePosition position, int kind) {
		return assertInstanceOf(Placement.Placed.class,
				set.place(position, kind, false, ALEX, TetherRules.DEFAULT, CLEAR)).id();
	}

	@Test
	void aPoleKeepsItsKindAndLinksLikeAnyOther() {
		int drawn = place(PolePosition.onFloor(0, 0, 0), PoleKinds.DRAWN);
		int tether = place(PolePosition.onFloor(8, 0, 0), PoleKinds.TETHER);
		int torch = place(PolePosition.onFloor(16, 0, 0), PoleKinds.TORCH_TETHER);
		TetherSet restored = new TetherSet(set.snapshot().ownedBy(ALEX));
		for (TetherSet each : new TetherSet[] {set, restored}) {
			assertEquals(PoleKinds.DRAWN, each.kind(drawn));
			assertEquals(PoleKinds.TETHER, each.kind(tether));
			assertEquals(PoleKinds.TORCH_TETHER, each.kind(torch));
			assertEquals(2, each.linkCount());
			// The limit for a player is for what costs nothing.
			assertEquals(1, each.countOwnedBy(ALEX));
		}
	}

	@Test
	void whatIsNoKindIsRefusedAndChangesNothing() {
		for (int kind : new int[] {-1, 3}) {
			assertThrows(IllegalArgumentException.class, () -> place(PolePosition.onFloor(0, 0, 0), kind));
		}
		assertEquals(0, set.poleCount());
		assertEquals(0, set.nextId());
	}

	/** With poles at any height and inset, as they were placed before there was a grid. */
	@Test
	void aPoleIsFoundByItsCell() {
		Random random = new Random(51);
		for (int i = 0; i < 6000; i++) {
			set.place(TestSets.anyPosition(random, 80), random.nextInt(3), false, null, TetherRules.DEFAULT, CLEAR);
		}
		IntList ids = TestSets.ids(set);
		ids.forEach((int id) -> {
			PolePosition pole = set.position(id);
			assertEquals(id, set.poleInCell(pole.cellX(), pole.cellY(), pole.cellZ()));
		});
		int empty = 0;
		for (int i = 0; i < 2000; i++) {
			int x = random.nextInt(-40, 40);
			int y = random.nextInt(-40, 40);
			int z = random.nextInt(-40, 40);
			int found = set.poleInCell(x, y, z);
			if (found == TetherSet.NO_POLE) {
				empty++;
				ids.forEach((int id) -> assertFalse(set.position(id).isInCell(x, y, z)));
			}
		}
		assertTrue(empty > 1000);
	}

	@Test
	void theBlocksInAChunkAreFoundAndNothingElse() {
		assertEquals(IntList.of(), set.blockPolesInChunk(0, 0));
		Random random = new Random(52);
		for (int i = 0; i < 6000; i++) {
			set.place(TestSets.anyPosition(random, 120), random.nextInt(3), false, null, TetherRules.DEFAULT, CLEAR);
		}
		for (int id = 0; id < set.nextId(); id += 3) {
			set.remove(id);
		}
		int blocks = 0;
		for (int chunkX = -5; chunkX <= 5; chunkX++) {
			for (int chunkZ = -5; chunkZ <= 5; chunkZ++) {
				IntArrayList expected = new IntArrayList();
				IntList ids = TestSets.ids(set);
				for (int i = 0; i < ids.size(); i++) {
					PolePosition pole = set.position(ids.getInt(i));
					if (set.kind(ids.getInt(i)) != PoleKinds.DRAWN && Math.floorDiv(pole.cellX(), 16) == chunkX
							&& Math.floorDiv(pole.cellZ(), 16) == chunkZ) {
						expected.add(ids.getInt(i));
					}
				}
				IntArrayList found = new IntArrayList(set.blockPolesInChunk(chunkX, chunkZ));
				expected.sort(null);
				found.sort(null);
				assertEquals(expected, found);
				blocks += found.size();
			}
		}
		assertTrue(blocks > 1000);
	}

	/** The wall is in the next chunk, and in the next cell of the set's own grid. */
	@Test
	void aPoleOnAWallCountsForTheChunkOfItsOwnBlock() {
		int east = place(PolePosition.inCell(32, 5, 0, Mount.EAST), PoleKinds.TETHER);
		int west = place(PolePosition.inCell(31, 5, 8, Mount.WEST), PoleKinds.TORCH_TETHER);
		assertEquals(IntList.of(east), set.blockPolesInChunk(2, 0));
		assertEquals(IntList.of(west), set.blockPolesInChunk(1, 0));
		set.remove(east);
		assertEquals(IntList.of(), set.blockPolesInChunk(2, 0));
	}
}
