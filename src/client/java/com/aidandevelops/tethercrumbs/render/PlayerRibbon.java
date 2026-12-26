package com.aidandevelops.tethercrumbs.render;

import java.nio.ByteBuffer;
import java.util.function.DoubleToIntFunction;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.SightTest;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * The ribbon from the lines of the pole the player is connected to, to the player's waist. It moves with the player, so
 * unlike the cells' meshes it is written anew in every frame in which it has moved, into one small buffer that is reused.
 */
final class PlayerRibbon implements AutoCloseable {
	private static final int VERTICES_START = CellGeometry.ORIGIN_BYTES;
	private static final int BYTES = VERTICES_START + RibbonShape.MAX_VERTICES * RibbonShape.VERTEX_BYTES;

	private final GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "Tether Crumbs player ribbon",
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
	/** What is in the buffer, and what would be in it if it were written now. */
	private Shape written = new Shape();
	private Shape wanted = new Shape();
	/** Made once, because a new one in every frame would be garbage. */
	private final Runnable writeWanted = this::writeWanted;
	private final DoubleToIntFunction lightAlong = t -> LightSource.between(t, wanted.lightAtLine, wanted.lightAtPlayer);
	private ByteBuffer out;

	/** All that a ribbon is made from. The ends are in the world. */
	private static final class Shape {
		/** Not a number at first, which is equal to nothing. */
		double lineX = Double.NaN;
		double lineY;
		double lineZ;
		double pathDistance;
		double hopDistance;
		double waistX;
		double waistY;
		double waistZ;
		int droopPercent;
		int lightAtLine;
		int lightAtPlayer;

		boolean isSameAs(Shape other) {
			return lineX == other.lineX && lineY == other.lineY && lineZ == other.lineZ
					&& pathDistance == other.pathDistance && hopDistance == other.hopDistance
					&& waistX == other.waistX && waistY == other.waistY && waistZ == other.waistZ
					&& droopPercent == other.droopPercent
					&& lightAtLine == other.lightAtLine && lightAtPlayer == other.lightAtPlayer;
		}

		int segments() {
			return RibbonCurve.segments(Math.sqrt(Mth.lengthSquared(waistX - lineX, waistY - lineY, waistZ - lineZ)));
		}
	}

	PlayerRibbon(MeshGuard guard) {
		this.guard = guard;
	}

	/**
	 * @param sight for the points of the pole's lines, asked at most {@code rays} times
	 * @param light asked now, for both ends, and not again every frame: whoever connects does so again and again
	 * @return as {@link LineAttachment#connect}
	 */
	boolean connect(TetherSet tethers, int poleId, LocalPlayer player, SightTest sight, int rays, LightSource light) {
		connected = true;
		double waistY = player.getY() + waistHeight(player);
		boolean undecided = attachment.connect(tethers, poleId, player.getX(), waistY, player.getZ(), sight, rays);
		lightAtLine = attachment.light(light, player.getX(), waistY, player.getZ());
		lightAtPlayer = light.at(player.getX(), waistY, player.getZ());
		return undecided;
	}

	void disconnect() {
		connected = false;
		indices = 0;
		attachment.disconnect();
	}

	boolean isConnected() {
		return connected;
	}

	/** Where the ribbon met a line or a pole in the last frame, or null if there was none. */
	@Nullable Vec3 end() {
		return indices > 0 ? new Vec3(attachment.x, attachment.y, attachment.z) : null;
	}

	/**
	 * Must run outside a render pass. Writes nothing if the ribbon is as it was in the last frame, as when the player and the
	 * line both keep still.
	 *
	 * @param wiggleHeight as the lines have it in this frame, like the phase
	 * @param now as from {@link WorldClock#playerNanos}
	 */
	void write(double wiggleHeight, double wigglePhase, long now) {
		indices = 0;
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (!connected || player == null) {
			return;
		}
		// As the game places the player's own model in this frame.
		float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		wanted.waistX = Mth.lerp(partialTick, player.xo, player.getX());
		wanted.waistY = Mth.lerp(partialTick, player.yo, player.getY()) + waistHeight(player);
		wanted.waistZ = Mth.lerp(partialTick, player.zo, player.getZ());

		TetherCrumbsConfig config = TetherCrumbsConfig.get();
		attachment.follow(wanted.waistX, wanted.waistY, wanted.waistZ, config.droopPercent, wiggleHeight, config.wiggleLength,
				wigglePhase, now);
		wanted.lineX = attachment.x;
		wanted.lineY = attachment.y;
		wanted.lineZ = attachment.z;
		wanted.pathDistance = attachment.pathDistance;
		wanted.hopDistance = attachment.hopDistance;
		wanted.droopPercent = config.droopPercent;
		wanted.lightAtLine = lightAtLine;
		wanted.lightAtPlayer = lightAtPlayer;
		if (wanted.isSameAs(written) || upload()) {
			indices = CellMesh.indices(RibbonShape.vertices(written.segments()));
		}
	}

	/** @return whether what is wanted is in the buffer now */
	private boolean upload() {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			out = stack.malloc(BYTES);
			if (!guard.writePlayerRibbon(writeWanted)) {
				return false;
			}
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(whole, out.flip());
		} finally {
			out = null;
		}
		Shape before = written;
		written = wanted;
		wanted = before;
		return true;
	}

	private void writeWanted() {
		int originX = Mth.floor(wanted.lineX);
		int originY = Mth.floor(wanted.lineY);
		int originZ = Mth.floor(wanted.lineZ);
		out.putInt(originX).putInt(originY).putInt(originZ);
		// Only the way by the line leads to an anchor.
		RibbonShape.write(out, wanted.segments(), wanted.lineX - originX, wanted.lineY - originY, wanted.lineZ - originZ,
				wanted.pathDistance, wanted.hopDistance, wanted.waistX - originX, wanted.waistY - originY,
				wanted.waistZ - originZ, TetherSet.UNREACHABLE, 0, wanted.droopPercent, lightAlong);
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
