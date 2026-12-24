package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.lwjgl.system.MemoryStack;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * The ribbon from the pole the player is connected to, to the player's waist. It moves with the player, so unlike the
 * cells' meshes it is written anew every frame, into one small buffer that is reused.
 */
final class PlayerRibbon implements AutoCloseable {
	private static final int VERTICES_START = CellGeometry.ORIGIN_BYTES;
	private static final int BYTES = VERTICES_START + RibbonShape.MAX_VERTICES * RibbonShape.VERTEX_BYTES;

	private final GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "Tetherline player ribbon",
			GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, BYTES);
	private final GpuBufferSlice whole = buffer.slice();
	final GpuBufferSlice origin = buffer.slice(0, CellGeometry.ORIGIN_BYTES);
	final GpuBufferSlice vertices = buffer.slice(VERTICES_START, BYTES - VERTICES_START);
	/** How much there is to draw in this frame: 0 without a connection. */
	int indices;

	private boolean connected;
	private double headX;
	private double headY;
	private double headZ;
	private double pathDistance;
	private int hops;
	private int lightAtPole;
	private int lightAtPlayer;

	/**
	 * @param pathDistance that of the pole, from which the distance goes on toward the player
	 * @param hops those of the pole, likewise
	 * @param light asked now, for both ends, and not again every frame: whoever connects does so a few times a second
	 */
	void connect(double headX, double headY, double headZ, double pathDistance, int hops, LightSource light) {
		connected = true;
		this.headX = headX;
		this.headY = headY;
		this.headZ = headZ;
		this.pathDistance = pathDistance;
		this.hops = hops;
		lightAtPole = light.at(headX, headY, headZ);
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			lightAtPlayer = light.at(player.getX(), player.getY() + waistHeight(player), player.getZ());
		}
	}

	void disconnect() {
		connected = false;
	}

	/** Must run outside a render pass. */
	void write() {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (!connected || player == null) {
			indices = 0;
			return;
		}
		// As the game places the player's own model in this frame.
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		double waistX = Mth.lerp(partialTick, player.xo, player.getX());
		double waistY = Mth.lerp(partialTick, player.yo, player.getY()) + waistHeight(player);
		double waistZ = Mth.lerp(partialTick, player.zo, player.getZ());

		int originX = Mth.floor(headX);
		int originY = Mth.floor(headY);
		int originZ = Mth.floor(headZ);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			ByteBuffer data = stack.malloc(BYTES);
			data.putInt(originX).putInt(originY).putInt(originZ);
			// Only the way through the pole leads to an anchor.
			RibbonShape.write(data, headX - originX, headY - originY, headZ - originZ, pathDistance, hops,
					waistX - originX, waistY - originY, waistZ - originZ, TetherSet.UNREACHABLE, 0,
					TetherlineConfig.get().droopPercent, t -> LightSource.between(t, lightAtPole, lightAtPlayer));
			indices = CellMesh.indices((data.position() - VERTICES_START) / RibbonShape.VERTEX_BYTES);
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(whole, data.flip());
		}
	}

	/** Above the feet. */
	private static double waistHeight(LocalPlayer player) {
		return player.getBbHeight() * TetherLook.WAIST_HEIGHT;
	}

	@Override
	public void close() {
		buffer.close();
	}
}
