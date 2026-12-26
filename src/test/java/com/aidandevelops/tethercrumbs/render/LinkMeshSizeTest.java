package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * As many vertices are written for a link as were counted, whatever rounding does to its length. The ends are in the world
 * where the vertices are counted and relative to a cell where they are written, so the last bit of the length can differ.
 */
class LinkMeshSizeTest {
	private static final int RANDOM_LINKS = 210_000;
	/** Where the last bit of a height, or of a place, comes to stand for more. */
	private static final int[] POWERS_OF_TWO = {-64, -32, 0, 16, 32, 64, 128, 256};

	private static final Mount[] MOUNTS = Mount.values();

	private final TetherCrumbsConfig config = new TetherCrumbsConfig();
	private int links;

	@Test
	void theLinkThatEndedTheGame() {
		for (TetherStyle style : TetherStyle.values()) {
			config.style = style;
			checkBothWays(PolePosition.onFloor(3, 114 * 16, 0), PolePosition.onFloor(3, 129 * 16, 0));
		}
		assertEquals(2 * TetherStyle.values().length, links);
	}

	@Test
	void straightUpByWholeBlocks() {
		for (TetherStyle style : TetherStyle.values()) {
			config.style = style;
			for (int power : POWERS_OF_TWO) {
				for (int base = power - 16; base <= power + 16; base++) {
					for (int height = 2; height <= 16; height++) {
						for (Mount mount : MOUNTS) {
							checkBothWays(new PolePosition(-5, base * 16, 40, mount, 0),
									new PolePosition(-5, (base + height) * 16, 40, mount, 0));
						}
					}
				}
			}
		}
		assertTrue(links > 100_000, links + " links");
	}

	@Test
	void anyLinkOnAnyMounts() {
		Random random = new Random(7);
		while (links < RANDOM_LINKS) {
			config.style = TetherStyle.values()[random.nextInt(TetherStyle.values().length)];
			PolePosition from = pole(random, near(random), near(random) * 16 + random.nextInt(16), near(random));
			boolean wholeBlocks = random.nextBoolean();
			PolePosition to = pole(random, from.blockX() + random.nextInt(-12, 13),
					from.ySixteenths() + (wholeBlocks ? random.nextInt(-12, 13) * 16 : random.nextInt(-192, 193)),
					from.blockZ() + random.nextInt(-12, 13));
			check(from, to);
		}
	}

	private static int near(Random random) {
		return POWERS_OF_TWO[random.nextInt(POWERS_OF_TWO.length)] + random.nextInt(-20, 21);
	}

	private static PolePosition pole(Random random, int x, int ySixteenths, int z) {
		Mount mount = MOUNTS[random.nextInt(MOUNTS.length)];
		return new PolePosition(x, ySixteenths, z, mount, mount.isWall() ? random.nextInt(16) : 0);
	}

	/** The mesh is relative to the cell of the pole that was placed first. */
	private void checkBothWays(PolePosition one, PolePosition other) {
		check(one, other);
		check(other, one);
	}

	private void check(PolePosition from, PolePosition to) {
		TetherSet set = new TetherSet();
		set.place(from, false, TetherRules.DEFAULT, TestSets.CLEAR);
		set.place(to, true, TetherRules.DEFAULT, TestSets.CLEAR);
		if (set.linkCount() == 0) {
			return;
		}
		links++;
		try (CellGeometry geometry = CellGeometry.build(set, set.cellOf(0), config, false, LightSource.NONE)) {
			int ribbonEnd = CellGeometry.ORIGIN_BYTES + geometry.ribbonVertices * RibbonShape.VERTEX_BYTES;
			boolean exact = geometry.data.limit() == ribbonEnd + geometry.poleVertices * PoleShape.VERTEX_BYTES
					&& geometry.data.limit() == geometry.data.capacity()
					// Its place on the link: the last vertex before the poles is at the far end.
					&& geometry.data.getShort(ribbonEnd - RibbonShape.VERTEX_BYTES + 28) == (short) 0xFFFF;
			if (!exact) {
				throw new AssertionError("Not filled exactly: " + from + " to " + to + ", length " + set.length(0, 1));
			}
		} catch (RuntimeException e) {
			throw new AssertionError(from + " to " + to + ", length " + set.length(0, 1), e);
		}
	}
}
