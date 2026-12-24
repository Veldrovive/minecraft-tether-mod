package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.LAST;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLKeyboard;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.client.LookedAtPole;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.TetherActions;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.ConnectionProbe;
import com.aidandevelops.tetherline.core.Mount;
import com.aidandevelops.tetherline.core.PolePosition;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.network.Refusal;
import com.aidandevelops.tetherline.network.TetherPayloads;
import com.aidandevelops.tetherline.render.TetherStyle;

/**
 * Places poles on floors, walls and ceilings with Shift held, past the end of a trail. The keys go in where the game's
 * window hands them over, so also through what other mods do with them. Takes screenshots of each mount in every style,
 * writes down what it left behind for {@link PlayVerifySelfTest} and quits.
 */
final class MountsSelfTest implements ClientTickEvents.EndTick {
	/** All places are relative to the field's origin; the last pole of the trail is at 45, 0, 5. */
	private static final int WALL_X = 60;
	private static final int ROOF_Y = 5;
	private static final int PILLAR_X = 50;
	private static final int PILLAR_Z = 12;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherWorld world;
	private final PlayerConnection connection;
	private final LookedAtPole lookedAt;
	private final TestTrail trail;
	private final Script script = new Script();
	private final Map<String, Integer> poles = new HashMap<>();
	private int polesBefore;

	MountsSelfTest(TetherWorld world, TetherActions actions, PlayerConnection connection, LookedAtPole lookedAt) {
		this.world = world;
		this.connection = connection;
		this.lookedAt = lookedAt;
		trail = new TestTrail(world, actions);

		trail.lay(script);
		// With the setting on, Shift would have to be pressed again to stand up, and a spectator would sink.
		script.run(() -> client.options.toggleCrouch().set(false)).run(this::build).waitTicks(TICKS_TO_ARRIVE);
		placeOnEachMount();
		checkLinks();
		beRefused();
		removeFromWall();
		viewEachMount();
		leave();
	}

	@Override
	public void onEndTick(Minecraft client) {
		if (TestWorld.isReady(client)) {
			script.tick();
		}
	}

	/** A wall with a roof before it, a slab under the roof, a glass pane between them and the trail, and a pillar. */
	private void build() {
		trail.fill(WALL_X, 0, 0, WALL_X, ROOF_Y, 10, "stone_bricks");
		trail.fill(WALL_X - 5, ROOF_Y, 0, WALL_X - 1, ROOF_Y, 10, "stone_bricks");
		trail.fill(56, 0, 8, 56, 0, 8, "smooth_stone_slab");
		trail.fill(53, 0, 4, 53, 1, 6, "glass_pane[north=true,south=true]");
		trail.fill(PILLAR_X, 0, PILLAR_Z, PILLAR_X, 3, PILLAR_Z, "quartz_block");
	}

	private void placeOnEachMount() {
		holdShift(true);
		place("floor", false, 54.5, 2.5, 57.5, 0.0, 2.5, 57, 0, 2, Mount.FLOOR, 0);
		place("wall", false, 56.8, 4.5, WALL_X, 2.3, 4.5, WALL_X, 36, 4, Mount.WEST, 0);
		place("ceiling", true, 55.5, 6.5, 57.5, ROOF_Y, 6.5, 57, ROOF_Y * 16, 6, Mount.CEILING, 0);
		place("slab", false, 54.0, 8.5, 56.5, 0.5, 8.5, 56, 8, 8, Mount.FLOOR, 0);
		place("pane", false, 50.0, 5.5, 53.4375, 1.53, 5.5, 53, 24, 5, Mount.WEST, 7);
		// Too near to each other for a pole on each side at one height.
		place("pillar north", false, 50.5, 9.0, 50.5, 1.53, PILLAR_Z, PILLAR_X, 24, PILLAR_Z, Mount.NORTH, 0);
		place("pillar south", false, 50.5, 16.0, 50.5, 1.53, PILLAR_Z + 1, PILLAR_X, 24, PILLAR_Z, Mount.SOUTH, 0);
		place("pillar west", false, 47.0, 12.5, PILLAR_X, 2.53, 12.5, PILLAR_X, 40, PILLAR_Z, Mount.WEST, 0);
		place("pillar east", true, 54.0, 12.5, PILLAR_X + 1, 2.53, 12.5, PILLAR_X, 40, PILLAR_Z, Mount.EAST, 0);
		holdShift(false);
	}

