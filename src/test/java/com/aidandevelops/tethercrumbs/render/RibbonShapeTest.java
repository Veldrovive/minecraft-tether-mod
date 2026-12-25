package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import java.util.function.DoubleToIntFunction;

import net.minecraft.util.LightCoordsUtil;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.TetherSet;

/** A ribbon is written joint by joint; here each corner is worked out on its own, and the two must agree to the last bit. */
class RibbonShapeTest {
	private static final int START = 12;

	private static ByteBuffer buffer(int segments) {
		ByteBuffer out = ByteBuffer.allocate(START + segments * 4 * RibbonShape.VERTEX_BYTES).order(ByteOrder.nativeOrder());
		return out.position(START);
	}

	private static void cornerByCorner(ByteBuffer out, int segments, double[] from, double fromDistance, double fromHops,
			double[] to, double toDistance, double toHops, int droopPercent, DoubleToIntFunction light) {
		double dx = to[0] - from[0];
		double dy = to[1] - from[1];
		double dz = to[2] - from[2];
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double sag = RibbonCurve.sag(length, droopPercent);
		double fold = RibbonWaves.fold(fromDistance, toDistance, length);
		for (int corner = 0; corner < segments * 4; corner++) {
			int joint = corner / 4 + (corner % 4 >= 2 ? 1 : 0);
			double t = (double) joint / segments;
			double slope = dy + RibbonCurve.slope(sag, t);
			double tangentLength = Math.sqrt(dx * dx + slope * slope + dz * dz);
			out.putFloat((float) (from[0] + dx * t));
			out.putFloat((float) (from[1] + dy * t + RibbonCurve.offset(sag, t)));
			out.putFloat((float) (from[2] + dz * t));
			out.put((byte) Math.round(dx / tangentLength * 127.0F));
			out.put((byte) Math.round(slope / tangentLength * 127.0F));
			out.put((byte) Math.round(dz / tangentLength * 127.0F));
			out.put((byte) (corner % 4 == 1 || corner % 4 == 2 ? 127 : -127));
			out.putFloat((float) RibbonWaves.pathDistance(fromDistance, toDistance, length, length * t));
			out.putFloat((float) RibbonWaves.hopDistance(fromHops, toHops, fold, t));
			LightSource.writeBytes(out, light.applyAsInt(t));
			out.putShort((short) Math.round(RibbonWaves.hopDirection(fold, t) * 32767.0F));
			out.putShort((short) Math.round(t * 65535.0F));
			out.putShort((short) Math.round(Math.clamp(length / RibbonShape.MAX_LENGTH, 0.0, 1.0) * 65535.0F));
		}
	}

	private static double distance(Random random) {
		return random.nextInt(4) == 0 ? TetherSet.UNREACHABLE : random.nextDouble() * 100;
	}

	@Test
	void everyCornerIsAsIfItWereWrittenAlone() {
		Random random = new Random(11);
		for (int i = 0; i < 5_000; i++) {
			double[] from = {random.nextDouble() * 32, random.nextDouble() * 32, random.nextDouble() * 32};
			double[] to = {random.nextDouble() * 40, random.nextDouble() * 40, random.nextDouble() * 40};
			int segments = 1 + random.nextInt(TetherLook.MAX_SEGMENTS);
			double fromDistance = distance(random);
			double toDistance = distance(random);
			int droop = random.nextInt(9);
			DoubleToIntFunction light = t -> LightCoordsUtil.smoothPack((int) (t * 240), (int) (240 - t * 200));
			ByteBuffer expected = buffer(segments);
			cornerByCorner(expected, segments, from, fromDistance, 3, to, toDistance, 4, droop, light);
			ByteBuffer actual = buffer(segments);
			RibbonShape.write(actual, segments, from[0], from[1], from[2], fromDistance, 3, to[0], to[1], to[2], toDistance, 4,
					droop, light);
			assertEquals(expected.position(), actual.position());
			assertEquals(expected.flip(), actual.flip());
		}
	}
}
