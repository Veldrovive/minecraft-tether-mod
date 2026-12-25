package com.aidandevelops.tethercrumbs.dev;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

import com.sun.management.ThreadMXBean;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.TetherCrumbsClient;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.client.LookedAtPole;
import com.aidandevelops.tethercrumbs.client.PlayerConnection;
import com.aidandevelops.tethercrumbs.client.PoleHint;
import com.aidandevelops.tethercrumbs.client.PoleLighting;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.io.TetherNbt;
import com.aidandevelops.tethercrumbs.network.TetherPayloads;
import com.aidandevelops.tethercrumbs.render.TetherRenderer;
import com.aidandevelops.tethercrumbs.render.TetherStyle;
import com.aidandevelops.tethercrumbs.server.TetherData;
import com.aidandevelops.tethercrumbs.server.TetherServer;
import com.aidandevelops.tethercrumbs.world.BlockSight;

/**
 * Finds out what the mod costs, in stages named by {@code -Dtethercrumbs.perf=<stage>,...}, all of them without it. Unlike
 * {@link BenchmarkSelfTest} it looks at the mod's own code only, by the Java Flight Recorder, so that whatever else the
 * machine does matters little. Recordings go to {@code perf/} in the game folder, counts to the log. Then it quits.
 */
final class PerfSelfTest extends ScriptedSelfTest {
	private static final String ALL = "unused,far,ordinary,torches,styles,heavy,server,keys,churn";
	private static final int TICKS_FOR_CHUNKS = 900;
	private static final int SETTLE_TICKS = 100;
	private static final int SAMPLE_TICKS = 700;
	private static final int TRACE_TICKS = 600;
	private static final int GPU_TICKS = 700;

	private static final int ROWS = 12;
	private static final int POLES_PER_ROW = 24;
	private static final int POLE_SPACING = 10;
	private static final int ROW_SPACING = 20;
	private static final int BIG = 100_000;
	private static final int NEAR = 2_000;

	/** Blocks a tick. */
	private static final double WALK = 0.216;
	private static final double FLY = 1.5;

	private static final int SHUTTLE = 60;
	private static final int SHUTTLE_TICKS = 560;
	private static final int LIGHT_ROUNDS = 6;
	private static final int LIGHT_SETTLE_TICKS = 300;

	private static final int KEYS_TICKS = 3_600;
	private static final int CHURN_TICKS = 6_000;
	private static final int CHURN_POLES = 1_500;
	private static final int CHANGES_PER_TICK = 40;

	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final TetherRenderer renderer;
	private final TetherWorld world;
	private final PlayerConnection connection;
	private final LookedAtPole lookedAt;
	private final PoleHint hint;
	private final PerfProbe probe;
	private final PerfFrame frame;
	private final PerfRecording recording = new PerfRecording();
	private final Random random = new Random(42);
	private Runnable everyTick = () -> { };
	private long tick;
	private Vec3 home;
	private TetherSet churned;
	private int changes;

	PerfSelfTest(TetherRenderer renderer, TetherWorld world, PlayerConnection connection,
			LookedAtPole lookedAt, PoleHint hint) {
		super(true);
		this.renderer = renderer;
		this.world = world;
		this.connection = connection;
		this.lookedAt = lookedAt;
		this.hint = hint;
		probe = new PerfProbe(renderer);
		frame = new PerfFrame(renderer, hint, connection.spool());

		script.run(() -> {
			TestWorld.fixConditions(client);
			TestWorld.command(client, "gamerule spawn_mobs false");
			TestWorld.command(client, "gamemode creative @s");
			use(TetherStyle.ROPE);
		}).waitTicks(TICKS_FOR_CHUNKS).run(() -> {
			double x = Math.floor(client.player.getX()) + 0.5;
			double z = Math.floor(client.player.getZ()) + 0.5;
			home = new Vec3(x, groundY(x, z), z);
			client.player.getAbilities().flying = true;
			client.player.onUpdateAbilities();
		});
		for (String stage : System.getProperty("tethercrumbs.perf", ALL).split(",")) {
			switch (stage) {
				case "unused" -> unused();
				case "far" -> far();
				case "ordinary" -> ordinary();
				case "torches" -> torches();
				case "styles" -> styles();
				case "heavy" -> heavy();
				case "server" -> server();
				case "keys" -> keys();
				case "churn" -> churn();
				case "lights" -> lights();
				case "shaft" -> shaft();
				default -> throw new IllegalArgumentException(stage);
			}
		}
		script.run(() -> {
			log("done", "meshes built in all: " + probe.meshes());
			client.stop();
		});
	}

