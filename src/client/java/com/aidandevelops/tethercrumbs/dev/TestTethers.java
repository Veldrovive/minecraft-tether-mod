package com.aidandevelops.tethercrumbs.dev;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.SightTest;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/** Laid-out poles for the self-tests, on the ground and linked as if nothing stood in the way. */
final class TestTethers {
	/** Bends of the look test's chain: step length and heading relative to the view, in degrees. */
	private static final double[][] CHAIN_STEPS = {
			{9, 50}, {10, 35}, {8, -30}, {12, -55}, {10, -20}, {13, 40}, {11, 60}, {14, 10}, {9, -50}, {12, -60}, {10, 0}
	};
	private static final double[][] BRANCH_STEPS = {{9, -75}, {11, -40}, {8, -10}};
	private static final int BRANCH_START = 2;
	/** Blocks around the player that are searched for open ground. */
	private static final int SEARCH_RADIUS = 160;
	private static final int SEARCH_STEP = 16;
	private static final double UNSUITABLE_GROUND_PENALTY = 10.0;

	private static final SightTest ALWAYS_CLEAR = (ax, ay, az, bx, by, bz) -> true;

	final TetherSet set = new TetherSet();
	/** Ids in the order of placing. */
	final IntList poles = new IntArrayList();
	private final Level level;
	private final double fallbackY;
	private double roughness;

	TestTethers(Level level, double fallbackY) {
		this.level = level;
		this.fallbackY = fallbackY;
	}

	/** Tries the chain at many places around the player and keeps the one on the flattest, driest ground. */
	static TestTethers chainOnOpenGround(Minecraft client) {
		TestTethers best = null;
		for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS; x += SEARCH_STEP) {
			for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS; z += SEARCH_STEP) {
				for (int heading = 0; heading < 360; heading += 45) {
					TestTethers chain = new TestTethers(client.level, client.player.getY());
					chain.addChain(client.player.getX() + x, client.player.getZ() + z, heading);
					if (best == null || chain.roughness < best.roughness) {
						best = chain;
					}
				}
			}
		}
		return best;
	}

	/** A winding chain that leads away from an anchor at the given place, with a short branch. */
	private void addChain(double x, double z, double headingDegrees) {
		int anchor = addPole(x, z, true);
		addSteps(anchor, headingDegrees, CHAIN_STEPS);
		addSteps(poles.getInt(BRANCH_START), headingDegrees, BRANCH_STEPS);
	}

	private void addSteps(int start, double headingDegrees, double[][] steps) {
		int previous = start;
		for (double[] step : steps) {
			double heading = Math.toRadians(headingDegrees + step[1]);
			int pole = addPole(x(previous) - Math.sin(heading) * step[0], z(previous) + Math.cos(heading) * step[0], false);
			roughness += Math.abs(y(pole) - y(previous));
			previous = pole;
		}
	}

	/** Parallel chains that fill a square around the given place, each with an anchor at one end. */
	void addField(double centreX, double centreZ, int count, double poleSpacing, double rowSpacing) {
		int rows = (int) Math.round(Math.sqrt(count * poleSpacing / rowSpacing));
		int polesPerRow = Math.ceilDiv(count, rows);
		for (int row = 0; row < rows; row++) {
			double z = centreZ + (row - rows / 2.0) * rowSpacing;
			for (int i = 0; i < polesPerRow; i++) {
				addPole(centreX + (i - polesPerRow / 2.0) * poleSpacing, z, i == 0);
			}
		}
	}

	/** Places a pole on the ground, or gives the one that is already there. */
	private int addPole(double x, double z, boolean anchor) {
		int blockX = (int) Math.floor(x);
		int blockZ = (int) Math.floor(z);
		double y = TestWorld.groundY(level, blockX, blockZ, fallbackY);
		if (!TestWorld.isOpenGround(level, blockX, y, blockZ)) {
			roughness += UNSUITABLE_GROUND_PENALTY;
		}
		int id = switch (set.place(PolePosition.onFloor(blockX, (int) Math.round(y * 16.0), blockZ), anchor,
				TetherRules.DEFAULT, ALWAYS_CLEAR)) {
			case Placement.Placed placed -> placed.id();
			case Placement.TooClose tooClose -> tooClose.nearestId();
		};
		poles.add(id);
		return id;
	}

	double x(int id) {
		return set.position(id).baseX();
	}

	double y(int id) {
		return set.position(id).baseY();
	}

	double z(int id) {
		return set.position(id).baseZ();
	}
}
