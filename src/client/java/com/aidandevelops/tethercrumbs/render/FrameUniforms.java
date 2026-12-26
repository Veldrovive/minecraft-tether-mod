package com.aidandevelops.tethercrumbs.render;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

/**
 * The one small buffer the mod writes per frame, the {@code TetherFrame} block of {@code frame.glsl}. The waves go
 * by the {@link WorldClock}, not by the game's shader clock, which follows the server's tick count and jumps when a server
 * lags.
 */
final class FrameUniforms implements AutoCloseable {
	static final String NAME = "TetherFrame";
	private static final int BYTES = new Std140SizeCalculator()
			.putMat4f().putVec3().putFloat().putFloat().putFloat().putFloat().putFloat().putFloat().putFloat().align(16).get();

	private final GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "Tether Crumbs frame",
			GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, BYTES);
	private final GpuBufferSlice slice = buffer.slice();
	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final WaveClock clock = new WaveClock();
	private double lastSeconds;

	/**
	 * Moves the waves on to where they are in the frame that begins.
	 *
	 * @param seconds as from {@link WorldClock#seconds}
	 */
	void advanceWaves(double seconds) {
		clock.advance(seconds - lastSeconds, config);
		lastSeconds = seconds;
	}

	double wigglePhase() {
		return clock.wigglePhase();
	}

	/** In blocks; 0 while the lines do not wiggle. */
	float wiggleHeight() {
		return config.waves && config.waveAnimation.wiggles(config.style) ? config.wiggleHeightCm / 100.0F : 0.0F;
	}

	/** Must run outside a render pass. */
	void write(Matrix4fc view) {
		boolean dims = config.waves && config.waveAnimation.dims(config.style);
		int color = config.tetherColor;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(slice, Std140Builder.onStack(stack, BYTES)
					.putMat4f(view)
					.putVec3((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F)
					.putFloat(config.ribbonWidth * config.style.lineWidth / 2.0F)
					.putFloat((float) clock.dimmingPhase())
					.putFloat(config.waveSpacing)
					.putFloat(dims ? config.waveDepthPercent / 100.0F : 0.0F)
					.putFloat((float) clock.wigglePhase())
					.putFloat(wiggleHeight())
					.putFloat(config.wiggleLength)
					.get());
		}
	}

	GpuBufferSlice slice() {
		return slice;
	}

	@Override
	public void close() {
		buffer.close();
	}
}
