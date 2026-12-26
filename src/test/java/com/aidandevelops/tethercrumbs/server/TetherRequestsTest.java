package com.aidandevelops.tethercrumbs.server;

import static com.aidandevelops.tethercrumbs.core.TestSets.ALEX;
import static com.aidandevelops.tethercrumbs.core.TestSets.CLEAR;
import static com.aidandevelops.tethercrumbs.core.TestSets.STEVE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.config.ServerRules.RemovePermission;
import com.aidandevelops.tethercrumbs.core.LinkChanges;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.network.Refusal;
import com.aidandevelops.tethercrumbs.network.TetherPayloads;

class TetherRequestsTest {
	private static final ServerRules ANYONE = rules(0, RemovePermission.ANYONE);
	private static final ServerRules PLACER = rules(0, RemovePermission.PLACER_AND_OPERATORS);

	private final TetherSet tethers = new TetherSet();

	private static ServerRules rules(int tethersPerPlayer, RemovePermission whoMayRemove) {
		return new ServerRules(16, true, tethersPerPlayer, whoMayRemove, true);
	}

	/** Poles in a row, ten blocks apart, so that each links to the one before. */
	private static TetherSet row(int poles) {
		TetherSet row = new TetherSet();
		for (int i = 0; i < poles; i++) {
			row.place(PolePosition.onFloor(i * 10, 0, 0), i == 0, TetherRules.DEFAULT, CLEAR);
		}
		return row;
	}

	/** Steve asks, so many blocks east of the middle of the pole. */
	private Refusal check(int pole, boolean operator, double east, double eyeY, ServerRules rules) {
		return TetherRequests.checkChange(tethers, pole, STEVE, operator, 0.5 + east, eyeY, 0.5, rules);
	}

	@Test
	void aPoleWithinReachCanBeChanged() {
		tethers.add(0, PolePosition.onFloor(0, 0, 0), false, ALEX, IntList.of());
		assertNull(check(0, false, 7.9, 1.0, ANYONE));
		assertEquals(Refusal.OUT_OF_REACH, check(0, false, 8.1, 1.0, ANYONE));
		// Above and below the pole, measured to its nearer end.
		assertNull(check(0, false, 0, 9.4, ANYONE));
		assertEquals(Refusal.OUT_OF_REACH, check(0, false, 0, 9.6, ANYONE));
		assertEquals(Refusal.OUT_OF_REACH, check(0, false, 0, -8.1, ANYONE));
		assertEquals(Refusal.OUT_OF_REACH, check(0, false, Double.NaN, 1.0, ANYONE));
		assertEquals(Refusal.GONE, check(1, false, 1.0, 1.0, ANYONE));
		assertEquals(Refusal.GONE, check(-1, true, 1.0, 1.0, ANYONE));
	}

	/** Measured to the nearest point of a pole, whichever way it points. */
	@Test
	void aPoleOnAWallOrACeilingWithinReachCanBeChanged() {
		// From x = 0 to x = -1.5.
		tethers.add(0, new PolePosition(0, 16, 0, Mount.WEST, 0), false, ALEX, IntList.of());
		assertNull(check(0, false, -9.9, 1.0, ANYONE));
		assertEquals(Refusal.OUT_OF_REACH, check(0, false, -10.1, 1.0, ANYONE));
		assertNull(check(0, false, 7.4, 1.0, ANYONE));
		assertEquals(Refusal.OUT_OF_REACH, check(0, false, 7.6, 1.0, ANYONE));
		// From 20 down to 18.5.
		tethers.add(1, new PolePosition(0, 320, 0, Mount.CEILING, 0), false, ALEX, IntList.of());
		assertNull(check(1, false, 0, 10.6, ANYONE));
		assertEquals(Refusal.OUT_OF_REACH, check(1, false, 0, 10.4, ANYONE));
	}

