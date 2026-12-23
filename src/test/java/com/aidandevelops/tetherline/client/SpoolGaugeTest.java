package com.aidandevelops.tetherline.client;

import static com.aidandevelops.tetherline.client.SpoolGauge.State.BLOCKED;
import static com.aidandevelops.tetherline.client.SpoolGauge.State.CONNECTED;
import static com.aidandevelops.tetherline.client.SpoolGauge.State.HIDDEN;
import static com.aidandevelops.tetherline.client.SpoolGauge.State.SNAPPED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.core.ConnectionProbe;
import com.aidandevelops.tetherline.core.TetherSet;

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
}
