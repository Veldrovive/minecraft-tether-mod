package com.aidandevelops.tethercrumbs.render;

import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;

import com.aidandevelops.tethercrumbs.core.Marks;

/** Which dye each of the {@link Marks} is, and its colour. */
public final class MarkColors {
	private static final int[] RGB = new int[Marks.COLORS + 1];

	static {
		for (DyeColor dye : DyeColor.VALUES) {
			RGB[markOf(dye)] = CommonColors.TEXTURE_TINT_COLORS.pick(dye) & 0xFFFFFF;
		}
	}

	private MarkColors() {
	}

	public static int markOf(DyeColor dye) {
		return dye.getId() + 1;
	}

	/** As 0xRRGGBB, the colour the game gives to wool, beds and banners. */
	public static int rgb(int mark) {
		return RGB[mark];
	}
}
