package com.aidandevelops.tetherline.server;

import static com.aidandevelops.tetherline.core.TestSets.ALEX;
import static com.aidandevelops.tetherline.core.TestSets.CLEAR;
import static com.aidandevelops.tetherline.core.TestSets.STEVE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.config.ServerRules;
import com.aidandevelops.tetherline.config.ServerRules.RemovePermission;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.network.Refusal;

class TetherRequestsTest {
	private static final ServerRules ANYONE = rules(0, RemovePermission.ANYONE);
	private static final ServerRules PLACER = rules(0, RemovePermission.PLACER_AND_OPERATORS);

	private final TetherSet tethers = new TetherSet();

	private static ServerRules rules(int tethersPerPlayer, RemovePermission whoMayRemove) {
		return new ServerRules(16, 4, true, tethersPerPlayer, whoMayRemove);
	}

	/** Poles in a row, ten blocks apart, so that each links to the one before. */
	private static TetherSet row(int poles) {
		TetherSet row = new TetherSet();
		for (int i = 0; i < poles; i++) {
			row.place(i * 10, 0, 0, i == 0, TetherRules.DEFAULT, CLEAR);
		}
		return row;
	}

	/** Steve asks, so many blocks east of the middle of the pole. */
	private Refusal check(int pole, boolean operator, double east, double eyeY, ServerRules rules) {
		return TetherRequests.checkChange(tethers, pole, STEVE, operator, 0.5 + east, eyeY, 0.5, rules);
	}

	@Test
	void aPoleWithinReachCanBeChanged() {
		tethers.add(0, 0, 0, 0, false, ALEX, IntList.of());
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

	@Test
	void whoMayChangeAPoleIsUpToTheRules() {
		tethers.add(0, 0, 0, 0, false, ALEX, IntList.of());
		assertEquals(Refusal.NOT_YOURS, check(0, false, 1.0, 1.0, PLACER));
		assertNull(check(0, true, 1.0, 1.0, PLACER));
		assertNull(TetherRequests.checkChange(tethers, 0, ALEX, false, 0.5, 1.0, 0.5, PLACER));
	}

	@Test
	void mergedPolesKeepTheirLinksAndGetAnOwner() {
		tethers.place(500, 0, 0, false, STEVE, TetherRules.DEFAULT, CLEAR);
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
		tethers.place(10, 0, 0, true, STEVE, TetherRules.DEFAULT, CLEAR);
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
		TetherRules far = TetherRules.of(48, 8);
		TetherSet wide = new TetherSet();
		wide.place(0, 0, 0, true, far, CLEAR);
		wide.place(40, 0, 0, false, far, CLEAR);
		assertEquals(1, wide.linkCount());
		assertEquals(2, TetherRequests.merge(tethers, wide.snapshot(), ALEX, 0, ANYONE));
		assertEquals(0, tethers.linkCount());

		TetherSet dense = new TetherSet();
		for (int i = 0; i < 9; i++) {
			dense.place(1000 + i % 3 * 3, 0, i / 3 * 3, false, far, CLEAR);
		}
		TetherRequests.merge(tethers, dense.snapshot(), ALEX, 0, ANYONE);
		// The first poles have fewer than four before them to link to, the other five have four.
		assertEquals(0 + 1 + 2 + 3 + 5 * 4, tethers.linkCount());
	}
}