	@Override
	void tick() {
		tick++;
		everyTick.run();
		super.tick();
	}

	// Stages

	private void unused() {
		giveServer(() -> new TetherSet());
		stand();
		measure("s0-stand", false);
		micro("s0-stand");
		script.run(() -> move(new Vec3(WALK, 0, 0)));
		measure("s0-walk", false);
	}

	/** Poles in the dimension, but none anywhere near. */
	private void far() {
		giveServer(() -> {
			TetherSet set = new TetherSet();
			for (int i = 0; i < 300; i++) {
				set.place(PolePosition.onFloor((int) home.x + 1_000 + i * 10, (int) home.y * 16, (int) home.z), i == 0,
						TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true);
			}
			return set;
		});
		stand();
		measure("s0-far", false);
		micro("s0-far");
	}

	/** At night with torches about, where nothing changes: no mesh should be made again. */
	private void torches() {
		giveServer(this::trail);
		stand();
		script.run(() -> {
			TestWorld.command(client, "time set midnight");
			for (int i = 0; i < 6; i++) {
				TestWorld.command(client, "setblock %d %d %d torch".formatted((int) home.x + 6 * i - 10, (int) home.y,
						(int) home.z + 3));
			}
			use(TetherStyle.ROPE);
		}).waitTicks(SAMPLE_TICKS);
		measure("s1-torches", false);
		micro("s1-torches");
		long[] before = new long[1];
		script.run(() -> {
			before[0] = CellMeshes.made(renderer);
		}).waitTicks(SAMPLE_TICKS).run(() -> {
			log("s1-torches", "meshes that are other objects than " + SAMPLE_TICKS / 20 + " s before: "
					+ CellMeshes.changed(renderer) + " of " + before[0]);
			TestWorld.command(client, "time set noon");
		});
	}

	private void ordinary() {
		giveServer(this::trail);
		stand();
		measure("s1-stand", true);
		micro("s1-stand");
		script.run(() -> {
			TestWorld.command(client, "time set midnight");
			for (int i = 0; i < 6; i++) {
				TestWorld.command(client, "setblock %d %d %d glowstone".formatted((int) home.x + 4 * i - 10, (int) home.y,
						(int) home.z + 3));
			}
		});
		measure("s1-night", true);
		script.run(() -> TestWorld.command(client, "time set noon")).run(this::walkAlongTrail);
		measure("s1-walk", true);
		stand();
		lookAtNearestPole();
		script.waitTicks(20).run(() -> log("s1-looking", "looks at " + lookedAt.id()));
		micro("s1-looking");
	}

	private void styles() {
		giveServer(this::trail);
		stand();
		for (TetherStyle style : TetherStyle.values()) {
			script.run(() -> use(style));
			measure("style-" + style.name().toLowerCase(Locale.ROOT), true);
		}
		script.run(() -> use(TetherStyle.ROPE));
	}

	private void heavy() {
		giveServer(this::big);
		script.run(() -> {
			everyTick = () -> { };
			teleport(home.x, home.y + 20, home.z, 45, 20);
		});
		measure("s2-stand", true);
		micro("s2-stand");
		script.run(() -> everyTick = () -> client.player.setYRot(client.player.getYRot() + 4.0F));
		measure("s2-turn", false);
		script.run(() -> {
			teleport(home.x, home.y + 40, home.z, -90, 20);
			move(new Vec3(FLY, 0, FLY / 3));
		});
		measure("s2-fly", false);
		script.run(() -> everyTick = () -> { });
	}

