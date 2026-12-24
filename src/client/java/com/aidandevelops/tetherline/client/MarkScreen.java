package com.aidandevelops.tetherline.client;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.core.Marks;
import com.aidandevelops.tetherline.render.MarkColors;

/**
 * The menu of colours to mark a pole with. The mark the pole has is framed, and the last colour used has a dot and is
 * chosen by the key that is named below.
 *
 * <p>The menu stands beside the crosshair, so that the pole stays in sight, and above the hotbar and the bars over it.
 */
final class MarkScreen extends Screen {
	private static final int COLUMNS = 4;
	private static final int SWATCH_SIZE = 20;
	private static final int GAP = 4;
	private static final int STEP = SWATCH_SIZE + GAP;
	private static final int GRID_WIDTH = COLUMNS * STEP - GAP;
	private static final int MARGIN = 8;
	private static final int LINE_HEIGHT = 10;
	private static final int BUTTON_HEIGHT = 20;
	static final int PANEL_WIDTH = GRID_WIDTH + 2 * MARGIN;
	private static final int GRID_TOP = MARGIN + LINE_HEIGHT + GAP;
	private static final int BUTTON_TOP = GRID_TOP + Marks.COLORS / COLUMNS * STEP + GAP;
	private static final int LAST_TOP = BUTTON_TOP + BUTTON_HEIGHT + 2 * GAP;
	/** From the crosshair, where there is room for it: past the pole and its flag. */
	static final int FROM_CROSSHAIR = 40;
	/** What the game draws at the lower edge: the hotbar, experience, health and food, armour and air. */
	static final int BARS_HEIGHT = 60;

	private static final int PANEL_COLOR = 0xD0101018;
	private static final int TEXT_COLOR = 0xFFE0E0E0;
	private static final int FRAME_COLOR = 0xFFFFFFFF;
	private static final int HIGHLIGHT_COLOR = 0xFFA0A0A0;
	private static final int DARK = 0xFF000000;

	private final int current;
	private final @Nullable DyeColor last;
	private final KeyMapping key;
	private final Consumer<@Nullable DyeColor> choice;
	/** The key that chooses the last colour, or nothing without one. In lines, because keys can have long names. */
	private List<FormattedCharSequence> lastLines = List.of();
	private int left;
	private int top;

	/**
	 * @param current the mark the pole has
	 * @param last the last colour used, if any
	 * @param key chooses that one
	 * @param choice called with the colour chosen, or null for no mark; not at all if the menu is left
	 */
	MarkScreen(int current, @Nullable DyeColor last, KeyMapping key, Consumer<@Nullable DyeColor> choice) {
		super(Component.translatable("tetherline.mark.title"));
		this.current = current;
		this.last = last;
		this.key = key;
		this.choice = choice;
	}

	private static Component nameOf(DyeColor color) {
		return Component.translatable("color.minecraft." + color.getName());
	}

	@Override
	protected void init() {
		if (last != null) {
			lastLines = font.split(Component.translatable("tetherline.mark.last", key.getTranslatedKeyMessage()), GRID_WIDTH);
		}
		left = left(width);
		top = top(height, panelHeight(lastLines.size()));
		int gridLeft = left + MARGIN;
		for (DyeColor color : DyeColor.VALUES) {
			int place = color.getId();
			addRenderableWidget(new Swatch(gridLeft + place % COLUMNS * STEP, top + GRID_TOP + place / COLUMNS * STEP, color));
		}
		addRenderableWidget(Button.builder(Component.translatable("tetherline.mark.none"), button -> choose(null))
				.bounds(gridLeft, top + BUTTON_TOP, GRID_WIDTH, BUTTON_HEIGHT).build());
	}

	static int left(int screenWidth) {
		return Math.max(0, Math.min(screenWidth / 2 + FROM_CROSSHAIR, screenWidth - PANEL_WIDTH));
	}

	/** Around the middle if that is clear of the bars, else as low as they allow. */
	static int top(int screenHeight, int panelHeight) {
		return Math.max(0, Math.min((screenHeight - panelHeight) / 2, screenHeight - BARS_HEIGHT - panelHeight));
	}

	static int panelHeight(int linesBelow) {
		return linesBelow == 0 ? BUTTON_TOP + BUTTON_HEIGHT + MARGIN : LAST_TOP + linesBelow * LINE_HEIGHT + GAP;
	}

	private void choose(@Nullable DyeColor color) {
		onClose();
		choice.accept(color);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!key.matches(event)) {
			return super.keyPressed(event);
		}
		// The key that opened the menu may still be held down.
		if (!event.repeat()) {
			chooseLast();
		}
		return true;
	}

	/** The key can be bound to a mouse button. */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (!key.matchesMouse(event)) {
			return false;
		}
		chooseLast();
		return true;
	}

	private void chooseLast() {
		if (last != null) {
			choose(last);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Without the game's blur, so that the pole can be seen. */
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		graphics.fill(left, top, left + PANEL_WIDTH, top + panelHeight(lastLines.size()), PANEL_COLOR);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int middle = left + PANEL_WIDTH / 2;
		graphics.centeredText(font, title, middle, top + MARGIN, TEXT_COLOR);
		for (int line = 0; line < lastLines.size(); line++) {
			graphics.centeredText(font, lastLines.get(line), middle, top + LAST_TOP + line * LINE_HEIGHT, TEXT_COLOR);
		}
	}

	private final class Swatch extends AbstractButton {
		private final DyeColor color;

		Swatch(int x, int y, DyeColor color) {
			super(x, y, SWATCH_SIZE, SWATCH_SIZE, nameOf(color));
			this.color = color;
			setTooltip(Tooltip.create(nameOf(color)));
		}

		@Override
		public void onPress(InputWithModifiers input) {
			choose(color);
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor graphics) {
			int mark = MarkColors.markOf(color);
			if (mark == current || isHighlighted()) {
				graphics.fill(getX() - 2, getY() - 2, getRight() + 2, getBottom() + 2,
						mark == current ? FRAME_COLOR : HIGHLIGHT_COLOR);
			}
			graphics.fill(getX() - 1, getY() - 1, getRight() + 1, getBottom() + 1, DARK);
			graphics.fill(getX(), getY(), getRight(), getBottom(), ARGB.opaque(MarkColors.rgb(mark)));
			if (color == last) {
				int middleX = getX() + SWATCH_SIZE / 2;
				int middleY = getY() + SWATCH_SIZE / 2;
				graphics.fill(middleX - 4, middleY - 4, middleX + 4, middleY + 4, DARK);
				graphics.fill(middleX - 3, middleY - 3, middleX + 3, middleY + 3, FRAME_COLOR);
			}
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}
}
