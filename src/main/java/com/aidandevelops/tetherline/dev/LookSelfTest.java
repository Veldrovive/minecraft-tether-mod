package com.aidandevelops.tetherline.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.render.Pole;
import com.aidandevelops.tetherline.render.TetherRenderer;

/**
 * Puts a chain of test tethers on open ground near the player, takes screenshots of it from several places and quits.
 * Each view is taken twice, a known time apart, so that comparing the two shows the waves moving.
 */
final class LookSelfTest implements ClientTickEvents.EndTick {
	private static final int TICKS_FOR_CHUNKS = 300;
	/** For the camera to arrive, chunks around it to draw and the previous screenshot to be written. */
	private static final int TICKS_BEFORE_VIEW = 60;
	private static final int TICKS_BETWEEN_PAIR = 20;
	private static final int TICKS_PER_VIEW = TICKS_BEFORE_VIEW + TICKS_BETWEEN_PAIR + 1;

	/** Blocks around the player that are searched for open ground. */
	private static final int SEARCH_RADIUS = 160;
	private static final int SEARCH_STEP = 16;

	/**
	 * A camera position relative to one pole, looking at another.
	 *
	 * @param back blocks behind the pole, away from the pole looked at
	 */
	private record View(String name, int fromPole, int toPole, double back, double up, String time) {
	}

	private static final View[] VIEWS = {
			new View("along the chain", 0, 3, 5.0, 3.0, "noon"),
			new View("from above", 2, 6, 12.0, 14.0, "noon"),
			new View("close to a pole", 1, 2, 2.0, 1.2, "noon"),
			new View("along the chain at night", 0, 3, 5.0, 3.0, "midnight"),
	};

	private int ticks;
	private TestTethers tethers;

	@Override
	public void onEndTick(Minecraft client) {
		if (!TestWorld.isReady(client)) {
			return;
		}
		if (ticks == 0) {
			TestWorld.prepare(client);
		}
		ticks++;
		if (ticks < TICKS_FOR_CHUNKS) {
			return;
		}

		if (tethers == null) {
			tethers = chainOnOpenGround(client);
			tethers.show();
		}
		int sinceChunks = ticks - TICKS_FOR_CHUNKS;
		int view = sinceChunks / TICKS_PER_VIEW;
		int tick = sinceChunks % TICKS_PER_VIEW;
		if (view == VIEWS.length) {
			if (tick == TICKS_BEFORE_VIEW) {
				TetherlineClient.LOGGER.info("Self-test: done, quitting");
				client.stop();
			}
			return;
		}

		if (tick == 0) {
			moveTo(client, VIEWS[view]);
		} else if (tick >= TICKS_BEFORE_VIEW && (tick - TICKS_BEFORE_VIEW) % TICKS_BETWEEN_PAIR == 0) {
			TetherlineClient.LOGGER.info("Self-test: screenshot '{}' at {} ms, {}", VIEWS[view].name,
					System.nanoTime() / 1_000_000, TetherRenderer.get().stats());
			Screenshot.grab(client, false);
		}
	}

	/** Tries the chain at many places around the player and keeps the one on the flattest, driest ground. */
	private static TestTethers chainOnOpenGround(Minecraft client) {
		TestTethers best = null;
		for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS; x += SEARCH_STEP) {
			for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS; z += SEARCH_STEP) {
				for (int heading = 0; heading < 360; heading += 45) {
					TestTethers chain = new TestTethers(client.level, client.player.getY());
					chain.addChain(client.player.getX() + x, client.player.getZ() + z, heading);
					if (best == null || chain.roughness() < best.roughness()) {
						best = chain;
					}
				}
			}
		}
		return best;
	}

	private void moveTo(Minecraft client, View view) {
		Pole from = tethers.poles.get(view.fromPole);
		Pole to = tethers.poles.get(view.toPole);
		double dx = to.x() - from.x();
		double dz = to.z() - from.z();
		double scale = view.back / Math.sqrt(dx * dx + dz * dz);
		TestWorld.command(client, "time set " + view.time);
		TestWorld.lookFrom(client, from.x() - dx * scale, from.y() + view.up, from.z() - dz * scale,
				to.x(), to.headY(), to.z());
	}
}