	/** Saving, joining and changing the dimension, with two sizes of the set. */
	private void server() {
		for (int count : new int[] {5_000, BIG}) {
			String name = "s4-" + count;
			giveServer(() -> count == BIG ? big() : field(count));
			stand();
			script.run(() -> encodeOnServer(name)).waitTicks(200).run(recording::startTracing).waitTicks(20);
			for (int i = 0; i < 5; i++) {
				script.run(() -> onServer(level -> {
					TetherData.of(level).setDirty();
					long start = System.nanoTime();
					level.getServer().saveEverything(true, false, false);
					log(name, "the whole save took the server thread " + (System.nanoTime() - start) / 1_000 + " us");
				})).waitTicks(60);
			}
			script.run(() -> TestWorld.command(client, "execute in minecraft:the_nether run tp @s 0.5 100 0.5"))
					.waitTicks(200).run(() -> TestWorld.command(client,
							"execute in minecraft:overworld run tp @s %.2f %.2f %.2f".formatted(home.x, home.y, home.z)))
					.waitTicks(400).run(() -> recording.stop(file(name + "-trace")));
		}
	}

	/** What a player can do with the keys, as fast as the server allows, on a floor, a wall and a ceiling. */
	private void keys() {
		giveServer(this::trail);
		script.run(() -> {
			int x = (int) Math.floor(home.x) + 5;
			int y = (int) home.y;
			int z = (int) Math.floor(home.z);
			TestWorld.command(client, "fill %d %d %d %d %d %d air".formatted(x - 8, y, z - 5, x + 1, y + 6, z + 5));
			TestWorld.command(client, "fill %d %d %d %d %d %d stone".formatted(x - 8, y - 1, z - 5, x + 1, y - 1, z + 5));
			TestWorld.command(client, "fill %d %d %d %d %d %d stone".formatted(x, y, z - 5, x, y + 4, z + 5));
			TestWorld.command(client, "fill %d %d %d %d %d %d stone".formatted(x - 8, y + 4, z - 5, x, y + 4, z + 5));
			teleport(home.x + 2, home.y, home.z, -90, 0);
		}).waitTicks(SETTLE_TICKS);
		for (TetherStyle style : new TetherStyle[] {TetherStyle.GLOW, TetherStyle.ROPE}) {
			String name = "s3-keys-" + style.name().toLowerCase(Locale.ROOT);
			script.run(() -> {
				use(style);
				changes = 0;
				everyTick = this::pressSomething;
				probe.startCounting();
				recording.startSampling();
			}).waitTicks(KEYS_TICKS / 2).run(() -> {
				recording.stop(file(name + "-sample"));
				log(name, changes + " requests, meshes so far " + probe.meshes() + "; " + probe.counted());
				recording.startTracing();
			}).waitTicks(TRACE_TICKS).run(() -> {
				recording.stop(file(name + "-trace"));
				everyTick = () -> { };
			});
		}
	}

	/** Far more changes than anyone can make, on a set of this client's own, with poles on all sides of blocks. */
	private void churn() {
		giveServer(() -> new TetherSet());
		stand();
		script.run(() -> {
			churned = new TetherSet();
			for (int i = 0; i < CHURN_POLES; i++) {
				placeAnywhere();
			}
			renderer.show(churned);
			changes = 0;
		});
		TetherStyle[] styles = TetherStyle.values();
		int turn = CHURN_TICKS / 10;
		for (int i = 0; i < 10; i++) {
			TetherStyle style = styles[i % styles.length];
			String name = "s3-churn-" + i + "-" + style.name().toLowerCase(Locale.ROOT);
			boolean sampled = i == 1 || i == 3;
			boolean traced = i == 4;
			script.run(() -> {
				use(style);
				everyTick = this::changeMuch;
				probe.startCounting();
				if (sampled) {
					recording.startSampling();
				} else if (traced) {
					recording.startTracing();
				}
			}).waitTicks(turn).run(() -> {
				if (sampled || traced) {
					recording.stop(file(name + (traced ? "-trace" : "-sample")));
				}
				log(name, changes + " changes, meshes so far "
						+ probe.meshes() + "; " + probe.counted());
			});
		}
		script.run(() -> everyTick = () -> { });
	}

