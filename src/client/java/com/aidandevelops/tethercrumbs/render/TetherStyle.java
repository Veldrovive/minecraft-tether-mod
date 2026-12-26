package com.aidandevelops.tethercrumbs.render;

import static com.aidandevelops.tethercrumbs.render.PoleShape.ACCENT;
import static com.aidandevelops.tethercrumbs.render.PoleShape.ANCHOR_HEIGHT;
import static com.aidandevelops.tethercrumbs.render.PoleShape.POLE_HEIGHT;
import static com.aidandevelops.tethercrumbs.render.PoleShape.box;
import static com.aidandevelops.tethercrumbs.render.PoleShape.glowingPost;
import static com.aidandevelops.tethercrumbs.render.PoleShape.post;

import java.util.function.ToIntFunction;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.render.PoleShape.Box;

/**
 * The complete looks a player can choose from: what the poles are made of and how the line between them is drawn. The
 * line's surface is painted by the fragment shader {@code core/<name>.fsh}, so a new style is one more constant here,
 * that shader and a name in the language file.
 */
public enum TetherStyle {
	/** A dark post with a bright band, and a line that gives off light of its own. */
	GLOW(false, 1.0F, config -> config.tetherColor, Glow.POLE, Glow.ANCHOR, Glow.POST_RADIUS),
	/** A wooden stake with a hemp rope wound around it. An anchor is taller and has a cloth tied to it. */
	ROPE(true, 1.25F, config -> Rope.HEMP, Rope.stake(POLE_HEIGHT), Rope.stake(ANCHOR_HEIGHT).with(Rope.CLOTH),
			Rope.RADIUS),
	/** An iron rod with a collar for the chain. That of an anchor is coloured, as is the ring on top. */
	CHAIN(true, 1.5F, config -> Chain.LIGHT_IRON, Chain.rod(POLE_HEIGHT, Chain.DARK_IRON).with(Chain.TIP),
			Chain.rod(Chain.RING_BOTTOM, ACCENT).with(Chain.RING), Chain.ROD_RADIUS);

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
	final PoleShape mark;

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

	private static final class Glow {
		static final double POST_RADIUS = 0.06;
		private static final double BAND_BOTTOM = PolePosition.HEAD_HEIGHT - 0.07;
		private static final double BAND_TOP = PolePosition.HEAD_HEIGHT + 0.07;
		private static final double POST_TOP = BAND_BOTTOM - 0.05;
		private static final double MAST_TOP = ANCHOR_HEIGHT - 0.12;

		static final PoleShape POLE = new PoleShape(
				post(0.0, POST_TOP, POST_RADIUS, TetherLook.POST_COLOR),
				post(POST_TOP, BAND_BOTTOM, PoleShape.MAX_RADIUS, TetherLook.HEAD_COLOR),
				glowingPost(BAND_BOTTOM, BAND_TOP, 0.14, ACCENT),
				post(BAND_TOP, POLE_HEIGHT, 0.16, TetherLook.HEAD_COLOR));
		/** The same pole with a mast on top. */
		static final PoleShape ANCHOR = POLE.with(
				post(POLE_HEIGHT, MAST_TOP, 0.04, TetherLook.POST_COLOR),
				glowingPost(MAST_TOP, ANCHOR_HEIGHT, 0.08, ACCENT));
	}

	private static final class Rope {
		/** The game's oak planks and lead. The rope between the poles has its colours in {@code rope.fsh}. */
		private static final int DARK_WOOD = 0x67502C;
		private static final int WOOD = 0x8A6C3E;
		private static final int LIGHT_WOOD = 0x9F844D;
		private static final int CUT_WOOD = 0xC29D62;
		static final int HEMP = 0xB69674;
		private static final int DARK_HEMP = 0x7D633D;

		static final double RADIUS = 0.08;
		private static final double TURN_HEIGHT = 0.04;

		static final Box[] CLOTH = {
				post(1.0, 1.18, 0.12, ACCENT),
				// Its two ends hang down on opposite sides, so that one can be seen from anywhere.
				box(0.12, 0.74, -0.06, 0.15, 1.13, 0.04, ACCENT),
				box(-0.15, 0.82, -0.04, -0.12, 1.13, 0.06, ACCENT)};

		/** Four strips of slightly different colour and height, which read as grain, around a pointed core. */
		static PoleShape stake(double top) {
			double shoulder = top - 0.08;
			double lowShoulder = shoulder - 0.03;
			return new PoleShape(
					box(-RADIUS, 0.0, -RADIUS, 0.0, shoulder, 0.0, WOOD),
					box(0.0, 0.0, -RADIUS, RADIUS, lowShoulder, 0.0, DARK_WOOD),
					box(-RADIUS, 0.0, 0.0, 0.0, lowShoulder, RADIUS, LIGHT_WOOD),
					box(0.0, 0.0, 0.0, RADIUS, shoulder, RADIUS, WOOD),
					post(lowShoulder, top, 0.05, CUT_WOOD),
					turn(-1.5, 0.105, DARK_HEMP),
					turn(-0.5, 0.115, HEMP),
					turn(0.5, 0.105, DARK_HEMP));
		}

		/** One turn of the rope around the stake, counted from where the lines are tied. */
		private static Box turn(double number, double radius, int color) {
			double bottom = PolePosition.HEAD_HEIGHT + number * TURN_HEIGHT;
			return post(bottom, bottom + TURN_HEIGHT, radius, color);
		}
	}

	private static final class Chain {
		static final int DARK_IRON = 0x4C5261;
		private static final int IRON = 0x7A8190;
		static final int LIGHT_IRON = 0xA0A7B5;

		static final double ROD_RADIUS = 0.045;
		private static final double FOOT_TOP = 0.04;
		static final double RING_BOTTOM = ANCHOR_HEIGHT - 0.3;
		private static final double RING_RADIUS = 0.15;
		private static final double RING_THICKNESS = 0.07;

		static final Box TIP = post(POLE_HEIGHT - 0.05, POLE_HEIGHT, 0.065, LIGHT_IRON);
		static final Box[] RING = {
				ringPart(-RING_RADIUS, RING_BOTTOM, RING_RADIUS, RING_BOTTOM + RING_THICKNESS),
				ringPart(-RING_RADIUS, ANCHOR_HEIGHT - RING_THICKNESS, RING_RADIUS, ANCHOR_HEIGHT),
				ringPart(-RING_RADIUS, RING_BOTTOM + RING_THICKNESS, RING_THICKNESS - RING_RADIUS,
						ANCHOR_HEIGHT - RING_THICKNESS),
				ringPart(RING_RADIUS - RING_THICKNESS, RING_BOTTOM + RING_THICKNESS, RING_RADIUS,
						ANCHOR_HEIGHT - RING_THICKNESS)};

		static PoleShape rod(double top, int collarColor) {
			return new PoleShape(
					post(0.0, FOOT_TOP, 0.11, DARK_IRON),
					post(FOOT_TOP, top, ROD_RADIUS, IRON),
					post(PolePosition.HEAD_HEIGHT - 0.06, PolePosition.HEAD_HEIGHT + 0.06, 0.09, collarColor));
		}

		private static Box ringPart(double left, double bottom, double right, double top) {
			return box(left, bottom, -RING_THICKNESS / 2.0, right, top, RING_THICKNESS / 2.0, ACCENT);
		}
	}
}
