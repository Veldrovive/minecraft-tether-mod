package com.aidandevelops.tethercrumbs.client;

import static com.aidandevelops.tethercrumbs.client.SpoolGauge.State.BLOCKED;
import static com.aidandevelops.tethercrumbs.client.SpoolGauge.State.CONNECTED;
import static com.aidandevelops.tethercrumbs.client.SpoolGauge.State.HIDDEN;
import static com.aidandevelops.tethercrumbs.client.SpoolGauge.State.SNAPPED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.client.SpoolGauge.Sign;
import com.aidandevelops.tethercrumbs.core.ConnectionProbe;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class SpoolGaugeTest {
	private static final double LINK_DISTANCE = 16;
	private static final ConnectionProbe NOTHING =
			new ConnectionProbe(ConnectionProbe.State.NONE, TetherSet.NO_POLE, Double.POSITIVE_INFINITY);

	private final SpoolGauge gauge = new SpoolGauge();

	private void connected(double distance, long now) {
		gauge.update(new ConnectionProbe(ConnectionProbe.State.CONNECTED, 1, distance), LINK_DISTANCE, true, now);
	}

	private void blocked(double distance, long now) {
		gauge.update(new ConnectionProbe(ConnectionProbe.State.BLOCKED, 1, distance), LINK_DISTANCE, true, now);
	}

	private void nothing(boolean lastPoleStands, long now) {
		gauge.update(NOTHING, LINK_DISTANCE, lastPoleStands, now);
	}

	private void aim(ConnectionProbe.State state, double distance) {
		gauge.aim(new ConnectionProbe(state, 1, distance), LINK_DISTANCE);
	}

	private void aimAtNothing() {
		gauge.aim(NOTHING, LINK_DISTANCE);
	}

	private void stopAiming() {
		gauge.aim(null, LINK_DISTANCE);
	}

	@Test
	void showsNothingUntilAPoleIsInRange() {
		assertEquals(HIDDEN, gauge.state(0));
		nothing(false, 0);
		assertEquals(HIDDEN, gauge.state(0));
	}

	@Test
	void threadIsTheLineLeft() {
		connected(0, 0);
		assertEquals(CONNECTED, gauge.state(0));
		assertEquals(1, gauge.lineLeft());
		connected(8, 0);
		assertEquals(0.5, gauge.lineLeft());
		connected(16, 0);
		assertEquals(0, gauge.lineLeft());
	}

	@Test
	void turnsRedAtTheLastQuarter() {
		connected(8, 0);
		assertFalse(gauge.isWarning());
		connected(11.9, 0);
		assertFalse(gauge.isWarning());
		connected(12, 0);
		assertTrue(gauge.isWarning());
		connected(16, 0);
		assertTrue(gauge.isWarning());
	}

	@Test
	void blockedKeepsTheThreadButRed() {
		blocked(4, 0);
		assertEquals(BLOCKED, gauge.state(0));
		assertEquals(0.75, gauge.lineLeft());
		assertTrue(gauge.isWarning());
	}

	@Test
	void snapsForTwoSecondsWhenConnectionIsLostByDistance() {
		connected(15.9, 1000);
		nothing(true, 1250);
		assertEquals(SNAPPED, gauge.state(1250));
		assertEquals(0, gauge.lineLeft());
		// Further checks do not make it last longer.
		nothing(false, 1500);
		nothing(false, 3000);
		assertEquals(SNAPPED, gauge.state(3249));
		assertEquals(HIDDEN, gauge.state(3250));
		nothing(false, 3500);
		assertEquals(HIDDEN, gauge.state(3500));
	}

	@Test
	void doesNotSnapWhenThePoleWasRemovedOrWasBlocked() {
		connected(5, 0);
		nothing(false, 1);
		assertEquals(HIDDEN, gauge.state(1));
		blocked(15, 2);
		nothing(true, 3);
		assertEquals(HIDDEN, gauge.state(3));
	}

	@Test
	void aNewConnectionEndsTheSnappedState() {
		connected(15, 0);
		nothing(true, 1);
		connected(15, 2);
		assertEquals(CONNECTED, gauge.state(2));
		nothing(true, 3);
		gauge.reset();
		assertEquals(HIDDEN, gauge.state(3));
	}

	@Test
	void showsThePlaceAimedAtInsteadOfTheFeet() {
		connected(4, 0);
		aim(ConnectionProbe.State.BLOCKED, 8);
		assertEquals(BLOCKED, gauge.state(0));
		assertEquals(0.5, gauge.lineLeft());
		assertTrue(gauge.isWarning());
		aim(ConnectionProbe.State.CONNECTED, 12);
		assertEquals(CONNECTED, gauge.state(0));
		assertEquals(0.25, gauge.lineLeft());
		assertTrue(gauge.isWarning());

		blocked(15, 1);
		aim(ConnectionProbe.State.CONNECTED, 2);
		assertEquals(CONNECTED, gauge.state(1));
		assertEquals(0.875, gauge.lineLeft());
		assertFalse(gauge.isWarning());

		gauge.reset();
		aim(ConnectionProbe.State.CONNECTED, 8);
		assertEquals(CONNECTED, gauge.state(1), "also where nothing is in range of the feet");
	}

	@Test
	void aPlaceNoLineReachesIsAnEmptySpoolOnlyWhereThereIsASpool() {
		aimAtNothing();
		assertEquals(HIDDEN, gauge.state(0));
		connected(4, 0);
		assertEquals(SNAPPED, gauge.state(0));
		assertEquals(SNAPPED, gauge.state(1_000_000), "for as long as it is aimed at");
		assertEquals(0, gauge.lineLeft());
		assertTrue(gauge.isWarning());
		blocked(4, 0);
		assertEquals(SNAPPED, gauge.state(0));
	}

	@Test
	void aimingLeavesTheFeetAsTheyWere() {
		connected(4, 0);
		aimAtNothing();
		stopAiming();
		assertEquals(CONNECTED, gauge.state(0));
		assertEquals(0.75, gauge.lineLeft());
		assertFalse(gauge.isWarning());

		// The line to a place aimed at does not snap.
		nothing(false, 1);
		aim(ConnectionProbe.State.CONNECTED, 4);
		aimAtNothing();
		assertEquals(HIDDEN, gauge.state(1));
		stopAiming();
		assertEquals(HIDDEN, gauge.state(1));
	}

	@Test
	void theLineToTheFeetSnapsWhileAimingAndNoLongerThanElse() {
		connected(15, 0);
		aim(ConnectionProbe.State.CONNECTED, 14);
		nothing(true, 1000);
		assertEquals(CONNECTED, gauge.state(1000));
		aimAtNothing();
		assertEquals(SNAPPED, gauge.state(2999));
		assertEquals(HIDDEN, gauge.state(3000));
		stopAiming();
		assertEquals(SNAPPED, gauge.state(2999));
		assertEquals(HIDDEN, gauge.state(3000));
	}

	@Test
	void resetForgetsTheAim() {
		aim(ConnectionProbe.State.CONNECTED, 4);
		gauge.reset();
		assertEquals(HIDDEN, gauge.state(0));
		assertFalse(gauge.hasLine(true));
	}

	@Test
	void hasALineWhenConnectedOrBlockedWhereThePoleWouldStand() {
		assertFalse(gauge.hasLine(true));
		connected(4, 0);
		assertTrue(gauge.hasLine(true));
		aimAtNothing();
		assertFalse(gauge.hasLine(true));
		stopAiming();
		blocked(4, 0);
		assertTrue(gauge.hasLine(true));
		connected(15, 0);
		nothing(true, 1);
		assertEquals(SNAPPED, gauge.state(1));
		assertFalse(gauge.hasLine(true));
		aim(ConnectionProbe.State.BLOCKED, 4);
		assertTrue(gauge.hasLine(true));
		aim(ConnectionProbe.State.CONNECTED, 4);
		assertTrue(gauge.hasLine(true));
	}

	/** With a tether in one hand the spool shows the block looked at, but a pickaxe in the other places at the feet. */
	@Test
	void theLineToTheFeetCanBeAskedForWhileAiming() {
		connected(4, 0);
		aimAtNothing();
		assertTrue(gauge.hasLine(false));
		nothing(false, 1);
		aim(ConnectionProbe.State.CONNECTED, 4);
		assertFalse(gauge.hasLine(false));
	}

	@Test
	void anIdleSpoolShowsWhatThereIsForTheFeet() {
		assertFalse(gauge.isIdle());
		connected(4, 0);
		gauge.setIdle(true);
		assertTrue(gauge.isIdle());
		assertEquals(CONNECTED, gauge.state(0));
		assertEquals(0.75, gauge.lineLeft());
		gauge.reset();
		assertFalse(gauge.isIdle());
	}

	@Test
	void theSignOfAPlacedPoleGoesAfterAMoment() {
		assertEquals(Sign.NONE, gauge.sign(0));
		gauge.placed(true, false, 1000);
		assertEquals(Sign.LINKED, gauge.sign(1000));
		assertFalse(gauge.signIsAnchor());
		assertEquals(Sign.LINKED, gauge.sign(1000 + SpoolGauge.SIGN_MILLIS - 1));
		assertEquals(Sign.NONE, gauge.sign(1000 + SpoolGauge.SIGN_MILLIS));
	}

	@Test
	void theNextPoleReplacesTheSign() {
		gauge.placed(true, false, 1000);
		gauge.placed(false, true, 2000);
		assertEquals(Sign.ALONE, gauge.sign(2000));
		assertTrue(gauge.signIsAnchor());
		assertEquals(Sign.ALONE, gauge.sign(1999 + SpoolGauge.SIGN_MILLIS));
		assertEquals(Sign.NONE, gauge.sign(2000 + SpoolGauge.SIGN_MILLIS));
	}

	@Test
	void resetTakesTheSignAway() {
		gauge.placed(true, true, 1000);
		gauge.reset();
		assertEquals(Sign.NONE, gauge.sign(1000));
	}
}
