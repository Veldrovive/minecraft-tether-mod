package com.aidandevelops.tethercrumbs.network;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** Why a server did not do what a player asked for. */
public enum Refusal {
	TOO_CLOSE,
	TOO_MANY,
	NOT_YOURS,
	OUT_OF_REACH,
	/** There is nothing to fix a pole to where one was to be placed. */
	NO_SURFACE,
	/** Someone else was faster. */
	GONE,
	UPLOAD_TOO_LARGE,
	UPLOAD_UNREADABLE;

	/** To be shown to the player. */
	public Component message() {
		return Component.translatable("tethercrumbs.message." + name().toLowerCase(Locale.ROOT));
	}
}
