package com.aidandevelops.tethercrumbs.config;

/** The values a setting can have. Floats hold the whole numbers among them exactly. */
public record Range(float min, float max, float step) {
	public int clamp(int value) {
		return Math.clamp(value, (int) min, (int) max);
	}

	public float clamp(float value, float fallback) {
		return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
	}
}
