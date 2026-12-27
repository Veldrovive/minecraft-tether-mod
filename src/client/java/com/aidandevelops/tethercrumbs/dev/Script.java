package com.aidandevelops.tethercrumbs.dev;

import java.util.ArrayDeque;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import com.aidandevelops.tethercrumbs.TetherCrumbs;

/** A self-test as a list of steps that is worked through tick by tick. */
final class Script {
	static final int WAIT_LIMIT_TICKS = 1_200;
	private static final int TICKS_FOR_SCREENSHOT = 5;

	/** Each is asked once a tick until it says it is done. */
	private final ArrayDeque<BooleanSupplier> steps = new ArrayDeque<>();

	Script run(Runnable action) {
		steps.add(() -> {
			action.run();
			return true;
		});
		return this;
	}

	Script waitTicks(int count) {
		return waitUntil(count, () -> false);
	}

	/** Goes on when the condition holds, or as a failure when it does not within a minute. */
	Script waitFor(String what, BooleanSupplier condition) {
		return waitFor(what, WAIT_LIMIT_TICKS, condition);
	}

	Script waitFor(String what, int limitTicks, BooleanSupplier condition) {
		return waitUntil(limitTicks, condition).run(() -> check(what, condition.getAsBoolean()));
	}

	/** Goes on when the condition holds, and also when it does not within the limit. */
	Script waitUntil(int limit, BooleanSupplier condition) {
		int[] ticks = {0};
		steps.add(() -> ticks[0]++ == limit || condition.getAsBoolean());
		return this;
	}

	/** Saves {@code screenshots/<name>.png}, and waits so that the next step is not in the picture. */
	Script screenshot(String name) {
		return run(() -> {
			Minecraft client = Minecraft.getInstance();
			Screenshot.grab(client.gameDirectory, name + ".png", client.gameRenderer.mainRenderTarget(), 1,
					message -> TetherCrumbs.LOGGER.info("Self-test: {}", message.getString()));
		}).waitTicks(TICKS_FOR_SCREENSHOT);
	}

	static void check(String what, boolean passed) {
		if (passed) {
			TetherCrumbs.LOGGER.info("Self-test: PASS {}", what);
		} else {
			TetherCrumbs.LOGGER.error("Self-test: FAIL {}", what);
		}
	}

	/** From within a step, when the steps after it make no sense any more: leaves them out and quits the game. */
	void giveUp() {
		steps.clear();
		Minecraft.getInstance().stop();
	}

	void tick() {
		while (!steps.isEmpty() && steps.peek().getAsBoolean()) {
			// Not remove(): a step that gave up has left none.
			steps.poll();
		}
	}
}
