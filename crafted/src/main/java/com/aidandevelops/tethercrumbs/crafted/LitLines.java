package com.aidandevelops.tethercrumbs.crafted;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.server.LineChanges.Line;

/** Finds the lines of a set that give light: those between two torch tethers. */
final class LitLines {
	/**
	 * How much farther apart than the link distance the bases of two poles can be whose lines want the same cell, in blocks. A
	 * light is at most half its line from the nearer head; two points for one cell are less than 2.5 apart, because one can be
	 * in the cell below; and a head is 0.735 from its base.
	 */
	static final int SLACK = 5;

	private LitLines() {
	}

	/** Those that may want a cell that one of the given lines had. */
	static Collection<Line> near(TetherSet tethers, List<Line> lines, int linkDistance) {
		IntSet poles = new IntOpenHashSet();
		for (Line line : lines) {
			for (PolePosition end : List.of(line.from(), line.to())) {
				poles.addAll(tethers.nearestPoles(end.baseX(), end.baseY(), end.baseZ(), linkDistance + SLACK,
						Integer.MAX_VALUE));
			}
		}
		return of(tethers, poles);
	}

	/** Those that may want a cell in a chunk. */
	static Collection<Line> nearChunk(TetherSet tethers, int chunkX, int chunkZ, int linkDistance) {
		IntList poles = tethers.blockPolesInChunk(chunkX, chunkZ, linkDistance + SLACK);
		return of(tethers, poles);
	}

	/** Those with an end among some poles, each once. */
	private static Collection<Line> of(TetherSet tethers, Collection<Integer> poles) {
		Set<Line> lines = new LinkedHashSet<>();
		for (int pole : poles) {
			if (tethers.kind(pole) == PoleKinds.TORCH_TETHER) {
				tethers.forEachNeighbour(pole, other -> {
					if (tethers.kind(other) == PoleKinds.TORCH_TETHER) {
						int lower = Math.min(pole, other);
						int higher = Math.max(pole, other);
						lines.add(new Line(tethers.position(lower), tethers.kind(lower), tethers.position(higher),
								tethers.kind(higher)));
					}
				});
			}
		}
		return lines;
	}
}
