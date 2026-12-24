package com.aidandevelops.tetherline.render;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.util.Util;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;

import com.aidandevelops.tetherline.TetherlineConfig;

/**
 * The one small buffer the mod writes per frame, the {@code TetherFrame} block of {@code frame.glsl}. The waves use
 * their own clock because the game's shader clock follows the server's tick count, which jumps when a server lags.
 */
final class FrameUniforms implements AutoCloseable {
	static final String NAME = "TetherFrame";
	private static final int BYTES = new Std140SizeCalculator()
			.putMat4f().putVec3().putFloat().putFloat().putFloat().putFloat().putFloat().putFloat().align(16).get();

	private final GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "Tetherline frame",
			GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, BYTES);
	private final GpuBufferSlice slice = buffer.slice();
	private final TetherlineConfig config = TetherlineConfig.get();
	private double wavePhase;
	private long lastWriteNanos = Util.getNanos();

	/** Must run outside a render pass. */
	void write(Matrix4fc view) {
		long now = Util.getNanos();
		boolean wiggles = config.waveAnimation.inForce(config.style) == WaveAnimation.WIGGLE;
		wavePhase = RibbonWaves.advance(wavePhase, now - lastWriteNanos, config.waveSpeed,
				wiggles ? TetherLook.WIGGLE_ROUND : config.waveSpacing);
		lastWriteNanos = now;
		int color = config.tetherColor;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(slice, Std140Builder.onStack(stack, BYTES)
					.putMat4f(view)
					.putVec3((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F)
					.putFloat(config.ribbonWidth * config.style.lineWidth / 2.0F)
					.putFloat((float) wavePhase)
					.putFloat(config.waveSpacing)
					.putFloat(config.waves && !wiggles ? config.waveDepthPercent / 100.0F : 0.0F)
					.putFloat(config.waves && wiggles ? config.wiggleHeightCm / 100.0F : 0.0F)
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
