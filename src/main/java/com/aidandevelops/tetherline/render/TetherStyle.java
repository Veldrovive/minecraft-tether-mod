package com.aidandevelops.tetherline.render;

/** Every number that decides how tethers look, in one place. Lengths are in blocks, colours are 0xRRGGBB. */
public final class TetherStyle {
	public static final int DRAW_DISTANCE = 256;

	public static final float RIBBON_RADIUS = 0.05F;
	public static final int RIBBON_COLOR = 0x28D7FF;
	/** Droop at the middle of a link, as a fraction of its length. */
	public static final double SAG_RATIO = 0.05;
	public static final double MAX_SAG = 0.5;
	public static final double BLOCKS_PER_SEGMENT = 1.5;
	public static final int MIN_SEGMENTS = 4;
	/** Bounds the buffer of the ribbon to the player, which a teleport can make very long for a moment. */
	public static final int MAX_SEGMENTS = 64;

	/** Where the ribbon to the player ends, as a fraction of the player's height. */
	public static final double WAIST_HEIGHT = 0.55;

	/** Blocks per second, toward the anchor. */
	public static final double WAVE_SPEED = 3.0;
	public static final double WAVE_SPACING = 10.0;
	/** How much of the brightness a band takes away at its darkest. */
	public static final float WAVE_DEPTH = 0.3F;

	public static final int POST_COLOR = 0x4A505C;
	public static final int HEAD_COLOR = 0x23262E;
	public static final int BAND_COLOR = 0x5FE6FF;
	public static final int ANCHOR_BAND_COLOR = 0xFFC02E;

	/** The spool's own parts; the thread on it has the ribbons' colour. */
	public static final int SPOOL_COLOR = 0xD6DAE2;
	public static final int SPOOL_OUTLINE_COLOR = 0x15171C;
	/** Thread that is about to run out or is blocked, and the empty spool after it snapped. */
	public static final int WARNING_COLOR = 0xF0382E;

	private TetherStyle() {
	}
}