	@Test
	void aPoleCanBePlacedOnASurfaceWithinReach() {
		PolePosition wall = new PolePosition(5, 32, 0, Mount.WEST, 0);
		// Its base is at 5, 2, 0.5: the pole itself comes nearer, which does not count.
		assertNull(TetherRequests.checkPlace(wall, -2.9, 2, 0.5, position -> position == wall));
		assertEquals(Refusal.OUT_OF_REACH, TetherRequests.checkPlace(wall, -3.1, 2, 0.5, position -> true));
		assertEquals(Refusal.OUT_OF_REACH, TetherRequests.checkPlace(wall, Double.NaN, 2, 0.5, position -> true));
		assertEquals(Refusal.NO_SURFACE, TetherRequests.checkPlace(wall, 2, 2, 0.5, position -> false));
	}

	/** The blocks there may not even be loaded. */
	@Test
	void aSurfaceOutOfReachIsNotLookedFor() {
		assertEquals(Refusal.OUT_OF_REACH, TetherRequests.checkPlace(
				PolePosition.onFloor(Integer.MAX_VALUE, Integer.MIN_VALUE, 0), 0, 0, 0, position -> {
					throw new AssertionError();
				}));
	}

	@Test
	void mergedPolesKeepTheirMounts() {
		TetherSet own = new TetherSet();
		PolePosition wall = new PolePosition(5, 32, 0, Mount.EAST, 7);
		PolePosition ceiling = new PolePosition(9, 64, 0, Mount.CEILING, 0);
		own.place(wall, false, TetherRules.DEFAULT, CLEAR);
		own.place(ceiling, false, TetherRules.DEFAULT, CLEAR);
		assertEquals(2, TetherRequests.merge(tethers, own.snapshot(), ALEX, 0, ANYONE));
		assertEquals(wall, tethers.position(0));
		assertEquals(ceiling, tethers.position(1));
		assertEquals(1, tethers.linkCount());
		assertEquals(0, TetherRequests.merge(tethers, own.snapshot(), ALEX, 0, ANYONE));
	}

	@Test
	void mergedPolesBringTheirMarksAndThoseThereKeepTheirs() {
		TetherSet own = row(3);
		own.setMark(0, 5);
		own.setMark(1, 6);
		tethers.add(0, own.position(0), false, STEVE, IntList.of());
		tethers.setMark(0, 9);
		assertEquals(2, TetherRequests.merge(tethers, own.snapshot(), ALEX, 0, ANYONE));
		assertEquals(9, tethers.mark(0));
		assertEquals(6, tethers.mark(1));
		assertEquals(Marks.NONE, tethers.mark(2));
	}

	@Test
	void whoMayChangeAPoleIsUpToTheRules() {
		tethers.add(0, PolePosition.onFloor(0, 0, 0), false, ALEX, IntList.of());
		assertEquals(Refusal.NOT_YOURS, check(0, false, 1.0, 1.0, PLACER));
		assertNull(check(0, true, 1.0, 1.0, PLACER));
		assertNull(TetherRequests.checkChange(tethers, 0, ALEX, false, 0.5, 1.0, 0.5, PLACER));
	}

	/** As the game has it with blocks: only how far away it is counts. */
	@Test
	void aBlockCanBeBrokenByWhoeverReachesIt() {
		tethers.add(0, PolePosition.onFloor(0, 0, 0), PoleKinds.TETHER, false, ALEX, IntList.of(), LinkChanges.NONE);
		assertNull(TetherRequests.checkReach(tethers, 0, 8.4, 1.0, 0.5));
		assertEquals(Refusal.OUT_OF_REACH, TetherRequests.checkReach(tethers, 0, 8.6, 1.0, 0.5));
		assertEquals(Refusal.GONE, TetherRequests.checkReach(tethers, 1, 0.5, 1.0, 0.5));
		// Switching and marking it is up to the rules as for any other.
		assertEquals(Refusal.NOT_YOURS, check(0, false, 1.0, 1.0, PLACER));
	}

	@Test
	void uploadingNeedsFreePlacing() {
		assertNull(TetherRequests.checkUpload(TetherPayloads.MAX_UPLOADED_POLES, ANYONE));
		assertEquals(Refusal.UPLOAD_TOO_LARGE, TetherRequests.checkUpload(TetherPayloads.MAX_UPLOADED_POLES + 1, ANYONE));
		ServerRules crafted = new ServerRules(16, true, 0, RemovePermission.ANYONE, false);
		assertEquals(Refusal.NO_FREE_PLACING, TetherRequests.checkUpload(1, crafted));
	}

