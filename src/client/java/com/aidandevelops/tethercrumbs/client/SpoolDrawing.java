package com.aidandevelops.tethercrumbs.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.render.TetherLook;

/**
 * Rectangles of one colour each that are handed to the game as one thing to draw, and as the same one again in the next
 * frame if they have not changed. Given to {@link GuiGraphicsExtractor#fill} one by one, each would be several new objects in
 * every frame. Must not be added to once it was submitted: the game reads it later.
 */
final class SpoolDrawing implements GuiElementRenderState, SpoolPlace.Canvas {
	private static final int INTS_PER_RECTANGLE = 5;

	private final Matrix3x2fc pose;
	private final @Nullable ScreenRectangle scissorArea;
	/** Left, top, right, bottom and colour of each, in the order they are drawn. */
	private final IntArrayList rectangles = new IntArrayList();
	private int left = Integer.MAX_VALUE;
	private int top = Integer.MAX_VALUE;
	private int right = Integer.MIN_VALUE;
	private int bottom = Integer.MIN_VALUE;
	private @Nullable ScreenRectangle bounds;

	private final boolean greyed;

	/**
	 * For what is drawn with the graphics as they are now.
	 *
	 * @param greyed whether to take most of the colour out of all that is drawn
	 */
	SpoolDrawing(GuiGraphicsExtractor graphics, boolean greyed) {
		this.greyed = greyed;
		pose = new Matrix3x2f(graphics.pose());
		scissorArea = graphics.scissorStack.peek();
	}

	@Override
	public void fill(int x0, int y0, int x1, int y1, int color) {
		int fromX = Math.min(x0, x1);
		int fromY = Math.min(y0, y1);
		int toX = Math.max(x0, x1);
		int toY = Math.max(y0, y1);
		rectangles.add(fromX);
		rectangles.add(fromY);
		rectangles.add(toX);
		rectangles.add(toY);
		rectangles.add(greyed ? TetherLook.greyed(color) : color);
		left = Math.min(left, fromX);
		top = Math.min(top, fromY);
		right = Math.max(right, toX);
		bottom = Math.max(bottom, toY);
	}

	/** Whether the graphics are still as they were when this was made. */
	boolean fits(GuiGraphicsExtractor graphics) {
		ScreenRectangle scissor = graphics.scissorStack.peek();
		return pose.equals(graphics.pose()) && (scissor == null ? scissorArea == null : scissor.equals(scissorArea));
	}

	/** Has it drawn in this frame. */
	void submit(GuiGraphicsExtractor graphics) {
		if (bounds == null) {
			ScreenRectangle all = new ScreenRectangle(left, top, right - left, bottom - top).transformMaxBounds(pose);
			bounds = scissorArea == null ? all : scissorArea.intersection(all);
		}
		graphics.guiRenderState.addGuiElement(this);
	}

	@Override
	public void buildVertices(VertexConsumer vertices) {
		for (int i = 0; i < rectangles.size(); i += INTS_PER_RECTANGLE) {
			int x0 = rectangles.getInt(i);
			int y0 = rectangles.getInt(i + 1);
			int x1 = rectangles.getInt(i + 2);
			int y1 = rectangles.getInt(i + 3);
			int color = rectangles.getInt(i + 4);
			// The same corners first as the game's own rectangles.
			vertices.addVertexWith2DPose(pose, x1, y1).setColor(color);
			vertices.addVertexWith2DPose(pose, x1, y0).setColor(color);
			vertices.addVertexWith2DPose(pose, x0, y0).setColor(color);
			vertices.addVertexWith2DPose(pose, x0, y1).setColor(color);
		}
	}

	@Override
	public GuiPipeline pipeline() {
		return GuiPipeline.DEFAULT;
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.noTexture();
	}

	@Override
	public @Nullable ScreenRectangle scissorArea() {
		return scissorArea;
	}

	@Override
	public @Nullable ScreenRectangle bounds() {
		return bounds;
	}
}
