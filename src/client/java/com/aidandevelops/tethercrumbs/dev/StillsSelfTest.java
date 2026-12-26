package com.aidandevelops.tethercrumbs.dev;

import java.util.List;
import java.util.Locale;

import net.minecraft.util.Util;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig.Corner;
import com.aidandevelops.tethercrumbs.client.PlayerConnection;
import com.aidandevelops.tethercrumbs.client.SpoolGauge;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.render.TetherStyle;

/**
 * Takes the same pictures every time it is run on a copy of the same save, so that those of two builds can be compared by a
 * program: every pole there is from all sides, and the spool in every state and size and with each sign. Nothing moves in them, in a closed
 * room.
 */
final class StillsSelfTest extends TrailSelfTest {
	private static final int TICKS_FOR_TERRAIN = 200;
	/** High up, so that the poles can be seen from below. */
	private static final int POLES_Y = 6;
	private static final int BETWEEN_POLES = 2;
	private static final int BETWEEN_ROWS = 3;
	private static final double[] LINE_LEFT = {1.0, 0.6, 0.31, 0.1, 0.0};
	private static final float[] SPOOL_SCALES = {0.5F, 0.75F, 1.0F, 1.25F, 1.5F, 2.0F, 3.0F};

	private final PlayerConnection connection;
	private SpoolGauge.State shown = SpoolGauge.State.HIDDEN;
	private double lineLeft;
	private SpoolGauge.Sign sign = SpoolGauge.Sign.NONE;
	private boolean signIsAnchor;

	StillsSelfTest(TetherWorld world, TetherActions actions, PlayerConnection connection) {
		super(world, actions);
		this.connection = connection;
		script.run(() -> {
			TestWorld.command(client, "gamerule spawn_mobs false");
			TestWorld.command(client, "gamerule random_tick_speed 0");
			change(settings -> {
				settings.waves = false;
				settings.polesCastLight = false;
				settings.ribbonToPlayer = false;
			});
		});
		trail.make(script);
		// Nothing else in the world is in sight, or its water and clouds would be in the pictures.
		script.run(() -> {
			trail.fill(-10, -1, -14, 18, 20, 16, "glowstone hollow");
			TestWorld.command(client, "kill @e[type=!player]");
		});
		viewPoles();
		viewSpool();
		script.run(client::stop);
	}

	/** The gauge is overwritten after each connection check and before the next frame, and so is the flicker of torches. */
	@Override
	void tick() {
		PerfProbe.set(PerfProbe.get(client.gameRenderer, "lightmapRenderStateExtractor"), "blockLightFlicker", 0.0F);
		if (shown != SpoolGauge.State.HIDDEN) {
			SpoolGauge spool = connection.spool();
			PerfProbe.set(spool, "state", shown);
			PerfProbe.set(spool, "lineLeft", lineLeft);
			PerfProbe.set(spool, "snappedAtMillis", Util.getMillis());
			PerfProbe.set(spool, "sign", sign);
			PerfProbe.set(spool, "signIsAnchor", signIsAnchor);
			PerfProbe.set(spool, "signAtMillis", Util.getMillis());
		}
		super.tick();
	}

