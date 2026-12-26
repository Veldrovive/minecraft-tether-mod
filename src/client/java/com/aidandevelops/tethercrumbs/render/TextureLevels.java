package com.aidandevelops.tethercrumbs.render;

/** Works out the smaller levels of a texture of any size. Pixels are 0xAARRGGBB, row by row. */
final class TextureLevels {
	private static final int CHANNELS = 3;

	private TextureLevels() {
	}

	/**
	 * How many levels there are: down to the one where the shorter side is a single texel. The game takes the size of a
	 * level as the full size shifted right, without a floor of one, so a level past that has no room to write to.
	 */
	static int count(int width, int height) {
		return Integer.SIZE - Integer.numberOfLeadingZeros(Math.min(width, height));
	}

	/** The width or height of a level, as the GPU has it. */
	static int size(int fullSize, int level) {
		return Math.max(fullSize >> level, 1);
	}

	/** @return a level, each texel the average of what it covers of the full image. Transparent pixels do not add colour. */
	static int[] shrink(int[] pixels, int width, int height, int level) {
		int levelWidth = size(width, level);
		int levelHeight = size(height, level);
		int[] result = new int[levelWidth * levelHeight];
		for (int y = 0; y < levelHeight; y++) {
			for (int x = 0; x < levelWidth; x++) {
				result[y * levelWidth + x] = average(pixels, width, (double) x * width / levelWidth,
						(double) (x + 1) * width / levelWidth, (double) y * height / levelHeight,
						(double) (y + 1) * height / levelHeight);
			}
		}
		return result;
	}

	/** Pixels that are only partly within the area count for that part. */
	private static int average(int[] pixels, int width, double left, double right, double top, double bottom) {
		double[] color = new double[CHANNELS];
		double alpha = 0.0;
		for (int y = (int) top; y < bottom; y++) {
			double rowShare = Math.min(y + 1, bottom) - Math.max(y, top);
			for (int x = (int) left; x < right; x++) {
				int pixel = pixels[y * width + x];
				double weight = rowShare * (Math.min(x + 1, right) - Math.max(x, left)) * (pixel >>> 24);
				alpha += weight;
				for (int i = 0; i < CHANNELS; i++) {
					color[i] += weight * (pixel >> 8 * i & 0xFF);
				}
			}
		}
		if (alpha == 0.0) {
			return 0;
		}
		int result = (int) Math.round(alpha / ((right - left) * (bottom - top))) << 24;
		for (int i = 0; i < CHANNELS; i++) {
			result |= (int) Math.round(color[i] / alpha) << 8 * i;
		}
		return result;
	}
}