	@Test
	void mergedPolesAreOnlyDrawn() {
		TetherSet own = new TetherSet();
		own.place(PolePosition.onFloor(0, 0, 0), PoleKinds.TORCH_TETHER, false, null, TetherRules.DEFAULT, CLEAR);
		assertEquals(1, TetherRequests.merge(tethers, own.snapshot(), ALEX, 0, ANYONE));
		assertEquals(PoleKinds.DRAWN, tethers.kind(0));
	}

	/** They were allowed when poles only had to be a block apart. */
	@Test
	void ofTwoPolesInOneCellOneIsMergedAndTwiceAddsNothing() {
		TetherSet own = new TetherSet();
		own.add(0, PolePosition.onFloor(0, 0, 0), false, null, IntList.of());
		own.add(1, new PolePosition(0, 16, 0, Mount.CEILING, 0), false, null, IntList.of(0));
		own.add(2, PolePosition.onFloor(5, 0, 0), false, null, IntList.of(0));
		assertEquals(2, TetherRequests.merge(tethers, own.snapshot(), ALEX, 0, ANYONE));
		assertEquals(1, tethers.linkCount());
		assertEquals(0, TetherRequests.merge(tethers, own.snapshot(), ALEX, 0, ANYONE));
	}

	@Test
	void mergedPolesKeepTheirLinksAndGetAnOwner() {
		tethers.place(PolePosition.onFloor(500, 0, 0), PoleKinds.DRAWN, false, STEVE, TetherRules.DEFAULT, CLEAR);
		assertEquals(5, TetherRequests.merge(tethers, row(5).snapshot(), ALEX, 0, ANYONE));
		assertEquals(6, tethers.poleCount());
		assertEquals(4, tethers.linkCount());
		assertEquals(5, tethers.countOwnedBy(ALEX));
		assertTrue(tethers.isAnchor(1));
		assertEquals(40.0, tethers.distance(5));
	}

	@Test
	void mergingTwiceAddsNothing() {
		TetherRequests.merge(tethers, row(5).snapshot(), ALEX, 0, ANYONE);
		long version = tethers.version();
		assertEquals(0, TetherRequests.merge(tethers, row(5).snapshot(), STEVE, 0, ANYONE));
		assertEquals(version, tethers.version());
	}

	@Test
	void aPoleThatIsThereAlreadyIsLinkedTo() {
		tethers.place(PolePosition.onFloor(10, 0, 0), PoleKinds.DRAWN, true, STEVE, TetherRules.DEFAULT, CLEAR);
		assertEquals(2, TetherRequests.merge(tethers, row(3).snapshot(), ALEX, 0, ANYONE));
		assertEquals(2, tethers.linkCount());
		assertEquals(STEVE, tethers.owner(0));
		assertEquals(10.0, tethers.distance(2));
	}

	@Test
	void mergingStopsAtWhatThePlayerMayHave() {
		ServerRules ten = rules(10, RemovePermission.ANYONE);
		assertEquals(3, TetherRequests.merge(tethers, row(5).snapshot(), ALEX, 7, ten));
		assertEquals(3, tethers.poleCount());
	}

	@Test
	void linksBeyondTheRulesAreLeftOut() {
		TetherRules far = TetherRules.of(48);
		TetherSet wide = new TetherSet();
		wide.place(PolePosition.onFloor(0, 0, 0), true, far, CLEAR);
		wide.place(PolePosition.onFloor(40, 0, 0), false, far, CLEAR);
		assertEquals(1, wide.linkCount());
		assertEquals(2, TetherRequests.merge(tethers, wide.snapshot(), ALEX, 0, ANYONE));
		assertEquals(0, tethers.linkCount());

		TetherSet dense = new TetherSet();
		for (int i = 0; i < 9; i++) {
			dense.place(PolePosition.onFloor(1000 + i % 3 * 3, 0, i / 3 * 3), false, far, CLEAR);
		}
		TetherRequests.merge(tethers, dense.snapshot(), ALEX, 0, ANYONE);
		assertEquals(12, tethers.linkCount());
	}
}
