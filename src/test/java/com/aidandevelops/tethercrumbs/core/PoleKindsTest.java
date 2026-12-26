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
		TetherSet restored = new TetherSet(set.snapshot());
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
				ids.forEach((int id) -> assertFalse(isInCell(set.position(id), x, y, z)));
			}
		}
		assertTrue(empty > 1000);
	}

	private static boolean isInCell(PolePosition pole, int x, int y, int z) {
		return pole.cellX() == x && pole.cellY() == y && pole.cellZ() == z;
	}

	@Test
	void theBlocksInAChunkAreFoundAndNothingElse() {
		assertEquals(IntList.of(), set.blockPolesInChunk(0, 0, 0));
		Random random = new Random(52);
		for (int i = 0; i < 6000; i++) {
			set.place(TestSets.anyPosition(random, 120), random.nextInt(3), false, null, TetherRules.DEFAULT, CLEAR);
		}
		for (int id = 0; id < set.nextId(); id += 3) {
			set.remove(id);
		}
		for (int around : new int[] {0, 1, 17}) {
			assertTrue(countBlocksInChunks(around) > 1000);
		}
	}

	private int countBlocksInChunks(int around) {
		int blocks = 0;
		for (int chunkX = -5; chunkX <= 5; chunkX++) {
			for (int chunkZ = -5; chunkZ <= 5; chunkZ++) {
				IntArrayList expected = new IntArrayList();
				IntList ids = TestSets.ids(set);
				for (int i = 0; i < ids.size(); i++) {
					PolePosition pole = set.position(ids.getInt(i));
					if (set.kind(ids.getInt(i)) != PoleKinds.DRAWN && isNear(pole.cellX(), chunkX, around)
							&& isNear(pole.cellZ(), chunkZ, around)) {
						expected.add(ids.getInt(i));
					}
				}
				IntArrayList found = new IntArrayList(set.blockPolesInChunk(chunkX, chunkZ, around));
				expected.sort(null);
				found.sort(null);
				assertEquals(expected, found);
				blocks += found.size();
			}
		}
		return blocks;
	}

	private static boolean isNear(int block, int chunk, int around) {
		return block >= chunk * 16 - around && block < chunk * 16 + 16 + around;
	}

	/** As the server does when the block of a pole is there, which decides that the pole is too. */
	private int stand(PolePosition position, int kind) {
		for (int pole = set.poleGivingWay(position, TetherRules.DEFAULT); pole != TetherSet.NO_POLE;
				pole = set.poleGivingWay(position, TetherRules.DEFAULT)) {
			set.remove(pole, TetherRules.DEFAULT, CLEAR);
		}
		return set.placeAnyway(position, kind, false, ALEX, TetherRules.DEFAULT, CLEAR).id();
	}

	/** One in the same cell on another mount, and one in the cell under it, whose base is in the same place. */
	@Test
	void drawnPolesGiveWayToABlock() {
		int sameCell = place(new PolePosition(0, 0, 0, Mount.CEILING), PoleKinds.DRAWN);
		int under = place(new PolePosition(0, -1, 0, Mount.CEILING), PoleKinds.DRAWN);
		int away = place(new PolePosition(1, 0, 0, Mount.FLOOR), PoleKinds.DRAWN);
		int block = stand(new PolePosition(0, 0, 0, Mount.FLOOR), PoleKinds.TETHER);
		assertFalse(set.contains(sameCell));
		assertFalse(set.contains(under));
		assertTrue(set.contains(away));
		assertTrue(set.areLinked(block, away));
		assertEquals(block, set.poleInCell(0, 0, 0));
	}

	/** With rules that ask for more than there is between cells: two blocks that stand cannot be too close. */
	@Test
	void blocksStandAsCloseAsTheyAre() {
		TetherRules wide = new TetherRules(16, 1.5, 8);
		PolePosition beside = new PolePosition(1, 0, 0, Mount.FLOOR);
		int first = stand(new PolePosition(0, 0, 0, Mount.FLOOR), PoleKinds.TETHER);
		assertEquals(first, set.poleInTheWay(beside, wide));
		assertEquals(TetherSet.NO_POLE, set.poleGivingWay(beside, wide));
		int second = stand(beside, PoleKinds.TORCH_TETHER);
		assertEquals(2, set.poleCount());
		assertTrue(set.areLinked(first, second));
	}

	/** What was in the cell must be gone, though nothing told of it. */
	@Test
	void aBlockTakesThePlaceOfOneInItsCell() {
		int before = stand(new PolePosition(0, 0, 0, Mount.FLOOR), PoleKinds.TETHER);
		int after = stand(new PolePosition(0, 0, 0, Mount.EAST), PoleKinds.TORCH_TETHER);
		assertFalse(set.contains(before));
		assertEquals(PoleKinds.TORCH_TETHER, set.kind(after));
		assertEquals(1, set.poleCount());
	}

	/** The wall is in the next chunk, and in the next cell of the set's own grid. */
	@Test
	void aPoleOnAWallCountsForTheChunkOfItsOwnBlock() {
		int east = place(new PolePosition(32, 5, 0, Mount.EAST), PoleKinds.TETHER);
		int west = place(new PolePosition(31, 5, 8, Mount.WEST), PoleKinds.TORCH_TETHER);
		assertEquals(IntList.of(east), set.blockPolesInChunk(2, 0, 0));
		assertEquals(IntList.of(west), set.blockPolesInChunk(1, 0, 0));
		set.remove(east);
		assertEquals(IntList.of(), set.blockPolesInChunk(2, 0, 0));
	}
}
