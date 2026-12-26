package com.aidandevelops.tethercrumbs.render;

import static com.aidandevelops.tethercrumbs.render.PoleShape.ACCENT;
import static com.aidandevelops.tethercrumbs.render.PoleShape.ANCHOR_HEIGHT;
import static com.aidandevelops.tethercrumbs.render.PoleShape.PLAIN;
import static com.aidandevelops.tethercrumbs.render.PoleShape.POLE_HEIGHT;
import static com.aidandevelops.tethercrumbs.render.PoleShape.box;
import static com.aidandevelops.tethercrumbs.render.PoleShape.glowingPost;
import static com.aidandevelops.tethercrumbs.render.PoleShape.post;

import java.util.function.ToIntFunction;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.render.PoleShape.Box;
import com.aidandevelops.tethercrumbs.render.PoleShape.Patch;

/**
 * The complete looks a player can choose from: what the poles are made of and how the line between them is drawn. What
 * their surfaces look like is in {@link StyleTextures}, so a new style is one more constant here, its two textures and a name
 * in the language file. The pieces of the pole's texture that the parts show are given here with the parts.
 */
public enum TetherStyle {
	/** A dark post with a bright band, and a line that gives off light of its own. */
	GLOW(false, 1.0F, config -> config.tetherColor, Glow.POLE, Glow.ANCHOR, Glow.POST_RADIUS),
	/** A wooden stake with a hemp rope wound around it. An anchor is taller and has a cloth tied to it. */
	ROPE(true, 1.25F, config -> Rope.HEMP, Rope.stake(POLE_HEIGHT), Rope.stake(ANCHOR_HEIGHT).with(Rope.CLOTH),
			Rope.RADIUS),
	/** An iron rod with a collar for the chain. That of an anchor is coloured, as is the ring on top. */
	CHAIN(true, 1.5F, config -> Chain.LIGHT_IRON, Chain.rod(POLE_HEIGHT, PLAIN, Chain.COLLAR).with(Chain.TIP),
			Chain.rod(Chain.RING_BOTTOM, ACCENT, Chain.ANCHOR_COLLAR).with(Chain.RING), Chain.ROD_RADIUS);

	/** Whether the light of the world falls on poles and lines as on blocks. If not, they are as bright in the dark. */
	final boolean lit;
	/** The width of the line, as a multiple of the one in the settings. */
	final float lineWidth;
	private final ToIntFunction<TetherCrumbsConfig> lineColor;
	private final PoleShape pole;
	private final PoleShape anchor;
	private final PoleShape torchPole;
	private final PoleShape torchAnchor;
	/** Added to the shape of a pole that is marked, in the colour of the mark. */
	private final PoleShape mark;
	/** The same for a pole that is a block, whose post is the game's to draw. */
	private final PoleShape markOnBlock;

	TetherStyle(boolean lit, float lineWidth, ToIntFunction<TetherCrumbsConfig> lineColor, PoleShape pole,
			PoleShape anchor, double postRadius) {
		this.lit = lit;
		this.lineWidth = lineWidth;
		this.lineColor = lineColor;
		this.pole = pole;
		this.anchor = anchor;
		torchPole = pole.with(PoleShape.torch(POLE_HEIGHT));
		torchAnchor = anchor.with(PoleShape.torch(ANCHOR_HEIGHT));
		// Where the pole's own colours shine, so does the mark.
		mark = PoleShape.mark(postRadius, !lit, pole, anchor);
		markOnBlock = PoleShape.mark(PoleShape.BLOCK_POST_RADIUS, !lit, PoleShape.BLOCK_POST);
	}

	/** The one colour that stands for the line where it is drawn without its surface, as on the spool. */
	public int lineColor(TetherCrumbsConfig config) {
		return lineColor.applyAsInt(config);
	}

	/** @param kind one of the {@link PoleKinds} */
	PoleShape shape(int kind, boolean isAnchor) {
		if (kind == PoleKinds.TORCH_TETHER) {
			return isAnchor ? torchAnchor : torchPole;
		}
		return isAnchor ? anchor : pole;
	}

	/** @param onBlock whether the pole is a block, which the game draws */
	PoleShape mark(boolean onBlock) {
		return onBlock ? markOnBlock : mark;
	}

	private static final class Glow {
		static final double POST_RADIUS = 0.06;
		private static final double BAND_BOTTOM = PolePosition.HEAD_HEIGHT - 0.07;
		private static final double BAND_TOP = PolePosition.HEAD_HEIGHT + 0.07;
		private static final double POST_TOP = BAND_BOTTOM - 0.05;
		private static final double MAST_TOP = ANCHOR_HEIGHT - 0.12;

		static final PoleShape POLE = new PoleShape(
				post(0.0, POST_TOP, POST_RADIUS, PLAIN, new Patch(5, 18, 4, 14)),
				post(POST_TOP, BAND_BOTTOM, PoleShape.MAX_RADIUS, PLAIN, new Patch(0, 16, 14, 2)),
				glowingPost(BAND_BOTTOM, BAND_TOP, 0.14, ACCENT, new Patch(3, 12, 8, 4)),
				post(BAND_TOP, POLE_HEIGHT, 0.16, PLAIN, new Patch(2, 10, 10, 2)));
		/** The same pole with a mast on top. */
		static final PoleShape ANCHOR = POLE.with(
				post(POLE_HEIGHT, MAST_TOP, 0.04, PLAIN, new Patch(6, 4, 2, 6)),
				glowingPost(MAST_TOP, ANCHOR_HEIGHT, 0.08, ACCENT, new Patch(4, 0, 6, 4)));
	}

