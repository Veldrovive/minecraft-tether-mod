package com.aidandevelops.tetherline.render;

/**
 * The numbers behind the looks of tethers that do not belong to one {@link TetherStyle}, and the defaults of those that
 * are settings in {@link com.aidandevelops.tetherline.TetherlineConfig}. Lengths are in blocks, colours are 0xRRGGBB.
 */
public final class TetherLook {
	public static final int DEFAULT_DRAW_DISTANCE = 256;
	public static final int DEFAULT_TETHER_COLOR = 0x28D7FF;
	public static final int DEFAULT_ANCHOR_COLOR = 0xFFC02E;
	public static final float DEFAULT_RIBBON_WIDTH = 0.1F;
	public static final int DEFAULT_DROOP_PERCENT = 5;
	public static final float DEFAULT_WAVE_SPEED = 3.0F;
	public static final int DEFAULT_WAVE_SPACING = 10;
	public static final int DEFAULT_WAVE_DEPTH_PERCENT = 30;
	public static final int DEFAULT_WIGGLE_HEIGHT_CM = 12;

	/** Links longer than this droop no deeper: poles are too short for it, and a ribbon must stay off the ground. */
	public static final double MAX_DROOPING_LENGTH = 10.0;
	public static final double BLOCKS_PER_SEGMENT = 1.5;
	public static final int MIN_SEGMENTS = 4;
	/**
	 * How the wiggle differs from the bands of dimming, as multiples of the settings: longer waves that travel a little
	 * slower. With the default settings a wave is 16 blocks long and takes 5.6 seconds to pass.
	 */
	public static final double WIGGLE_LENGTH = 1.6;
	public static final double WIGGLE_SPEED = 0.95;
	/** The line is tied to the poles: over this length, or half of a shorter link, it becomes free to wiggle. */
	public static final double WIGGLE_FADE = 4.0;
	/** Bounds the buffer of the ribbon to the player, which a teleport can make very long for a moment. */
	public static final int MAX_SEGMENTS = 64;

	/** Where the ribbon to the player ends, as a fraction of the player's height. */
	public static final double WAIST_HEIGHT = 0.55;

	public static final int POST_COLOR = 0x4A505C;
	public static final int HEAD_COLOR = 0x23262E;
	/** How much white is mixed into the tether colour for a pole's band, which looks darker than a ribbon's white core. */
	public static final float BAND_WHITENESS = 0.25F;

	/** The spool's own parts; the thread on it has the colour of the line. */
	public static final int SPOOL_COLOR = 0xD6DAE2;
	public static final int SPOOL_OUTLINE_COLOR = 0x15171C;
	/** Thread that is about to run out or is blocked, and the empty spool after it snapped. */
	public static final int WARNING_COLOR = 0xF0382E;

	private TetherLook() {
	}
}