	/** Stands on the field, looks at a point and presses J, or K for an anchor, while Shift is held. */
	private void place(String name, boolean anchor, double fromX, double fromZ, double x, double y, double z,
			int blockX, int sixteenths, int blockZ, Mount mount, int inset) {
		look(fromX, fromZ, x, y, z);
		press(anchor);
		script.run(() -> {
			PolePosition expected = new PolePosition((int) (originX() + blockX), (int) trail.y() * 16 + sixteenths,
					(int) (originZ() + blockZ), mount, inset);
			int id = set().nextId() - 1;
			boolean placed = set().poleCount() == polesBefore + 1 && set().contains(id);
			Tetherline.LOGGER.info("Self-test: expected {}, placed {}, message \"{}\"", expected,
					placed ? set().position(id) : "none", TestWorld.messageAboveHotbar(client));
			Script.check("Shift and " + (anchor ? "K place an anchor: " : "J place a tether: ") + name,
					placed && set().position(id).equals(expected) && set().isAnchor(id) == anchor);
			poles.put(name, id);
		});
	}

	private void checkLinks() {
		script.run(() -> {
			Tetherline.LOGGER.info("Self-test: all poles\n{}", TetherDump.of(set()));
			checkLinked("floor", "wall", true);
			checkLinked("wall", "ceiling", true);
			checkLinked("ceiling", "slab", true);
			poles.put("last of the trail", trail.id(LAST));
			checkLinked("pane", "last of the trail", true);
			// Nothing but its own pane is between them.
			checkLinked("pane", "wall", false);
			checkLinked("pane", "slab", false);
			// On opposite sides of the pillar.
			checkLinked("pillar north", "pillar south", false);
			for (Map.Entry<String, Integer> pole : poles.entrySet()) {
				Script.check("a way to an anchor from: " + pole.getKey(),
						set().distance(pole.getValue()) < TetherSet.UNREACHABLE);
			}
		});
	}

	private void checkLinked(String one, String other, boolean expected) {
		boolean[] linked = {false};
		int otherId = poles.get(other);
		set().forEachNeighbour(poles.get(one), id -> linked[0] |= id == otherId);
		Script.check(one + " and " + other + (expected ? " are linked" : " are not linked"), linked[0] == expected);
	}

	private void beRefused() {
		holdShift(true);
		// Eight blocks from the wall, above the poles on the way.
		look(52.0, 1.5, WALL_X, 3.3, 1.5);
		press(false);
		checkRefused("out of reach", Component.translatable("tetherline.message.look_at_block"));
		look(56.8, 4.5, WALL_X, 2.8, 4.9);
		press(false);
		checkRefused("beside another pole", Refusal.TOO_CLOSE.message());
		look(56.8, 4.5, 59.6, 2.25, 4.5);
		script.run(() -> Script.check("the pole on the wall is looked at", lookedAt.id() == poles.get("wall")));
		press(false);
		checkRefused("looking at a pole, which stays", Refusal.TOO_CLOSE.message());
		holdShift(false);
		// What only a client that is wrong or lies would ask.
		request("in the air", new PolePosition(0, 40, 4, Mount.WEST, 0), WALL_X - 2, Refusal.NO_SURFACE);
		request("inside the wall", new PolePosition(0, 40, 4, Mount.WEST, 5), WALL_X, Refusal.NO_SURFACE);
		request("on the wall's far side", new PolePosition(0, 40, 7, Mount.EAST, 0), WALL_X - 1, Refusal.NO_SURFACE);
		request("far away", new PolePosition(0, 0, 4, Mount.FLOOR, 0), WALL_X - 40, Refusal.OUT_OF_REACH);
	}

	private void checkRefused(String why, Component message) {
		script.run(() -> {
			String shown = TestWorld.messageAboveHotbar(client);
			Tetherline.LOGGER.info("Self-test: the message is: {}", shown);
			Script.check("no pole " + why, set().poleCount() == polesBefore && shown.equals(message.getString()));
		});
	}

	/** Asks the server without the client's own checks. */
	private void request(String where, PolePosition place, int x, Refusal expected) {
		script.run(() -> {
			polesBefore = set().poleCount();
			PolePosition position = new PolePosition((int) originX() + x, (int) trail.y() * 16 + place.ySixteenths(),
					(int) originZ() + place.blockZ(), place.mount(), place.inset());
			ClientPlayNetworking.send(new TetherPayloads.PlaceAt(position, false));
		}).waitTicks(TICKS_TO_SHOW);
		checkRefused("where the server is asked for one " + where, expected.message());
	}

