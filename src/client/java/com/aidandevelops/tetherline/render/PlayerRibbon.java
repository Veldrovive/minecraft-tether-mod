package com.aidandevelops.tetherline.render;

import java.nio.ByteBuffer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.SightTest;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * The ribbon from the lines of the pole the player is connected to, to the player's waist. It moves with the player, so
 * unlike the cells' meshes it is written anew every frame, into one small buffer that is reused.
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

	private final MeshGuard guard;
	private boolean connected;
	private final LineAttachment attachment = new LineAttachment();
	private int lightAtLine;
	private int lightAtPlayer;

	PlayerRibbon(MeshGuard guard) {
		this.guard = guard;
	}

	/**
	 * @param sight for the points of the pole's lines, asked at most {@code rays} times
	 * @param light asked now, for both ends, and not again every frame: whoever connects does so a few times a second
	 */
	void connect(TetherSet tethers, int poleId, LocalPlayer player, SightTest sight, int rays, LightSource light) {
		connected = true;
		double waistY = player.getY() + waistHeight(player);
		attachment.connect(tethers, poleId, player.getX(), waistY, player.getZ(), sight, rays);
		lightAtLine = attachment.light(light, player.getX(), waistY, player.getZ());
		lightAtPlayer = light.at(player.getX(), waistY, player.getZ());
	}

	void disconnect() {
		connected = false;
		attachment.disconnect();
	}

	/** Where the ribbon met a line or a pole in the last frame, or null if there was none. */
	@Nullable Vec3 end() {
		return indices > 0 ? new Vec3(attachment.x, attachment.y, attachment.z) : null;
	}

	/**
	 * Must run outside a render pass.
	 *
	 * @param wiggleHeight as the lines have it in this frame, like the phase
	 */
	void write(double wiggleHeight, double wigglePhase) {
		indices = 0;
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (!connected || player == null) {
			return;
		}
		// As the game places the player's own model in this frame.
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		double waistX = Mth.lerp(partialTick, player.xo, player.getX());
		double waistY = Mth.lerp(partialTick, player.yo, player.getY()) + waistHeight(player);
		double waistZ = Mth.lerp(partialTick, player.zo, player.getZ());

		TetherlineConfig config = TetherlineConfig.get();
		attachment.follow(waistX, waistY, waistZ, config.droopPercent, wiggleHeight, config.wiggleLength, wigglePhase,
				Util.getNanos());
		int originX = Mth.floor(attachment.x);
		int originY = Mth.floor(attachment.y);
		int originZ = Mth.floor(attachment.z);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			ByteBuffer data = stack.malloc(BYTES);
			data.putInt(originX).putInt(originY).putInt(originZ);
			int segments = RibbonCurve.segments(Math.sqrt(Mth.lengthSquared(waistX - attachment.x, waistY - attachment.y,
					waistZ - attachment.z)));
			// Only the way by the line leads to an anchor.
			if (!guard.writePlayerRibbon(() -> RibbonShape.write(data, segments,
					attachment.x - originX, attachment.y - originY, attachment.z - originZ,
					attachment.pathDistance, attachment.hopDistance,
					waistX - originX, waistY - originY, waistZ - originZ, TetherSet.UNREACHABLE, 0,
					config.droopPercent, t -> LightSource.between(t, lightAtLine, lightAtPlayer)))) {
				return;
			}
			indices = CellMesh.indices(RibbonShape.vertices(segments));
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