	/**
	 * What the light of the poles costs the threads that mesh the world, which another mod has them do again for it: among
	 * the rows and along a single trail, by day and by night.
	 */
	private void lights() {
		for (boolean rows : new boolean[] {true, false}) {
			giveServer(rows ? this::trail : this::singleTrail);
			for (String time : new String[] {"noon", "midnight"}) {
				script.run(() -> TestWorld.command(client, "time set " + time));
				stand();
				shuttle((rows ? "rows" : "trail") + " " + time);
			}
		}
		script.run(() -> TestWorld.command(client, "time set noon"));
	}

	private void shuttle(String name) {
		script.run(() -> {
			long start = tick;
			everyTick = () -> {
				client.player.getAbilities().flying = true;
				double gone = (tick - start) % SHUTTLE_TICKS * 2.0 / SHUTTLE_TICKS;
				double x = home.x + 4 + SHUTTLE * (gone < 1 ? gone : 2 - gone);
				client.player.setPos(x, groundY(x, home.z + 2.5) + 0.05, home.z + 2.5);
			};
		});
		long[][] before = new long[1][];
		for (int i = 0; i < LIGHT_ROUNDS; i++) {
			boolean on = i % 2 == 0;
			String round = "lights-" + name.replace(' ', '-') + "-" + i + (on ? "-on" : "-off");
			script.run(() -> {
				config.polesCastLight = on;
				config.save();
			}).waitTicks(LIGHT_SETTLE_TICKS).run(() -> {
				before[0] = cpuNanos();
				recording.startTracingSections();
			}).waitTicks(SHUTTLE_TICKS).run(() -> {
				long[] now = cpuNanos();
				recording.stop(file(round));
				double seconds = SHUTTLE_TICKS / 20.0;
				log("lights " + name + (on ? " on" : " off"), String.format(Locale.ROOT,
						"chunk builders %.1f ms/s, render thread %.1f ms/s; %d lights", (now[0] - before[0][0]) / 1.0e6 / seconds,
						(now[1] - before[0][1]) / 1.0e6 / seconds, TetherCrumbsClient.poleLighting().litPoles()));
			});
		}
		script.run(() -> {
			config.polesCastLight = true;
			config.save();
			everyTick = () -> { };
		});
	}

	/** The first of the rows alone. */
	private TetherSet singleTrail() {
		TetherSet set = new TetherSet();
		for (int i = 0; i < POLES_PER_ROW; i++) {
			put(set, home.x + (i - POLES_PER_ROW / 2) * POLE_SPACING, rowZ(ROWS / 2) + (i % 3), i == 0);
		}
		return set;
	}

	/** Time on the processor of the threads that mesh the world, and of this one. */
	private static long[] cpuNanos() {
		ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
		long builders = 0;
		for (ThreadInfo thread : threads.getThreadInfo(threads.getAllThreadIds())) {
			if (thread != null && thread.getThreadName().startsWith("Chunk Render Task Executor")) {
				builders += Math.max(0, threads.getThreadCpuTime(thread.getThreadId()));
			}
		}
		return new long[] {builders, threads.getCurrentThreadCpuTime()};
	}

	/** A link straight up whose length is another one relative to its cell, by the last bit. It once ended the game. */
	private void shaft() {
		giveServer(() -> new TetherSet());
		stand();
		script.run(() -> {
			TetherSet set = new TetherSet();
			int x = (int) Math.floor(home.x) + 3;
			int z = (int) Math.floor(home.z);
			for (int y : new int[] {114, 129}) {
				set.place(PolePosition.onFloor(x, y * 16, z), false, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true);
			}
			log("shaft", "shows " + set.poleCount() + " poles, " + set.linkCount() + " link, length " + set.length(0, 1));
			renderer.show(set);
			teleport(home.x, 114, home.z, -90, 0);
		}).waitTicks(SETTLE_TICKS);
		for (TetherStyle style : TetherStyle.values()) {
			script.run(() -> use(style)).waitTicks(SETTLE_TICKS).run(() -> {
				TetherRenderer.Stats stats = renderer.stats();
				Script.check("the shaft's link has a mesh in " + style + ": " + stats,
						stats.cells() > 0 && stats.meshedCells() == stats.cells());
			}).screenshot("shaft-" + style.name().toLowerCase(Locale.ROOT));
		}
	}