	private void removeFromWall() {
		// The head of the pole on the wall is the nearest to where a pole of the player's would stand.
		look(58.0, 4.5, 59.6, 2.25, 4.5);
		script.run(() -> Script.check("the player is connected to the pole on the wall",
				connection.probe().state() == ConnectionProbe.State.CONNECTED
						&& connection.probe().poleId() == poles.get("wall")));
		script.screenshot("mounts-looking-at-wall-pole");
		press(false);
		script.run(() -> Script.check("J alone removes the pole on the wall",
				set().poleCount() == polesBefore - 1 && !set().contains(poles.get("wall"))));
		holdShift(true);
		place("wall", false, 56.8, 4.5, WALL_X, 2.3, 4.5, WALL_X, 36, 4, Mount.WEST, 0);
		holdShift(false);
	}

	private void viewEachMount() {
		script.run(() -> {
			TestWorld.command(client, "gamemode spectator @s");
			client.gui.hud.toggle();
		});
		view("all", 49.0, 3.2, -2.0, 57.0, 1.8, 6.0);
		view("floor", 56.3, 1.3, 0.9, 57.5, 0.5, 2.5);
		view("wall", 58.2, 2.9, 2.7, 59.5, 2.25, 4.5);
		view("ceiling", 56.0, 3.6, 4.6, 57.5, 4.4, 6.5);
		view("slab", 55.2, 1.6, 6.9, 56.5, 0.9, 8.5);
		view("pane", 51.8, 2.1, 3.9, 53.1, 1.5, 5.5);
		view("pillar-north-west", 48.2, 2.9, 10.0, 50.3, 2.0, 12.3);
		view("pillar-south-east", 53.2, 2.9, 15.2, 50.8, 2.0, 12.7);
		script.run(() -> {
			use(TetherStyle.GLOW);
			client.gui.hud.toggle();
			TestWorld.command(client, "gamemode creative @s");
		}).waitTicks(TICKS_TO_ARRIVE);
	}

	/** @param y of the camera, which is at the eyes of a player who is moved by the feet */
	private void view(String name, double x, double y, double z, double targetX, double targetY, double targetZ) {
		script.run(() -> TestWorld.lookFrom(client, originX() + x,
				trail.y() + y - client.player.getEyeHeight(), originZ() + z, originX() + targetX,
				trail.y() + targetY, originZ() + targetZ)).waitTicks(TICKS_TO_ARRIVE);
		for (TetherStyle style : TetherStyle.values()) {
			script.run(() -> use(style)).waitTicks(TICKS_TO_SHOW)
					.screenshot("mounts-" + name + "-" + style.name().toLowerCase(Locale.ROOT));
		}
	}

	private void use(TetherStyle style) {
		config.style = style;
		config.save();
	}

	private void leave() {
		script.run(() -> {
			try {
				Files.writeString(client.gameDirectory.toPath().resolve(TetherDump.FILE), TetherDump.of(set()));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			client.stop();
		});
	}

	/** Stands on the field and looks at a point. */
	private void look(double fromX, double fromZ, double x, double y, double z) {
		script.run(() -> TestWorld.lookFrom(client, originX() + fromX, trail.y(), originZ() + fromZ, originX() + x,
				trail.y() + y, originZ() + z)).waitTicks(TICKS_TO_ARRIVE);
	}

	/** The game asks SDL whether Shift is down, whose state of the keyboard nothing but a real key or this changes. */
	private void holdShift(boolean down) {
		script.run(() -> {
			SDLKeyboard.SDL_GetKeyboardState().put(InputConstants.KEY_LSHIFT, (byte) (down ? 1 : 0));
			send(InputConstants.KEY_LSHIFT, 0, down);
			Script.check("Shift is " + (down ? "held" : "let go"), client.hasShiftDown() == down);
		}).waitTicks(TICKS_TO_SHOW);
	}

	/** J, or K for an anchor. */
	private void press(boolean anchor) {
		int key = anchor ? InputConstants.KEY_K : InputConstants.KEY_J;
		int character = anchor ? 'k' : 'j';
		script.run(() -> {
			polesBefore = set().poleCount();
			send(key, character, true);
		}).waitTicks(1).run(() -> send(key, character, false)).waitTicks(TICKS_TO_SHOW);
	}

	private void send(int key, int character, boolean down) {
		client.keyboardHandler.keyPress(client.getWindow().handle(), down ? InputConstants.PRESS : InputConstants.RELEASE,
				new KeyEvent(key, character, client.hasShiftDown() ? InputConstants.MOD_SHIFT : 0, false));
	}

	private double originX() {
		return trail.x(0) - 0.5;
	}

	private double originZ() {
		return trail.z(0) - 0.5;
	}

	private TetherSet set() {
		return world.tethers();
	}
}