	private void viewPoles() {
		script.run(() -> {
			int row = 0;
			for (Mount mount : Mount.values()) {
				for (int i = 0; i < 4; i++) {
					PolePosition position = new PolePosition(trail.originX() + i * BETWEEN_POLES,
							(int) trail.y() + (mount == Mount.CEILING ? POLES_Y - 1 : POLES_Y),
							trail.originZ() + row * BETWEEN_ROWS - 8, mount);
					int id = set().nextId();
					set().place(position, i >= 2, TetherRules.of(1), (ax, ay, az, bx, by, bz) -> true);
					if (i % 2 == 1) {
						set().setMark(id, 1 + (row * 5 + i) % Marks.COLORS);
					}
				}
				row++;
			}
			Script.check("all poles stand, without links", set().poleCount() == 24 && set().linkCount() == 0);
		});
		startViewing();
		script.waitTicks(TICKS_FOR_TERRAIN);
		// Around each row at the height of the poles, then from above and from below.
		for (int row = 0; row < Mount.values().length; row++) {
			double z = row * BETWEEN_ROWS - 7.5;
			viewInEveryStyle("row-" + row + "-south", 3.5, POLES_Y + 1.6, z + 2.6, 3.5, POLES_Y + 0.4, z);
			viewInEveryStyle("row-" + row + "-north", 3.4, POLES_Y - 0.9, z - 2.6, 3.4, POLES_Y + 0.3, z);
		}
		viewInEveryStyle("east", 12.0, POLES_Y + 2.0, 2.0, 3.0, POLES_Y, 0.0);
		viewInEveryStyle("west", -5.0, POLES_Y + 0.2, -3.0, 3.0, POLES_Y, 0.0);
		viewInEveryStyle("above", 3.1, POLES_Y + 9.0, 0.1, 3.0, POLES_Y, 0.0);
		viewInEveryStyle("below", 3.1, POLES_Y - 5.5, 0.1, 3.0, POLES_Y, 0.0);
		stopViewing();
	}

	private void viewInEveryStyle(String name, double fromX, double fromY, double fromZ, double x, double y, double z) {
		view(fromX, fromY, fromZ, x, y, z);
		inEveryStyle("stills-poles-" + name);
	}

	private void viewSpool() {
		script.run(() -> {
			for (int id = 0; id < 24; id++) {
				set().remove(id);
			}
		});
		look(3.5, 12.5, 3.5, 1.0, -9.0);
		script.waitTicks(TICKS_FOR_TERRAIN);
		use(TetherStyle.ROPE);
		atEveryGuiScale(guiScale -> {
			for (float scale : SPOOL_SCALES) {
				script.run(() -> change(settings -> settings.spoolScale = scale));
				takeSpool("stills-spool-gui-" + guiScale + "-size-" + scale);
			}
		});
		script.run(() -> change(settings -> settings.spoolScale = 1.0F));
		for (Corner corner : List.of(Corner.TOP_LEFT, Corner.TOP_RIGHT, Corner.BOTTOM_LEFT)) {
			script.run(() -> change(settings -> {
				settings.spoolCorner = corner;
				settings.style = corner == Corner.TOP_LEFT ? TetherStyle.GLOW : TetherStyle.CHAIN;
			}));
			takeSpool("stills-spool-" + nameOf(corner));
		}
		takeSigns();
	}

	/** In the default size and in the largest, in which the pixels can be told apart. */
	private void takeSigns() {
		use(TetherStyle.GLOW);
		for (Corner corner : List.of(Corner.BOTTOM_RIGHT, Corner.BOTTOM_LEFT)) {
			for (float scale : new float[] {1.0F, 3.0F}) {
				script.run(() -> change(settings -> {
					settings.spoolCorner = corner;
					settings.spoolScale = scale;
				}));
				String name = "stills-sign-" + nameOf(corner) + "-size-" + scale;
				takeSign(name + "-linked-tether", SpoolGauge.Sign.LINKED, false);
				takeSign(name + "-linked-anchor", SpoolGauge.Sign.LINKED, true);
				takeSign(name + "-alone", SpoolGauge.Sign.ALONE, false);
			}
		}
	}

	private void takeSign(String name, SpoolGauge.Sign placed, boolean anchor) {
		script.run(() -> {
			sign = placed;
			signIsAnchor = anchor;
		});
		show(SpoolGauge.State.CONNECTED, 1.0);
		script.screenshot(name);
	}

	private static String nameOf(Corner corner) {
		return corner.name().toLowerCase(Locale.ROOT);
	}

	private void takeSpool(String name) {
		for (double left : LINE_LEFT) {
			show(SpoolGauge.State.CONNECTED, left);
			script.screenshot(name + "-connected-" + left);
		}
		show(SpoolGauge.State.BLOCKED, 0.5);
		script.screenshot(name + "-blocked");
		show(SpoolGauge.State.SNAPPED, 0.0);
		script.screenshot(name + "-snapped");
	}

	private void show(SpoolGauge.State state, double left) {
		script.run(() -> {
			shown = state;
			lineLeft = left;
		}).waitTicks(3);
	}
}
