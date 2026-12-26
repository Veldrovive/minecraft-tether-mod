package com.aidandevelops.tethercrumbs.crafted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.server.LineChanges;
import com.aidandevelops.tethercrumbs.server.LineChanges.Line;

class LineLightsTest {
	private static final int TORCH = PoleKinds.TORCH_TETHER;

	/** Air everywhere but where it is filled or not loaded, and with a count of what was changed. */
	private static final class World implements LightCells {
		final Set<BlockPos> filled = new HashSet<>();
		final Set<BlockPos> lights = new HashSet<>();
		int loadedBelowX = Integer.MAX_VALUE;
		int changes;

		@Override
		public boolean isLight(BlockPos cell) {
			return cell.getX() < loadedBelowX && lights.contains(cell);
		}

		@Override
		public boolean hasRoom(BlockPos cell) {
			return cell.getX() < loadedBelowX && !filled.contains(cell);
		}

		@Override
		public void set(BlockPos cell, boolean light) {
			assertTrue(hasRoom(cell));
			assertTrue(light ? lights.add(cell) : lights.remove(cell), "nothing to change at " + cell);
			changes++;
		}
	}

	private final World world = new World();

	private static PolePosition at(int x, int z) {
		return PolePosition.onFloor(x, 0, z);
	}

	private static Line line(PolePosition from, PolePosition to) {
		return new Line(from, TORCH, to, TORCH);
	}

	private static BlockPos cell(int x, int y, int z) {
		return new BlockPos(x, y, z);
	}

	private void change(List<Line> removed, List<Line> added, List<Line> standing) {
		LineLights.change(new LineChanges(removed, added), lines -> standing, world);
	}

	// Points

	private static List<Vec3> pointsAlong(double length) {
		// A pole's height goes by sixteenths, so lengths that are not whole are only possible upward.
		return LineLights.points(at(0, 0), PolePosition.onFloor(0, (int) Math.round(length * 16), 0));
	}

	@Test
	void aLineHasAPointForEverySixBlocks() {
		assertEquals(0, pointsAlong(5.9).size());
		assertEquals(1, pointsAlong(6).size());
		assertEquals(1, pointsAlong(11.9).size());
		assertEquals(2, pointsAlong(12).size());
		assertEquals(2, pointsAlong(16).size());
		assertEquals(8, pointsAlong(48).size());
	}

	@Test
	void pointsAreAtEqualDistancesAndTheSameFromBothEnds() {
		for (PolePosition to : List.of(at(6, 0), at(12, 0), at(16, 0), at(48, 0), at(11, -9), PolePosition.onFloor(-13, 75, 30))) {
			PolePosition from = at(0, 0);
			List<Vec3> points = LineLights.points(from, to);
			assertEquals(points.reversed(), LineLights.points(to, from));
			Vec3 before = new Vec3(from.headX(), from.headY(), from.headZ());
			Vec3 end = new Vec3(to.headX(), to.headY(), to.headZ());
			double step = before.distanceTo(end) / (points.size() + 1);
			List<Vec3> all = new ArrayList<>(points);
			all.add(end);
			for (Vec3 point : all) {
				assertEquals(step, before.distanceTo(point), 1e-9);
				before = point;
			}
		}
	}

	// Cells

	@Test
	void onlyALineBetweenTwoTorchesIsLit() {
		change(List.of(), List.of(new Line(at(0, 0), TORCH, at(12, 0), PoleKinds.TETHER),
				new Line(at(0, 5), PoleKinds.DRAWN, at(12, 5), TORCH)), List.of());
		assertEquals(Set.of(), world.lights);
		change(List.of(), List.of(line(at(0, 0), at(12, 0))), List.of());
		assertEquals(Set.of(cell(4, 0, 0), cell(8, 0, 0)), world.lights);
	}

