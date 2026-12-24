package com.aidandevelops.tetherline.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.ConnectionProbe;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.render.TetherRenderer;
import com.aidandevelops.tetherline.world.BlockSight;
import com.aidandevelops.tetherline.world.PolePosition;

/**
 * Keeps track of which pole the player is connected to, by asking what a pole placed now would link to: a few times a
 * second, and at once when a tether was placed, switched or removed or the settings changed. Tells the renderer and the
 * spool. Game thread only.
 */
public final class PlayerConnection {
	private static final int TICKS_BETWEEN_CHECKS = 5;

	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherWorld world;
	private final TetherRenderer renderer;
	private final SpoolGauge spool = new SpoolGauge();
	private int ticksSinceCheck;
	/** The set and its version at the last check, and what the check found. */
	private @Nullable TetherSet checkedSet;
	private long checkedVersion;
	private @Nullable ConnectionProbe probe;
	/** What the rule did not use of its sight tests in a check, which the ribbon may: a check never costs more than those. */
	private int raysLeft;

	public PlayerConnection(TetherWorld world, TetherRenderer renderer) {
		this.world = world;
		this.renderer = renderer;
		config.onChange(() -> ticksSinceCheck = TICKS_BETWEEN_CHECKS);
	}

	public SpoolGauge spool() {
		return spool;
	}

	/** What the last check found, or null before the first one in a dimension. */
	public @Nullable ConnectionProbe probe() {
		return probe;
	}

	/** Must run after the keys and the world, so that their changes show at once. */
	public void tick(Minecraft client) {
		TetherSet tethers = world.tethers();
		if (tethers != checkedSet) {
			checkedSet = tethers;
			checkedVersion = -1;
			probe = null;
			spool.reset();
		}
		ticksSinceCheck++;
		if (tethers != null && client.player != null
				&& (tethers.version() != checkedVersion || ticksSinceCheck >= TICKS_BETWEEN_CHECKS)) {
			check(client.player, tethers);
		}
	}

	private void check(LocalPlayer player, TetherSet tethers) {
		boolean lastPoleStands = probe != null && tethers.contains(probe.poleId());
		BlockSight sight = new BlockSight(player.level());
		PolePosition position = sight.polePosition(player);
		TetherRules rules = world.rules();
		raysLeft = rules.sightTests();
		probe = tethers.probe(position.blockX(), position.ySixteenths(), position.blockZ(), rules,
				(ax, ay, az, bx, by, bz) -> {
					raysLeft--;
					return sight.clear(ax, ay, az, bx, by, bz);
				});
		checkedVersion = tethers.version();
		ticksSinceCheck = 0;

		spool.update(probe, rules.linkDistance(), lastPoleStands, Util.getMillis());
		if (probe.state() == ConnectionProbe.State.CONNECTED && config.ribbonToPlayer) {
			renderer.connectPlayer(probe.poleId(), player, sight, raysLeft);
		} else {
			renderer.disconnectPlayer();
		}
	}
}
