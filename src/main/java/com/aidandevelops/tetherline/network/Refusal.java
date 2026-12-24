package com.aidandevelops.tetherline.network;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** Why a server did not do what a player asked for. */
public enum Refusal {
	TOO_CLOSE,
	TOO_MANY,
	NOT_YOURS,
	OUT_OF_REACH,
	/** Someone else was faster. */
	GONE,
	UPLOAD_TOO_LARGE,
	UPLOAD_UNREADABLE;

	/** To be shown to the player. */
	public Component message() {
		return Component.translatable("tetherline.message." + name().toLowerCase(Locale.ROOT));
	}
}
