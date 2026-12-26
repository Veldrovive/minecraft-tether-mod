package com.aidandevelops.tethercrumbs.server;

import java.util.ArrayList;
import java.util.List;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherListener;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/** Links that went and links that came, with what there is to know of their poles, because some of these may be gone. */
public record LineChanges(List<Line> removed, List<Line> added) {
	/**
	 * A link between two poles.
	 *
	 * @param fromKind one of the {@link PoleKinds}, as {@code toKind}
	 */
	public record Line(PolePosition from, int fromKind, PolePosition to, int toKind) {
		private static Line of(TetherSet tethers, int lowerId, int higherId) {
			return new Line(tethers.position(lowerId), tethers.kind(lowerId), tethers.position(higherId),
					tethers.kind(higherId));
		}
	}

	public boolean isEmpty() {
		return removed.isEmpty() && added.isEmpty();
	}

	/** For when a whole set is taken away. */
	static LineChanges allRemoved(TetherSet tethers) {
		List<Line> removed = new ArrayList<>();
		tethers.forEachCell(cell -> tethers.forEachLinkIn(cell,
				(lowerId, higherId) -> removed.add(Line.of(tethers, lowerId, higherId))));
		return new LineChanges(removed, List.of());
	}

	/** Collects what becomes of the links of a set until it is told to stop. The set must have no other listener. */
	static final class Recorder implements TetherListener {
		private final TetherSet tethers;
		private final List<Line> removed = new ArrayList<>();
		private final List<Line> added = new ArrayList<>();

		Recorder(TetherSet tethers) {
			this.tethers = tethers;
			tethers.setListener(this);
		}

		@Override
		public void linkRemoved(int lowerId, int higherId) {
			removed.add(Line.of(tethers, lowerId, higherId));
		}

		@Override
		public void linkAdded(int lowerId, int higherId) {
			added.add(Line.of(tethers, lowerId, higherId));
		}

		LineChanges stop() {
			tethers.setListener(new TetherListener() { });
			return new LineChanges(removed, added);
		}
	}
}
