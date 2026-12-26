package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.render.PoleShape.Box;

/** Checks by itself, from the numbers of the boxes, that only faces are left out that are inside of another box. */
class HiddenFacesTest {
	private static final int SAMPLES = 9;
	private static final double HAIR = 1e-7;
	private static final int[] KINDS = {PoleKinds.DRAWN, PoleKinds.TETHER, PoleKinds.TORCH_TETHER};

	private record Point(double x, double y, double z) {
		boolean isInside(Box box) {
			return x > box.x0() && x < box.x1() && y > box.y0() && y < box.y1() && z > box.z0() && z < box.z1();
		}
	}

	/** Points all over a face but its very edge, a hair in front of it, for the faces up, down, north, south, west, east. */
	private static List<Point> inFrontOf(Box box, int face) {
		List<Point> points = new ArrayList<>();
		for (int i = 0; i < SAMPLES; i++) {
			for (int j = 0; j < SAMPLES; j++) {
				double u = HAIR + (1 - 2 * HAIR) * i / (SAMPLES - 1);
				double v = HAIR + (1 - 2 * HAIR) * j / (SAMPLES - 1);
				double x = box.x0() + (box.x1() - box.x0()) * u;
				double y = box.y0() + (box.y1() - box.y0()) * (face < 2 ? u : v);
				double z = box.z0() + (box.z1() - box.z0()) * (face < 2 ? v : u);
				points.add(switch (face) {
					case 0 -> new Point(x, box.y1() + HAIR, z);
					case 1 -> new Point(x, box.y0() - HAIR, z);
					case 2 -> new Point(x, y, box.z0() - HAIR);
					case 3 -> new Point(x, y, box.z1() + HAIR);
					case 4 -> new Point(box.x0() - HAIR, y, z);
					default -> new Point(box.x1() + HAIR, y, z);
				});
			}
		}
		return points;
	}

	private static boolean isInsideOne(List<Point> points, Box self, Box[] boxes) {
		for (Box box : boxes) {
			if (box != self && points.stream().allMatch(point -> point.isInside(box))) {
				return true;
			}
		}
		return false;
	}

	/** @return how many faces are left out */
	private static int check(PoleShape shape, Mount mount, String what, PoleShape... around) {
		Box[] boxes = shape.boxes(mount);
		int left = 0;
		for (int box = 0; box < boxes.length; box++) {
			for (int face = 0; face < PoleShape.FACES_PER_BOX; face++) {
				List<Point> points = inFrontOf(boxes[box], face);
				boolean hidden = isInsideOne(points, boxes[box], boxes);
				if (!hidden && around.length > 0) {
					hidden = true;
					for (PoleShape one : around) {
						hidden &= isInsideOne(points, null, one.boxes(mount));
					}
				}
				assertEquals(!hidden, shape.isWritten(mount, box, face), what + ", box " + box + ", face " + face);
				left += hidden ? 1 : 0;
			}
		}
		assertEquals((boxes.length * PoleShape.FACES_PER_BOX - left) * 4, shape.vertices(), what);
		return left;
	}

	@Test
	void everyFaceLeftOutIsInsideAnotherBoxAndNoOther() {
		for (TetherStyle style : TetherStyle.values()) {
			for (Mount mount : Mount.values()) {
				String what = style + " on " + mount;
				for (int kind : KINDS) {
					PoleShape pole = style.shape(kind, false);
					PoleShape anchor = style.shape(kind, true);
					assertTrue(check(pole, mount, what + ", kind " + kind) > 0, what);
					assertTrue(check(anchor, mount, what + ", anchor of kind " + kind) > 0, what);
					assertTrue(check(style.mark(false), mount, what + ", mark on kind " + kind, pole, anchor) > 0, what);
				}
				assertTrue(check(style.mark(true), mount, what + ", mark on a block", PoleShape.BLOCK_POST) > 0, what);
			}
		}
	}

	/** The flame stands on the coal, which shows around it. */
	@Test
	void ofATorchOnlyTheUndersideOfTheFlameIsAlwaysHidden() {
		for (TetherStyle style : TetherStyle.values()) {
			for (boolean anchor : new boolean[] {false, true}) {
				PoleShape shape = style.shape(PoleKinds.TORCH_TETHER, anchor);
				int flame = shape.boxes(Mount.FLOOR).length - 1;
				for (int face = 0; face < PoleShape.FACES_PER_BOX; face++) {
					assertEquals(face != 1, shape.isWritten(Mount.FLOOR, flame, face), style + ", flame, face " + face);
					assertTrue(face == 1 || shape.isWritten(Mount.FLOOR, flame - 1, face), style + ", coal, face " + face);
				}
			}
		}
	}

	/** Glass and slabs show it. */
	@Test
	void theFaceAgainstTheBlockIsKept() {
		for (TetherStyle style : TetherStyle.values()) {
			for (boolean anchor : new boolean[] {false, true}) {
				PoleShape shape = style.shape(PoleKinds.DRAWN, anchor);
				Box[] boxes = shape.boxes(Mount.FLOOR);
				for (int box = 0; box < boxes.length; box++) {
					if (boxes[box].y0() == 0) {
						assertTrue(shape.isWritten(Mount.FLOOR, box, 1), style + ", box " + box);
					}
				}
			}
		}
	}
}