	private static final class Rope {
		/** Of the thread on the spool, and of the brightest turn of rope on the texture of the pole. */
		static final int HEMP = 0xB69674;

		static final double RADIUS = 0.08;
		private static final double TURN_HEIGHT = 0.04;

		static final Box[] CLOTH = {
				post(1.0, 1.18, 0.12, ACCENT, new Patch(12, 0, 8, 6)),
				// Its two ends hang down on opposite sides, so that one can be seen from anywhere.
				box(0.12, 0.74, -0.06, 0.15, 1.13, 0.04, ACCENT, new Patch(12, 8, 3, 12)),
				box(-0.15, 0.82, -0.04, -0.12, 1.13, 0.06, ACCENT, new Patch(17, 8, 3, 10))};

		/** Four strips of slightly different height, each with a texture of its own, around a pointed core. */
		static PoleShape stake(double top) {
			double shoulder = top - 0.08;
			double lowShoulder = shoulder - 0.03;
			return new PoleShape(
					box(-RADIUS, 0.0, -RADIUS, 0.0, shoulder, 0.0, PLAIN, new Patch(0, 16, 2, 16)),
					box(0.0, 0.0, -RADIUS, RADIUS, lowShoulder, 0.0, PLAIN, new Patch(2, 16, 2, 16)),
					box(-RADIUS, 0.0, 0.0, 0.0, lowShoulder, RADIUS, PLAIN, new Patch(4, 16, 2, 16)),
					box(0.0, 0.0, 0.0, RADIUS, shoulder, RADIUS, PLAIN, new Patch(6, 16, 2, 16)),
					post(lowShoulder, top, 0.05, PLAIN, new Patch(2, 12, 4, 3)),
					turn(-1.5, 0.105, new Patch(0, 9, 8, 2)),
					turn(-0.5, 0.115, new Patch(0, 7, 8, 2)),
					turn(0.5, 0.105, new Patch(0, 5, 8, 2)));
		}

		/** One turn of the rope around the stake, counted from where the lines are tied. */
		private static Box turn(double number, double radius, Patch patch) {
			double bottom = PolePosition.HEAD_HEIGHT + number * TURN_HEIGHT;
			return post(bottom, bottom + TURN_HEIGHT, radius, PLAIN, patch);
		}
	}

	private static final class Chain {
		static final Patch COLLAR = new Patch(1, 8, 6, 4);
		static final Patch ANCHOR_COLLAR = new Patch(12, 0, 6, 4);
		/** Of the thread on the spool, and of the tip on the texture of the pole. */
		static final int LIGHT_IRON = 0xA0A7B5;

		static final double ROD_RADIUS = 0.045;
		private static final double FOOT_TOP = 0.04;
		static final double RING_BOTTOM = ANCHOR_HEIGHT - 0.3;
		private static final double RING_RADIUS = 0.15;
		private static final double RING_THICKNESS = 0.07;

		static final Box TIP = post(POLE_HEIGHT - 0.05, POLE_HEIGHT, 0.065, PLAIN, new Patch(2, 4, 4, 2));
		static final Box[] RING = {
				ringPart(-RING_RADIUS, RING_BOTTOM, RING_RADIUS, RING_BOTTOM + RING_THICKNESS,
						new Patch(12, 16, 10, 2)),
				ringPart(-RING_RADIUS, ANCHOR_HEIGHT - RING_THICKNESS, RING_RADIUS, ANCHOR_HEIGHT,
						new Patch(12, 6, 10, 2)),
				ringPart(-RING_RADIUS, RING_BOTTOM + RING_THICKNESS, RING_THICKNESS - RING_RADIUS,
						ANCHOR_HEIGHT - RING_THICKNESS, new Patch(12, 8, 2, 8)),
				ringPart(RING_RADIUS - RING_THICKNESS, RING_BOTTOM + RING_THICKNESS, RING_RADIUS,
						ANCHOR_HEIGHT - RING_THICKNESS, new Patch(20, 8, 2, 8))};

		static PoleShape rod(double top, int collarTint, Patch collar) {
			return new PoleShape(
					post(0.0, FOOT_TOP, 0.11, PLAIN, new Patch(0, 30, 8, 2)),
					post(FOOT_TOP, top, ROD_RADIUS, PLAIN, new Patch(3, 14, 2, 14)),
					post(PolePosition.HEAD_HEIGHT - 0.06, PolePosition.HEAD_HEIGHT + 0.06, 0.09, collarTint, collar));
		}

		private static Box ringPart(double left, double bottom, double right, double top, Patch patch) {
			return box(left, bottom, -RING_THICKNESS / 2.0, right, top, RING_THICKNESS / 2.0, ACCENT, patch);
		}
	}
}
