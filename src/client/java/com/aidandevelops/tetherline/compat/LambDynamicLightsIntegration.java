package com.aidandevelops.tetherline.compat;

import java.util.HashMap;
import java.util.Map;

import dev.lambdaurora.lambdynlights.api.DynamicLightsContext;
import dev.lambdaurora.lambdynlights.api.DynamicLightsInitializer;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehavior;
import dev.lambdaurora.lambdynlights.api.behavior.DynamicLightBehaviorManager;
import net.minecraft.core.BlockPos;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.client.PoleLight;
import com.aidandevelops.tetherline.client.PoleLighting;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * LambDynamicLights' entrypoint. Only LambDynamicLights loads this class, the only one that refers to it, so the mod
 * runs without it.
 */
public final class LambDynamicLightsIntegration implements DynamicLightsInitializer {
	@Override
	public void onInitializeDynamicLights(DynamicLightsContext context) {
		TetherlineClient.poleLighting().connect(new Engine(context.dynamicLightBehaviorManager()));
		Tetherline.LOGGER.info("Tetherline registered with LambDynamicLights");
	}

	/** Game thread only. */
	private static final class Engine implements PoleLighting.LightEngine {
		private final DynamicLightBehaviorManager manager;
		private final Map<PoleLight, Behavior> behaviors = new HashMap<>();

		Engine(DynamicLightBehaviorManager manager) {
			this.manager = manager;
		}

		@Override
		public void add(PoleLight light) {
			Behavior behavior = new Behavior(light);
			behaviors.put(light, behavior);
			manager.add(behavior);
		}

		@Override
		public void remove(PoleLight light) {
			manager.remove(behaviors.remove(light));
		}
	}

	/**
	 * A light at a pole's head. It never changes: a pole that does gets a new one. The threads that mesh the world ask
	 * for the light level, the game thread asks for the rest.
	 */
	private static final class Behavior implements DynamicLightBehavior {
		private final double x;
		private final double y;
		private final double z;
		private final int brightness;
		private final BoundingBox box;
		private boolean seen;

		Behavior(PoleLight light) {
			x = light.blockX() + 0.5;
			y = light.ySixteenths() / 16.0 + TetherSet.HEAD_HEIGHT;
			z = light.blockZ() + 0.5;
			brightness = light.brightness();
			// The source alone, not the space it lights: LambDynamicLights adds the reach of the brightest light.
			BlockPos block = BlockPos.containing(x, y, z);
			box = new BoundingBox(block.getX(), block.getY(), block.getZ(), block.getX() + 1, block.getY() + 1,
					block.getZ() + 1);
		}

		/** As the lights of LambDynamicLights itself: falls off with the straight distance, and through walls. */
		@Override
		public double lightAtPos(BlockPos pos, double falloffRatio) {
			double dx = pos.getX() + 0.5 - x;
			double dy = pos.getY() + 0.5 - y;
			double dz = pos.getZ() + 0.5 - z;
			return brightness - Math.sqrt(dx * dx + dy * dy + dz * dz) * falloffRatio;
		}

		@Override
		public BoundingBox getBoundingBox() {
			return box;
		}

		/**
		 * True once. LambDynamicLights redraws the world around a new light by itself, but only if it is that light's turn
		 * in the very tick it was added, and lights behind the camera get few turns. The others would stay invisible.
		 */
		@Override
		public boolean hasChanged() {
			boolean first = !seen;
			seen = true;
			return first;
		}
	}
}
