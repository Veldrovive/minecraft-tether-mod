package com.aidandevelops.tethercrumbs.client;

import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;

/**
 * Places a tether with a click of the use key while a pickaxe is in the main hand and the spool shows a line. With Shift
 * held and a block under the crosshair it comes before anything else that the click could do, such as placing the torch in
 * the other hand; otherwise only a click counts that the game had no use for.
 */
public final class PickaxeClick {
	private final BooleanSupplier ready;
	private final BooleanSupplier shiftHeld;
	private final BooleanSupplier blockLookedAt;
	private final Runnable placeAtFeet;
	private final Runnable placeOnSurface;
	/**
	 * Whether the press that is going on has placed a pole at once. The game would hand the rest of it, a few ticks even of
	 * a quick click, to the other hand as holding the key down.
	 */
	private boolean pressUsedUp;

	/**
	 * @param ready          whether a click may place a pole at all, as things are now
	 * @param placeOnSurface places a tether on the block looked at
	 */
	PickaxeClick(BooleanSupplier ready, BooleanSupplier shiftHeld, BooleanSupplier blockLookedAt, Runnable placeAtFeet,
			Runnable placeOnSurface) {
		this.ready = ready;
		this.shiftHeld = shiftHeld;
		this.blockLookedAt = blockLookedAt;
		this.placeAtFeet = placeAtFeet;
		this.placeOnSurface = placeOnSurface;
	}

	public static PickaxeClick of(Minecraft client, TetherCrumbsConfig config, SpoolGauge spool,
			TetherActions actions) {
		return new PickaxeClick(
				() -> config.pickaxePlacesPole && spool.hasLine(client.hasShiftDown())
						&& client.player.getMainHandItem().is(ItemTags.PICKAXES),
				client::hasShiftDown,
				() -> client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK,
				() -> {
					actions.placeTether(client.player);
					swing(client.player);
				}, () -> {
					actions.placeOnSurface(client.player, false);
					swing(client.player);
				});
	}

	/** As the game does when a block is placed. */
	private static void swing(LocalPlayer player) {
		player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getInteractAnimation(), false);
	}

	/**
	 * Before the game does anything with the use key.
	 *
	 * @param fresh whether the key was just pressed, not only held
	 * @return whether to keep it from the game
	 */
	public boolean takesUse(boolean fresh) {
		if (fresh) {
			pressUsedUp = ready.getAsBoolean() && shiftHeld.getAsBoolean() && blockLookedAt.getAsBoolean();
			if (pressUsedUp) {
				placeOnSurface.run();
			}
		}
		return pressUsedUp;
	}

	/** After a fresh click that no block, entity or item took. */
	public void clickUnused() {
		if (!ready.getAsBoolean()) {
			return;
		}
		if (shiftHeld.getAsBoolean()) {
			placeOnSurface.run();
		} else {
			placeAtFeet.run();
		}
	}
}
