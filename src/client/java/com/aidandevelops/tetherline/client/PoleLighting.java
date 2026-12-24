package com.aidandevelops.tetherline.client;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * Keeps the poles around the player lit: works out a few times a second which ones should be, and at once when tethers
 * or settings changed, and passes on only the differences. Does nothing without a mod that makes the light. Game thread
 * only.
 */
public final class PoleLighting {
	private static final int TICKS_BETWEEN_CHECKS = 5;

	/** What makes the light. */
	public interface LightEngine {
		void add(PoleLight light);

		/** Does nothing if the engine has already let go of the light by itself. */
		void remove(PoleLight light);
	}

	private final Set<PoleLight> lit = new HashSet<>();
	private @Nullable LightEngine engine;
	private int ticksSinceCheck;
	/** The set and its version at the last check. */
	private @Nullable TetherSet checkedSet;
	private long checkedVersion;

	/** May come before or after the mod's own start: which one the game does first is not known. */
	public void connect(LightEngine lightEngine) {
		engine = lightEngine;
	}

	public int litPoles() {
		return lit.size();
	}

	/** At the next tick, because something else than the tethers changed. */
	public void checkSoon() {
		ticksSinceCheck = TICKS_BETWEEN_CHECKS;
	}

	/**
	 * @param player where the player is, or null without one
	 * @param tethers those around the player, or null outside a world, while they are being loaded and
	 *                where the server does not allow light
	 */
	public void tick(@Nullable Vec3 player, @Nullable TetherSet tethers, TetherlineConfig config) {
		if (engine == null) {
			return;
		}
		if (tethers != checkedSet) {
			// Another dimension, where even the same place is a new light: the engine forgets all lights on the way.
			change(Set.of());
			checkedSet = tethers;
			ticksSinceCheck = TICKS_BETWEEN_CHECKS;
		}
		ticksSinceCheck++;
		if (tethers != null && player != null
				&& (tethers.version() != checkedVersion || ticksSinceCheck >= TICKS_BETWEEN_CHECKS)) {
			checkedVersion = tethers.version();
			ticksSinceCheck = 0;
			change(PoleLight.around(tethers, player.x, player.y, player.z, config));
		}
	}

	private void change(Set<PoleLight> wanted) {
		lit.removeIf(light -> {
			if (wanted.contains(light)) {
				return false;
			}
			engine.remove(light);
			return true;
		});
		for (PoleLight light : wanted) {
			if (lit.add(light)) {
				engine.add(light);
			}
		}
	}
}
