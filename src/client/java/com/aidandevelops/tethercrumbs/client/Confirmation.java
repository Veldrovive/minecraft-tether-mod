package com.aidandevelops.tethercrumbs.client;

import org.jspecify.annotations.Nullable;

/** Lets something happen only when it is asked for twice in a row within a short time. */
final class Confirmation {
	static final long TIMEOUT_MILLIS = 10_000;

	private @Nullable Object pending;
	private long askedAtMillis;

	/** @return whether this repeats the last request in time; if not, the request now waits to be repeated */
	boolean confirm(Object request, long nowMillis) {
		if (request.equals(pending) && nowMillis - askedAtMillis <= TIMEOUT_MILLIS) {
			pending = null;
			return true;
		}
		pending = request;
		askedAtMillis = nowMillis;
		return false;
	}
}