	// Measuring

	private void measure(String name, boolean gpu) {
		script.waitTicks(SETTLE_TICKS).run(() -> {
			probe.startCounting();
			recording.startSampling();
		}).waitTicks(SAMPLE_TICKS).run(() -> {
			recording.stop(file(name + "-sample"));
			log(name, probe.counted() + "; connected: " + (connection.probe() == null ? null : connection.probe().state())
					+ "; lights: " + TetherCrumbsClient.poleLighting().litPoles());
		}).waitTicks(20).run(() -> {
			probe.startCounting();
			recording.startTracing();
		}).waitTicks(TRACE_TICKS).run(() -> {
			recording.stop(file(name + "-trace"));
			log(name + " traced", probe.counted());
		});
		if (gpu) {
			script.waitTicks(20).run(probe::startTiming).waitTicks(GPU_TICKS)
					.run(() -> log(name + " GPU", probe.stopTiming()));
		}
	}

	/** Time and memory of the handlers, called many times in a row where the player is now. */
	private void micro(String name) {
		script.run(() -> frame.measureNext(name, PerfSelfTest::log)).waitTicks(40).run(() -> {
			repeat(name, "TetherWorld.tick", () -> world.tick(client));
			repeat(name, "LookedAtPole.tick", () -> lookedAt.tick(client));
			repeat(name, "PoleHint.tick", () -> hint.tick(client));
			// Four calls that only count, and a check.
			repeat(name, "PlayerConnection.tick x5", () -> {
				for (int i = 0; i < 5; i++) {
					connection.tick(client);
				}
			});
			PoleLighting.WorldLight worldLight = client.level::getMaxLocalRawBrightness;
			repeat(name, "PoleLighting.tick x5", () -> {
				for (int i = 0; i < 5; i++) {
					TetherCrumbsClient.poleLighting().tick(client.player.position(), world.tethers(),
							world.hasPolesNear(client.player), config, worldLight);
				}
			});
		});
	}

	private static void repeat(String name, String what, Runnable call) {
		ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
		for (int i = 0; i < 2_000; i++) {
			call.run();
		}
		long[] nanos = new long[2_000];
		long bytes = threads.getCurrentThreadAllocatedBytes();
		for (int i = 0; i < nanos.length; i++) {
			long start = System.nanoTime();
			call.run();
			nanos[i] = System.nanoTime() - start;
		}
		bytes = threads.getCurrentThreadAllocatedBytes() - bytes;
		Arrays.sort(nanos);
		log(name + " micro", String.format(Locale.ROOT, "%s: median %.2f us, p99 %.2f us, %d bytes a call", what,
				nanos[nanos.length / 2] / 1.0e3, nanos[nanos.length * 99 / 100] / 1.0e3, bytes / nanos.length));
	}

	private void encodeOnServer(String name) {
		onServer(level -> {
			TetherSet set = TetherData.of(level).tethers();
			repeatFew(name, "snapshot", set::snapshot);
			repeatFew(name, "snapshot and encode", () -> TetherNbt.encode(set.snapshot()));
			repeatFew(name, "new set from a snapshot", () -> new TetherSet(set.snapshot()));
		});
	}

