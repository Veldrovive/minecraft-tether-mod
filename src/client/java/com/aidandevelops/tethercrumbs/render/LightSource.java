package com.aidandevelops.tethercrumbs.render;

import java.nio.ByteBuffer;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndLightGetter;

/**
 * Tells how bright it is somewhere, for poles and lines that the world's light falls on. Light is packed the way the
 * game does: block light and sky light, which its lightmap texture turns into a colour by the time of day, the
 * brightness setting and night vision.
 */
@FunctionalInterface
public interface LightSource {
	/** For styles that are not lit, whose shaders do not look at the light. */
	LightSource NONE = (x, y, z) -> 0;

	/** Packed light at a place in the world. */
	int at(double x, double y, double z);

	/** The light on the blocks of a level, with that of dynamic lights if a mod adds them. */
	static LightSource of(BlockAndLightGetter level) {
		BlockPos.MutableBlockPos block = new BlockPos.MutableBlockPos();
		return (x, y, z) -> LightCoordsUtil.getLightCoords(level, block.set(x, y, z));
	}

	/** Packed light between two places, {@code t} from 0 to 1 on the way. */
	static int between(double t, int from, int to) {
		return LightCoordsUtil.smoothPack(
				(int) Mth.lerp(t, LightCoordsUtil.smoothBlock(from), LightCoordsUtil.smoothBlock(to)),
				(int) Mth.lerp(t, LightCoordsUtil.smoothSky(from), LightCoordsUtil.smoothSky(to)));
	}

	/** Writes packed light as the vertex attribute the lightmap is looked up with (2 shorts). */
	static void write(ByteBuffer out, int light) {
		out.putShort((short) LightCoordsUtil.smoothBlock(light)).putShort((short) LightCoordsUtil.smoothSky(light));
	}

	/** The same in 2 bytes, which is how the game's terrain has it. */
	static void writeBytes(ByteBuffer out, int light) {
		out.put((byte) LightCoordsUtil.smoothBlock(light)).put((byte) LightCoordsUtil.smoothSky(light));
	}
}
