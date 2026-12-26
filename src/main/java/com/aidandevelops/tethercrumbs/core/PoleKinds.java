package com.aidandevelops.tethercrumbs.core;

/**
 * What a pole is in the world: only drawn, or a block that is really there. Links, distances and waves are the same for all
 * of them.
 */
public final class PoleKinds {
	/** There is nothing in the world but what this mod draws. */
	public static final int DRAWN = 0;
	/** A tether block. */
	public static final int TETHER = 1;
	/** A tether block that gives light like a torch. */
	public static final int TORCH_TETHER = 2;

	private PoleKinds() {
	}

	public static boolean isKind(int kind) {
		return kind >= DRAWN && kind <= TORCH_TETHER;
	}

	/** Whether a pole of this kind exists only as long as its block does. */
	public static boolean isBlock(int kind) {
		return kind != DRAWN;
	}
}