	private static void repeatFew(String name, String what, Runnable call) {
		ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
		long[] nanos = new long[40];
		long first = 0;
		long bytes = threads.getCurrentThreadAllocatedBytes();
		for (int i = 0; i < nanos.length; i++) {
			long start = System.nanoTime();
			call.run();
			nanos[i] = System.nanoTime() - start;
			first = i == 0 ? nanos[0] : first;
		}
		bytes = threads.getCurrentThreadAllocatedBytes() - bytes;
		Arrays.sort(nanos);
		log(name + " on the server thread", String.format(Locale.ROOT, "%s: first %.2f ms, median %.2f ms, %d KB", what,
				first / 1.0e6, nanos[nanos.length / 2] / 1.0e6, bytes / nanos.length / 1024));
	}

	private Path file(String name) {
		return client.gameDirectory.toPath().resolve("perf").resolve(name + ".jfr");
	}

	private static void log(String stage, String text) {
		TetherCrumbs.LOGGER.info("Perf {}: {}", stage, text);
	}

	// The sets

	private interface SetMaker {
		TetherSet make();
	}

	/** The server's own set from now on, sent to the client as one that is loaded is. */
	private void giveServer(SetMaker maker) {
		script.run(() -> {
			TetherSet set = maker.make();
			log("set", set.poleCount() + " poles, " + set.linkCount() + " links");
			onServer(level -> {
				TetherData.of(level).replace(set);
				PerfProbe.call(TetherServer.get(), "sendTethersToAll", new Class<?>[] {ServerLevel.class}, level);
			});
		}).waitTicks(SETTLE_TICKS);
	}

	private interface OnLevel {
		void run(ServerLevel level);
	}

	private void onServer(OnLevel action) {
		IntegratedServer server = client.getSingleplayerServer();
		server.execute(() -> action.run(server.overworld()));
	}

	/** Rows that wind along, joined at their ends, about 300 poles, with some anchors and marks. The first goes past home. */
	private TetherSet trail() {
		TetherSet set = new TetherSet();
		for (int row = 0; row < ROWS; row++) {
			for (int i = 0; i < POLES_PER_ROW; i++) {
				int along = row % 2 == 0 ? i : POLES_PER_ROW - 1 - i;
				put(set, home.x + (along - POLES_PER_ROW / 2) * POLE_SPACING, rowZ(row) + (i % 3), row % 4 == 0 && i == 0);
			}
			put(set, home.x + (row % 2 == 0 ? POLES_PER_ROW - 1 - POLES_PER_ROW / 2 : -POLES_PER_ROW / 2) * POLE_SPACING,
					rowZ(row) + ROW_SPACING / 2.0, false);
		}
		return set;
	}

	private double rowZ(int row) {
		return home.z + (row - ROWS / 2) * ROW_SPACING + 1;
	}

	private TetherSet big() {
		TestTethers wide = new TestTethers(client.level, home.y);
		wide.addField(home.x, home.z, NEAR, 12.0, 8.0);
		wide.addField(home.x, home.z, BIG - NEAR, 12.0, 48.0);
		return wide.set;
	}

	private TetherSet field(int count) {
		TestTethers field = new TestTethers(client.level, home.y);
		field.addField(home.x, home.z, count, 12.0, 20.0);
		return field.set;
	}

	private void put(TetherSet set, double x, double z, boolean anchor) {
		PolePosition position = PolePosition.onFloor((int) Math.floor(x), (int) Math.round(groundY(x, z) * 16),
				(int) Math.floor(z));
		if (set.place(position, anchor, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true)
				instanceof Placement.Placed placed && placed.id() % 7 == 3) {
			set.setMark(placed.id(), 1 + placed.id() % Marks.COLORS);
		}
	}

	private double groundY(double x, double z) {
		return TestWorld.groundY(client.level, (int) Math.floor(x), (int) Math.floor(z), client.player.getY());
	}

	// The player

	/** At the trail, looking along it. */
	private void stand() {
		script.run(() -> {
			everyTick = () -> { };
			teleport(home.x + 4, home.y, home.z + 1, -90, 10);
		}).waitTicks(SETTLE_TICKS);
	}

