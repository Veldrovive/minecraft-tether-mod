package com.aidandevelops.tethercrumbs.crafted;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.server.LineChanges;
import com.aidandevelops.tethercrumbs.server.LineChanges.Line;

/**
 * Where lines between two torch tethers give light. It follows from the two heads and what is in the cells alone, so nothing
 * about it is kept.
 */
final class LineLights {
	/** The most blocks between two lights of a line, and between one and a pole; torches light the poles. */
	private static final double SPACING = 6.0;

	private LineLights() {
	}

	static boolean isLit(Line line) {
		return line.fromKind() == PoleKinds.TORCH_TETHER && line.toKind() == PoleKinds.TORCH_TETHER;
	}

	/** Points at equal distances on the straight line between two heads, the same whichever comes first. */
	static List<Vec3> points(PolePosition from, PolePosition to) {
		Vec3 start = head(from);
		Vec3 end = head(to);
		Vec3 way = end.subtract(start);
		Vec3 middle = start.add(end).scale(0.5);
		int count = (int) (way.length() / SPACING);
		List<Vec3> points = new ArrayList<>(count);
		for (int i = 1; i <= count; i++) {
			// From the middle, where rounding is the same from both ends.
			points.add(middle.add(way.scale((2 * i - count - 1) / (2.0 * (count + 1)))));
		}
		return points;
	}

	private static Vec3 head(PolePosition pole) {
		return new Vec3(pole.headX(), pole.headY(), pole.headZ());
	}

	/** The cell that gets the light of a point: its own if there is room, else the one above, else null. */
	private static @Nullable BlockPos cell(Vec3 point, LightCells cells) {
		BlockPos own = BlockPos.containing(point);
		if (cells.hasRoom(own)) {
			return own;
		}
		return cells.hasRoom(own.above()) ? own.above() : null;
	}

	private static Set<BlockPos> wanted(Iterable<Line> lines, LightCells cells) {
		Set<BlockPos> wanted = new LinkedHashSet<>();
		for (Line line : lines) {
			if (isLit(line)) {
				for (Vec3 point : points(line.from(), line.to())) {
					BlockPos cell = cell(point, cells);
					if (cell != null) {
						wanted.add(cell);
					}
				}
			}
		}
		return wanted;
	}

	/**
	 * After lines went and came.
	 *
	 * @param around finds the lines that stand now and may want a cell that one of the given lines had
	 */
	static void change(LineChanges changes, Function<List<Line>, Collection<Line>> around, LightCells cells) {
		Set<BlockPos> light = wanted(changes.added(), cells);
		List<Line> removed = changes.removed().stream().filter(LineLights::isLit).toList();
		if (!removed.isEmpty()) {
			Set<BlockPos> keep = wanted(around.apply(removed), cells);
			keep.addAll(light);
			Set<BlockPos> had = new LinkedHashSet<>();
			for (Line line : removed) {
				for (Vec3 point : points(line.from(), line.to())) {
					BlockPos own = BlockPos.containing(point);
					had.add(own);
					had.add(own.above());
				}
			}
			clear(had, keep, cells);
		}
		light(light, cells);
	}

	/**
	 * Puts right what may have changed unseen.
	 *
	 * @param lines all that may want one of the cells
	 * @param there the lights in the cells
	 */
	static void correct(Collection<Line> lines, Collection<BlockPos> there, LightCells cells) {
		Set<BlockPos> wanted = wanted(lines, cells);
		clear(there, wanted, cells);
		light(wanted, cells);
	}

	private static void clear(Collection<BlockPos> had, Set<BlockPos> keep, LightCells cells) {
		for (BlockPos cell : had) {
			if (!keep.contains(cell) && cells.isLight(cell)) {
				cells.set(cell, false);
			}
		}
	}

	private static void light(Set<BlockPos> wanted, LightCells cells) {
		for (BlockPos cell : wanted) {
			if (!cells.isLight(cell)) {
				cells.set(cell, true);
			}
		}
	}
}