	@Test
	void aLightGoesOneCellUpIfItsOwnIsTakenAndElseNowhere() {
		world.filled.add(cell(4, 0, 0));
		world.filled.add(cell(8, 0, 0));
		world.filled.add(cell(8, 1, 0));
		Line line = line(at(0, 0), at(12, 0));
		change(List.of(), List.of(line), List.of());
		assertEquals(Set.of(cell(4, 1, 0)), world.lights);
		// The grass in the way is gone since, which changes nothing about finding the light again.
		world.filled.clear();
		change(List.of(line), List.of(), List.of());
		assertEquals(Set.of(), world.lights);
	}

	@Test
	void whatIsNotLoadedIsLeftAlone() {
		world.loadedBelowX = 6;
		Line line = line(at(0, 0), at(12, 0));
		change(List.of(), List.of(line), List.of());
		assertEquals(Set.of(cell(4, 0, 0)), world.lights);
		world.lights.add(cell(8, 0, 0));
		change(List.of(line), List.of(), List.of());
		assertEquals(Set.of(cell(8, 0, 0)), world.lights);
	}

	// Changes

	@Test
	void aCellThatAnotherLineWantsStays() {
		// They cross in the middle.
		Line crossing = line(at(0, 0), at(12, 12));
		Line across = line(at(0, 12), at(12, 0));
		change(List.of(), List.of(crossing, across), List.of());
		Set<BlockPos> both = Set.copyOf(world.lights);
		change(List.of(across), List.of(), List.of(crossing));
		World alone = new World();
		LineLights.change(new LineChanges(List.of(), List.of(crossing)), lines -> List.of(), alone);
		assertEquals(alone.lights, world.lights);
		assertTrue(both.size() > alone.lights.size());
	}

	@Test
	void aCellThatIsWantedBeforeAndAfterIsNotTouched() {
		change(List.of(), List.of(line(at(0, 0), at(12, 0))), List.of());
		world.changes = 0;
		// A pole now stands between, with a line of the same length to one side.
		List<Line> added = List.of(line(at(0, 0), at(12, 0)), line(at(12, 0), at(24, 0)));
		change(List.of(line(at(0, 0), at(12, 0))), added, added);
		assertEquals(Set.of(cell(4, 0, 0), cell(8, 0, 0), cell(16, 0, 0), cell(20, 0, 0)), world.lights);
		assertEquals(2, world.changes);
	}

	@Test
	void aLoadedChunkIsPutRight() {
		world.lights.addAll(Set.of(cell(4, 0, 0), cell(9, 9, 9)));
		LineLights.correct(List.of(line(at(0, 0), at(12, 0))), List.copyOf(world.lights), world);
		assertEquals(Set.of(cell(4, 0, 0), cell(8, 0, 0)), world.lights);
		assertEquals(2, world.changes);
	}

	// Lines of a set

	private static TetherSet torchesAt(int... x) {
		TetherSet set = new TetherSet();
		for (int each : x) {
			set.place(at(each, 0), TORCH, false, null, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true);
		}
		return set;
	}

	@Test
	void theLinesAroundAreFoundOnceEach() {
		TetherSet set = torchesAt(0, 12, 24, 200, 212);
		assertEquals(Set.of(line(at(0, 0), at(12, 0)), line(at(12, 0), at(24, 0))),
				Set.copyOf(LitLines.near(set, List.of(line(at(0, 0), at(12, 0))), 16)));
		assertEquals(2, LitLines.near(set, List.of(line(at(0, 0), at(12, 0))), 16).size());
		// Chunk 13 begins at 208.
		assertEquals(List.of(line(at(200, 0), at(212, 0))), List.copyOf(LitLines.nearChunk(set, 13, 0, 16)));
		assertEquals(0, LitLines.nearChunk(set, 6, 0, 16).size());
	}

	@Test
	void linesThatAreNotLitAreNotFound() {
		TetherSet set = torchesAt(0, 24);
		set.place(at(12, 0), PoleKinds.TETHER, false, null, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true);
		assertEquals(2, set.linkCount());
		assertEquals(0, LitLines.nearChunk(set, 0, 0, 16).size());
	}
}
