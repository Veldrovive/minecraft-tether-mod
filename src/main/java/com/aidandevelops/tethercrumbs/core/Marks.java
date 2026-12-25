package com.aidandevelops.tethercrumbs.core;

/**
 * What a pole can be marked with, to tell others something about the place: one of a number of colours, or nothing. A
 * mark changes nothing else about a pole.
 */
public final class Marks {
	public static final int NONE = 0;
	/** The colours are 1 to this: the game's dyes in their order. */
	public static final int COLORS = 16;

	private Marks() {
	}

	public static boolean isMark(int mark) {
		return mark >= NONE && mark <= COLORS;
	}
}
