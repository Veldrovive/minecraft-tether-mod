package com.aidandevelops.tethercrumbs.server;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.network.Refusal;

/**
 * What the mod that has the tether blocks does for {@link TetherServer}, see {@link TetherServer#setBodies}. This mod
 * has no blocks itself, and without that other one every pole is only drawn.
 *
 * <p>The block decides whether such a pole exists and whether it is an anchor. So nothing here touches the set of tethers: the block's own hooks tell
 * {@link TetherServer#bodyPlaced}, {@link TetherServer#bodyAnchor} and {@link TetherServer#bodyRemoved}, whatever put the
 * block there, changed it or took it away.
 * Server thread only.
 */
public interface PoleBodies {
	/**
	 * Takes one tether of any kind from a player, whether it is an anchor or not, and puts its block where a pole is to stand. A pole that is only drawn may be in the way:
	 * it is gone once the block is there.
	 *
	 * @return why not, with nothing taken or changed, or null if the block is there
	 */
	@Nullable Refusal place(ServerPlayer player, PolePosition position, boolean anchor);

	/**
	 * Has the block of a pole show that it is an anchor or not. The block tells {@link TetherServer#bodyAnchor}.
	 *
	 * @return why not, with nothing changed: there is no such block; or null if it is done
	 */
	@Nullable Refusal setAnchor(ServerLevel level, PolePosition position, boolean anchor);

	/**
	 * Breaks the block of a pole, with its drop.
	 *
	 * @param by whoever breaks it, or null if that is no player
	 * @return why not, with nothing changed: there is no such block, or the player may not break it; or null if it is broken
	 */
	@Nullable Refusal breakPole(ServerLevel level, PolePosition position, @Nullable ServerPlayer by);

	/**
	 * Takes the block of a pole out of the world without a drop. The pole is no longer in the set.
	 *
	 * @return false if the chunk is not loaded: the block is then left, and with it the pole comes back
	 */
	boolean takeOut(ServerLevel level, PolePosition position);

	/**
	 * Called after every change of links, and after a pole that is a block has come or gone, also one without links.
	 *
	 * @param tethers as they are now
	 * @param lines   all links that went and came, those of the poles that went or came among them
	 * @param pole    where the one pole stands or stood that came or went, if it is one of the {@link PoleKinds} that are
	 *                blocks; null for any other change, also when many went at once
	 */
	void changed(ServerLevel level, TetherSet tethers, LineChanges lines, @Nullable PolePosition pole);
}
