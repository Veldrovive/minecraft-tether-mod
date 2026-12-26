package com.aidandevelops.tethercrumbs.client;

import java.util.Objects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.ConnectionProbe;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.render.TetherRenderer;
import com.aidandevelops.tethercrumbs.world.BlockSight;

/**
 * Keeps track of which pole the player is connected to, by asking what a pole placed now would link to: a few times a
 * second, only once a second when the player has kept still for one, and at once when a tether was placed, switched or
 * removed or the settings changed. Does nothing where no pole is near. Tells the renderer and the spool. While Shift is
 * held or a tether is in the hand, the spool is also told what a pole placed on the block looked at would link to. Game
 * thread only.
 */
public final class PlayerConnection {
	private static final int TICKS_BETWEEN_CHECKS = 5;
	/** While nothing has changed that the mod knows of. A wall built meanwhile is noticed that much later. */
	private static final int TICKS_BETWEEN_CHECKS_AT_REST = 20;
	/** How many checks in a row find nothing changed before they slow down: blocks may come after the player has. */
	private static final int CHECKS_BEFORE_REST = 4;

	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final TetherWorld world;
	private final TetherRenderer renderer;
	private final SpoolGauge spool = new SpoolGauge();
	private int ticksSinceCheck;
	/** The set and its version at the last check, and what the check found. */
	private @Nullable TetherSet checkedSet;
	private long checkedVersion;
	private @Nullable ConnectionProbe probe;
	/** What else the last check went by. */
	private double checkedLinkDistance;
	private boolean checkedStale;
	private double checkedX;
	private double checkedY;
	private double checkedZ;
	private float checkedHeight;
	private boolean settingsChanged;
	private int checksUnchanged;
	/** Whether the ribbon needs another look before it believes that a line is hidden, or in sight again. */
	private boolean sightUndecided;
	/** What the rule did not use of its sight tests in a check, which the ribbon may: a check never costs more than those. */
	private int raysLeft;
	/** Where a pole placed on the block looked at would stand, as last checked, or null if none is aimed at. */
	private @Nullable PolePosition checkedAim;

	public PlayerConnection(TetherWorld world, TetherRenderer renderer) {
		this.world = world;
		this.renderer = renderer;
		config.onChange(() -> {
			settingsChanged = true;
			ticksSinceCheck = TICKS_BETWEEN_CHECKS;
		});
	}

	public SpoolGauge spool() {
		return spool;
	}

	/** What the last check at the player's feet found, or null before the first one in a dimension. */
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
			checkedAim = null;
			spool.reset();
		}
		LocalPlayer player = client.player;
		if (tethers == null || player == null) {
			return;
		}
		if (!world.hasPolesNear(player)) {
			if (probe != ConnectionProbe.NONE) {
				take(ConnectionProbe.NONE, player, tethers);
			}
			checkAim(null, player, tethers);
			spool.setIdle(false);
			return;
		}
		ticksSinceCheck++;
		boolean asChecked = tethers.version() == checkedVersion && isAsChecked(player, tethers);
		boolean due = tethers.version() != checkedVersion || ticksSinceCheck >= (asChecked
				&& checksUnchanged >= CHECKS_BEFORE_REST ? TICKS_BETWEEN_CHECKS_AT_REST : TICKS_BETWEEN_CHECKS);
		if (due) {
			checksUnchanged = asChecked ? checksUnchanged + 1 : 0;
			check(player, tethers);
		}
		boolean holdsTether = BlockPoles.holdsTether(player);
		PolePosition aim = goesByAim(holdsTether, client.hasShiftDown(), client.gui.screen() != null)
				? new BlockSight(player.level()).lookedAt(player) : null;
		spool.setIdle(holdsTether && aim == null);
		if (due || !Objects.equals(aim, checkedAim)) {
			checkAim(aim, player, tethers);
		}
	}

	/** Whether the next pole goes on the block looked at: always with one in the hand, else as the keys place it. */
	static boolean goesByAim(boolean holdsTether, boolean shiftDown, boolean screenOpen) {
		return holdsTether || shiftDown && !screenOpen;
	}

	/** Only for the spool: which pole the player is connected to goes by where they stand. */
	private void checkAim(@Nullable PolePosition aim, LocalPlayer player, TetherSet tethers) {
		checkedAim = aim;
		spool.aim(aim == null ? null : tethers.probe(aim, world.rules(), new BlockSight(player.level())),
				world.linkDistance());
	}

	/** Whether a check now could only differ from the last one by what has happened to the blocks around the player. */
	private boolean isAsChecked(LocalPlayer player, TetherSet tethers) {
		return !settingsChanged && !sightUndecided && world.linkDistance() == checkedLinkDistance
				&& tethers.distancesStale() == checkedStale && player.getX() == checkedX && player.getY() == checkedY
				&& player.getZ() == checkedZ && player.getBbHeight() == checkedHeight;
	}

	private void check(LocalPlayer player, TetherSet tethers) {
		BlockSight sight = new BlockSight(player.level());
		TetherRules rules = world.rules();
		raysLeft = rules.sightTests();
		take(tethers.probe(sight.polePosition(player), rules, (ax, ay, az, bx, by, bz) -> {
			raysLeft--;
			return sight.clear(ax, ay, az, bx, by, bz);
		}), player, tethers);
		sightUndecided = probe.state() == ConnectionProbe.State.CONNECTED && config.ribbonToPlayer
				&& renderer.connectPlayer(probe.poleId(), player, sight, raysLeft);
	}

	/** Goes by what a check found from now on. */
	private void take(ConnectionProbe found, LocalPlayer player, TetherSet tethers) {
		boolean lastPoleStands = probe != null && tethers.contains(probe.poleId());
		probe = found;
		ticksSinceCheck = 0;
		settingsChanged = false;
		checkedVersion = tethers.version();
		checkedStale = tethers.distancesStale();
		checkedLinkDistance = world.linkDistance();
		checkedX = player.getX();
		checkedY = player.getY();
		checkedZ = player.getZ();
		checkedHeight = player.getBbHeight();

		spool.update(probe, checkedLinkDistance, lastPoleStands, Util.getMillis());
		if (probe.state() != ConnectionProbe.State.CONNECTED || !config.ribbonToPlayer) {
			renderer.disconnectPlayer();
		}
	}
}
