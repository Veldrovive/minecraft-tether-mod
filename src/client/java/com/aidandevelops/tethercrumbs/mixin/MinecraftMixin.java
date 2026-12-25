package com.aidandevelops.tethercrumbs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.aidandevelops.tethercrumbs.TetherCrumbsClient;

/**
 * Offers the mod each use of the use key before the game does anything with it, and tells it of a click that did nothing. No
 * event does the second: those there are come before the game has tried the item in the other hand. With a priority before
 * the usual 1000, so that it is asked before the mods that take uses for themselves.
 */
@Mixin(value = Minecraft.class, priority = 500)
abstract class MinecraftMixin {
	/** Whether the use that is being tried comes from a press of the key, not from the key being held. */
	@Unique
	private boolean tethercrumbs$freshClick;

	/** The first of the two calls is the one for each press, the second repeats it while the key is held. */
	@WrapOperation(method = "handleKeybinds",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;startUseItem()V", ordinal = 0))
	private void tethercrumbs$noteFreshClick(Minecraft client, Operation<Void> startUseItem) {
		tethercrumbs$freshClick = true;
		startUseItem.call(client);
		tethercrumbs$freshClick = false;
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void tethercrumbs$offerUse(CallbackInfo info) {
		if (TetherCrumbsClient.takesUse(tethercrumbs$freshClick)) {
			info.cancel();
		}
	}

	/**
	 * Whatever uses the click returns before the end. The end is also reached when the game tries nothing, as while a block
	 * is being mined: that click is as free as any, and mining is when a pole is wanted.
	 */
	@Inject(method = "startUseItem", at = @At("TAIL"))
	private void tethercrumbs$clickUnused(CallbackInfo info) {
		if (tethercrumbs$freshClick) {
			TetherCrumbsClient.useClickUnused();
		}
	}
}
