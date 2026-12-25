package com.aidandevelops.tethercrumbs.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.render.TetherLook;

/** An anchor pole, drawn the way the spool is and in the spool's place, that can be pressed. */
final class AnchorButton extends AbstractButton {
	private static final int HIGHLIGHTED_OUTLINE_COLOR = 0xFFFFFF;

	private final SpoolPlace place;
	private final Runnable action;

	AnchorButton(SpoolPlace place, Component name, Runnable action) {
		int left = place.left() / place.guiScale();
		int top = place.top() / place.guiScale();
		// Widgets are whole GUI pixels large, the drawing need not be: all of it can be pressed.
		int right = Mth.positiveCeilDiv(place.left() + SpoolPlace.WIDTH * place.unit(), place.guiScale());
		int bottom = Mth.positiveCeilDiv(place.top() + SpoolPlace.HEIGHT * place.unit(), place.guiScale());
		super(left, top, right - left, bottom - top, name);
		this.place = place;
		this.action = action;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		action.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics) {
		place.push(graphics);
		// First every part's edge and then the parts, so that no edge runs across another part.
		int outline = ARGB.opaque(isHighlighted() ? HIGHLIGHTED_OUTLINE_COLOR : TetherLook.SPOOL_OUTLINE_COLOR);
		drawParts(graphics::fill, 1, outline, outline, outline);
		int gold = ARGB.opaque(TetherCrumbsConfig.get().anchorColor);
		drawParts(graphics::fill, 0, gold, ARGB.scaleRGB(gold, 0.7F), ARGB.opaque(TetherLook.POST_COLOR));
		graphics.pose().popMatrix();
	}

	/** The pole of the world, as far as 12 by 14 squares allow. {@code grow} is added on all sides. */
	private void drawParts(SpoolPlace.Canvas canvas, int grow, int gold, int shadedGold, int post) {
		// The mast and its tip, the head with its band and its wider foot, and the post.
		place.fill(canvas, 5 - grow, 1 - grow, 7 + grow, 3 + grow, gold);
		place.fill(canvas, 5 - grow, 3 - grow, 7 + grow, 4 + grow, post);
		place.fill(canvas, 3 - grow, 4 - grow, 9 + grow, 5 + grow, post);
		place.fill(canvas, 3 - grow, 5 - grow, 9 + grow, 7 + grow, gold);
		place.fill(canvas, 3 - grow, 7 - grow, 9 + grow, 8 + grow, shadedGold);
		place.fill(canvas, 2 - grow, 8 - grow, 10 + grow, 9 + grow, post);
		place.fill(canvas, 5 - grow, 9 - grow, 7 + grow, 13 + grow, post);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