	private void teleport(double x, double y, double z, float yaw, float pitch) {
		TestWorld.command(client, String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	/** Over the ground at a steady speed, for as long as the stage lasts and to and fro. */
	private void move(Vec3 step) {
		long start = tick;
		everyTick = () -> {
			client.player.getAbilities().flying = true;
			boolean back = (tick - start) / 800 % 2 == 1;
			client.player.setPos(client.player.position().add(back ? step.scale(-1) : step));
		};
	}

	private void walkAlongTrail() {
		double length = (POLES_PER_ROW - 1) * POLE_SPACING;
		double left = home.x - POLES_PER_ROW / 2 * POLE_SPACING;
		long start = tick;
		everyTick = () -> {
			client.player.getAbilities().flying = true;
			double gone = ((tick - start) * WALK + length / 2) % (2 * length);
			double x = left + (gone < length ? gone : 2 * length - gone);
			double z = home.z + 2.5;
			client.player.setPos(x, groundY(x, z) + 0.05, z);
		};
	}

	private void lookAtNearestPole() {
		script.run(() -> {
			int pole = world.tethers().nearestPoles(home.x, home.y, home.z, 40, 1).getInt(0);
			PolePosition position = world.tethers().position(pole);
			TestWorld.lookFrom(client, position.baseX() + 2.5, position.baseY(), position.baseZ(), position.baseX(),
					position.baseY() + 0.6, position.baseZ());
		});
	}

	private void use(TetherStyle style) {
		config.style = style;
		config.save();
	}

	// Changes

	/** One request every other tick, which is what the server lets a player do: place, mark, mark otherwise, remove. */
	private void pressSomething() {
		if (tick % 2 != 0) {
			return;
		}
		int step = changes++ % 4;
		if (step == 0) {
			client.player.setYRot(-90 + random.nextInt(-55, 55));
			client.player.setXRot(random.nextInt(-70, 70));
			PolePosition position = new BlockSight(client.level).lookedAt(client.player);
			if (position != null) {
				ClientPlayNetworking.send(new TetherPayloads.PlaceAt(position, random.nextInt(4) == 0));
			}
			return;
		}
		int newest = newestPole();
		if (newest == TetherSet.NO_POLE) {
			return;
		}
		ClientPlayNetworking.send(switch (step) {
			case 1 -> new TetherPayloads.Mark(newest, 1 + random.nextInt(Marks.COLORS));
			case 2 -> new TetherPayloads.Mark(newest, Marks.NONE);
			default -> new TetherPayloads.Remove(newest);
		});
	}

	private int newestPole() {
		TetherSet set = world.tethers();
		int newest = set.nextId() - 1;
		// Not one of the trail's.
		return newest >= ROWS * (POLES_PER_ROW + 1) && set.contains(newest) ? newest : TetherSet.NO_POLE;
	}

	private void changeMuch() {
		for (int i = 0; i < CHANGES_PER_TICK; i++) {
			int id = random.nextInt(churned.nextId());
			switch (random.nextInt(5)) {
				case 0 -> {
					if (churned.poleCount() < CHURN_POLES) {
						placeAnywhere();
					}
				}
				case 1 -> {
					if (churned.contains(id)) {
						churned.remove(id, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true);
					}
					placeAnywhere();
				}
				case 2, 3 -> {
					if (churned.contains(id)) {
						churned.setMark(id, random.nextInt(Marks.COLORS + 1));
					}
				}
				default -> {
					if (churned.contains(id)) {
						churned.setAnchor(id, !churned.isAnchor(id));
					}
				}
			}
			changes++;
		}
		if (tick % 200 == 0) {
			log("churn", changes + " changes, meshes so far " + probe.meshes());
		}
	}

	private void placeAnywhere() {
		Mount mount = Mount.values()[random.nextInt(Mount.values().length)];
		PolePosition position = new PolePosition((int) home.x + random.nextInt(-90, 90),
				(int) home.y * 16 + random.nextInt(0, 30) * 16 + 8, (int) home.z + random.nextInt(-90, 90), mount,
				mount.isWall() ? random.nextInt(3) : 0);
		churned.place(position, random.nextInt(8) == 0, TetherRules.DEFAULT, (ax, ay, az, bx, by, bz) -> true);
	}
}
