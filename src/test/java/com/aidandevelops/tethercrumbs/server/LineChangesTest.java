package com.aidandevelops.tethercrumbs.server;

import static com.aidandevelops.tethercrumbs.core.TestSets.CLEAR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.server.LineChanges.Line;

class LineChangesTest {
	private static final PolePosition LEFT = PolePosition.onFloor(0, 0, 0);
	private static final PolePosition MIDDLE = PolePosition.onFloor(6, 0, 0);
	private static final PolePosition RIGHT = PolePosition.onFloor(12, 0, 0);

	private final TetherSet tethers = new TetherSet();

	private void place(PolePosition position, int kind) {
		tethers.place(position, kind, false, null, TetherRules.DEFAULT, CLEAR);
	}

	private void placeEnds() {
		place(LEFT, PoleKinds.TORCH_TETHER);
		place(RIGHT, PoleKinds.TETHER);
	}

	private static Line line(PolePosition from, int fromKind, PolePosition to, int toKind) {
		return new Line(from, fromKind, to, toKind);
	}

	@Test
	void aPoleBetweenTwoBringsItsLinesAndTakesTheirs() {
		placeEnds();
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		place(MIDDLE, PoleKinds.TORCH_TETHER);
		LineChanges lines = recorder.stop();
		assertEquals(List.of(line(LEFT, 2, RIGHT, 1)), lines.removed());
		assertEquals(2, lines.added().size());
		assertTrue(lines.added().containsAll(List.of(line(LEFT, 2, MIDDLE, 2), line(RIGHT, 1, MIDDLE, 2))));
	}

	/** The pole itself can no longer be asked for. */
	@Test
	void thePolesOfALineAreKnownWhenTheyAreGone() {
		placeEnds();
		place(MIDDLE, PoleKinds.TORCH_TETHER);
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		tethers.remove(2, TetherRules.DEFAULT, CLEAR);
		LineChanges lines = recorder.stop();
		assertEquals(2, lines.removed().size());
		assertTrue(lines.removed().containsAll(List.of(line(LEFT, 2, MIDDLE, 2), line(RIGHT, 1, MIDDLE, 2))));
		assertEquals(List.of(line(LEFT, 2, RIGHT, 1)), lines.added());
	}

	@Test
	void clearingRemovesEveryLineOnce() {
		placeEnds();
		List<Line> all = LineChanges.allRemoved(tethers).removed();
		LineChanges.Recorder recorder = new LineChanges.Recorder(tethers);
		tethers.clear(0, 0, 0, 50, TetherRules.DEFAULT, CLEAR);
		assertEquals(List.of(line(LEFT, 2, RIGHT, 1)), all);
		assertEquals(all, recorder.stop().removed());
	}

	@Test
	void nothingIsRecordedAfterwards() {
		LineChanges lines = new LineChanges.Recorder(tethers).stop();
		placeEnds();
		assertTrue(lines.isEmpty());
	}
}
