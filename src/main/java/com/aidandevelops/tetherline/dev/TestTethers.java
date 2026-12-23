package com.aidandevelops.tetherline.dev;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.level.Level;

import com.aidandevelops.tetherline.render.CellContents;
import com.aidandevelops.tetherline.render.Link;
import com.aidandevelops.tetherline.render.Pole;
import com.aidandevelops.tetherline.render.TetherRenderer;

/** Hard-coded poles and links for the self-tests, sorted into the renderer's cells. */
final class TestTethers {
	/** Bends of the look test's chain: step length and heading relative to the view, in degrees. */
	private static final double[][] CHAIN_STEPS = {
			{9, 50}, {10, 35}, {8, -30}, {12, -55}, {10, -20}, {13, 40}, {11, 60}, {14, 10}, {9, -50}, {12, -60}, {10, 0}
	};
	private static final double[][] BRANCH_STEPS = {{9, -75}, {11, -40}, {8, -10}};
	private static final int BRANCH_START = 2;
	private static final double UNSUITABLE_GROUND_PENALTY = 10.0;

	final Map<Long, CellContents> cells = new HashMap<>();
	final List<Pole> poles = new ArrayList<>();
	private final Level level;
	private double roughness;
	private final double fallbackY;

	TestTethers(Level level, double fallbackY) {
		this.level = level;
		this.fallbackY = fallbackY;
	}

	void show() {
		cells.forEach(TetherRenderer.get()::setCell);
	}

	/** A winding chain that leads away from an anchor at the given place, with a short branch. */
	void addChain(double x, double z, double headingDegrees) {
		Pole anchor = addPole(x, z, true);
		addSteps(anchor, 0.0, headingDegrees, CHAIN_STEPS);

		double distance = 0.0;
		for (int i = 1; i <= BRANCH_START; i++) {
			distance += new Link(poles.get(i - 1), poles.get(i), 0.0, 0.0).length();
		}
		addSteps(poles.get(BRANCH_START), distance, headingDegrees, BRANCH_STEPS);
	}

	/** How unsuitable the ground is for looking at the tethers: the climbs, plus a penalty for water and trees. */
	double roughness() {
		return roughness;
	}

	/** Parallel chains that fill a square around the given place, each with an anchor at one end. */
	void addField(double centreX, double centreZ, int count, double poleSpacing, double rowSpacing) {
		int rows = (int) Math.round(Math.sqrt(count * poleSpacing / rowSpacing));
		int polesPerRow = Math.ceilDiv(count, rows);
		for (int row = 0; row < rows; row++) {
			double z = centreZ + (row - rows / 2.0) * rowSpacing;
			Pole previous = null;
			double distance = 0.0;
			for (int i = 0; i < polesPerRow; i++) {
				Pole pole = addPole(centreX + (i - polesPerRow / 2.0) * poleSpacing, z, i == 0);
				if (previous != null) {
					distance = addLink(previous, pole, distance);
				}
				previous = pole;
			}
		}
	}

	private void addSteps(Pole start, double startDistance, double headingDegrees, double[][] steps) {
		Pole previous = start;
		double distance = startDistance;
		for (double[] step : steps) {
			double heading = Math.toRadians(headingDegrees + step[1]);
			Pole pole = addPole(previous.x() - Math.sin(heading) * step[0], previous.z() + Math.cos(heading) * step[0],
					false);
			distance = addLink(previous, pole, distance);
			previous = pole;
		}
	}

	private Pole addPole(double x, double z, boolean anchor) {
		double blockX = Math.floor(x) + 0.5;
		double blockZ = Math.floor(z) + 0.5;
		Pole pole = new Pole(blockX, TestWorld.groundY(level, blockX, blockZ, fallbackY), blockZ, anchor);
		if (!TestWorld.isOpenGround(level, pole.x(), pole.y(), pole.z())) {
			roughness += UNSUITABLE_GROUND_PENALTY;
		}
		poles.add(pole);
		cellOf(pole).poles().add(pole);
		return pole;
	}

	/** Links a pole to the next one away from the anchor; returns that one's distance to the anchor. */
	private double addLink(Pole from, Pole to, double fromDistance) {
		roughness += Math.abs(to.y() - from.y());
		double toDistance = fromDistance + new Link(from, to, 0.0, 0.0).length();
		cellOf(from).links().add(new Link(from, to, fromDistance, toDistance));
		return toDistance;
	}

	private CellContents cellOf(Pole pole) {
		return cells.computeIfAbsent(CellContents.keyAt(pole.x(), pole.y(), pole.z()),
				key -> new CellContents(new ArrayList<>(), new ArrayList<>()));
	}
}
