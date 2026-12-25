package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.LAST;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_SHOW;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.LookedAtPole;
import com.aidandevelops.tethercrumbs.client.PoleHint;
import com.aidandevelops.tethercrumbs.client.TetherActions;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.render.MarkColors;
import com.aidandevelops.tethercrumbs.render.TetherStyle;

/**
 * Marks poles with the menu and with the key alone, past the end of a trail: a tether and an anchor on the floor and on
 * a wall, and one on a ceiling. Keys and clicks go in where the game's window hands them over. Takes screenshots of the
 * menu and of the marks in every style, writes down what it left behind for {@link PlayVerifySelfTest} and quits.
 */
final class MarksSelfTest extends TrailSelfTest {
	/** Relative to the field's origin, as are all places here. */
	private static final int WALL_X = 58;
	private static final String TETHER = "tether";
	private static final String ANCHOR = "anchor";
	private static final String WALL_TETHER = "tether on the wall";
	private static final String WALL_ANCHOR = "anchor on the wall";
	private static final String CEILING_TETHER = "tether on the ceiling";

	private final LookedAtPole lookedAt;
	private final PoleHint hint;
	private final Map<String, Integer> poles = new HashMap<>();

	MarksSelfTest(TetherWorld world, TetherActions actions, LookedAtPole lookedAt, PoleHint hint) {
		super(world, actions);
		this.lookedAt = lookedAt;
		this.hint = hint;

		trail.lay(script);
		// With the setting on, Shift would have to be pressed again to stand up.
		script.run(() -> client.options.toggleCrouch().set(false))
				.run(() -> {
					trail.fill(WALL_X, 0, 0, WALL_X, 5, 12, "stone_bricks");
					trail.fill(WALL_X - 5, 4, 10, WALL_X - 1, 4, 12, "stone_bricks");
				}).waitTicks(TICKS_TO_ARRIVE);
		placePoles();
		openWithoutAColour();
		markWithTheMenu();
		markWithTheKey();
		viewMarks();
		script.run(() -> {
			TetherCrumbs.LOGGER.info("Self-test: all poles\n{}", TetherDump.of(set()));
			writeDownAndQuit();
		});
	}

	private void placePoles() {
		keyboard.holdShift(true);
		place(TETHER, InputConstants.KEY_J, 50.5, 53.5, 0, 3.5);
		place(ANCHOR, InputConstants.KEY_K, 50.5, 53.5, 0, 7.5);
		place(WALL_TETHER, InputConstants.KEY_J, 54.5, WALL_X, 1.8, 3.5);
		place(WALL_ANCHOR, InputConstants.KEY_K, 54.5, WALL_X, 1.8, 7.5);
		place(CEILING_TETHER, InputConstants.KEY_J, 52.5, 54.5, 4, 11.5);
		keyboard.holdShift(false);
	}

	private void place(String name, int key, double fromX, double x, double y, double z) {
		look(fromX, z, x, y, z);
		keyboard.press(key, 0);
		script.run(() -> {
			int id = set().nextId() - 1;
			Script.check("placed: " + name, set().contains(id) && !poles.containsValue(id) && id != trail.id(LAST));
			poles.put(name, id);
		});
	}

	private void openWithoutAColour() {
		look(50.5, 5.5, 45, 1.6, 12);
		pressMark();
		script.run(() -> {
			Script.check("looking at no pole, the key says so", !isMenuOpen() && TestWorld.messageAboveHotbar(client)
					.equals(Component.translatable("tethercrumbs.message.look_at_pole").getString()));
			Script.check("and no other mod has something on it", client.gui.screen() == null);
		});
		script.run(() -> Script.check("no colour was used yet", config.lastMarkColor == null));
		lookAt(TETHER);
		script.run(() -> {
			String first = hint.text() == null ? "" : hint.text().getString();
			String second = hint.markText() == null ? "" : hint.markText().getString();
			TetherCrumbs.LOGGER.info("Self-test: hint \"{}\", \"{}\"", first, second);
			Script.check("the hint names the key", !first.isEmpty() && second.equals("U: mark"));
		}).screenshot("marks-hint");
		keyboard.holdShift(true);
		pressMark();
		keyboard.holdShift(false);
		checkMenu("Shift and U without a last colour open the menu", true);
		pressMark();
		checkMenu("U in the menu does nothing without a last colour", true);
		keyboard.press(InputConstants.KEY_ESCAPE, 0);
		checkMenu("Escape closes the menu", false);
		checkMark("which changes nothing", TETHER, Marks.NONE);
	}

	private void markWithTheMenu() {
		pressMark();
		checkMenu("U opens the menu", true);
		script.run(() -> Script.check("the game goes on behind it", !client.isPaused()));
		script.run(() -> Script.check("it has all colours",
				DyeColor.VALUES.stream().filter(color -> find(nameOf(color)) != null).count() == Marks.COLORS));
		hover(nameOf(DyeColor.LIME));
		script.screenshot("marks-menu-first");
		click();
		checkMenu("a click on a colour closes the menu", false);
		checkMark("and marks the pole", TETHER, MarkColors.markOf(DyeColor.LIME));
		script.run(() -> Script.check("the colour is remembered", config.lastMarkColor == DyeColor.LIME));

		pressMark();
		atEveryGuiScale(scale -> script.screenshot("marks-menu-gui-scale-" + scale));
		hover(nameOf(DyeColor.RED));
		script.screenshot("marks-menu");
		click();
		checkMark("another colour replaces it", TETHER, MarkColors.markOf(DyeColor.RED));

		pressMark();
		hover(Component.translatable("tethercrumbs.mark.none"));
		script.screenshot("marks-menu-none");
		click();
		checkMark("\"No mark\" takes it away", TETHER, Marks.NONE);
		script.run(() -> Script.check("and is not the last colour", config.lastMarkColor == DyeColor.RED));

		pressMark();
		pressMark();
		checkMenu("U twice leaves no menu", false);
		checkMark("and marks with the last colour", TETHER, MarkColors.markOf(DyeColor.RED));
	}

	private void markWithTheKey() {
		int red = MarkColors.markOf(DyeColor.RED);
		keyboard.holdShift(true);
		for (String name : new String[] {ANCHOR, WALL_TETHER, WALL_ANCHOR}) {
			lookAt(name);
			pressMark();
			checkMark("Shift and U mark at once: " + name, name, red);
		}
		pressMark();
		checkMark("once more clears it", WALL_ANCHOR, Marks.NONE);
		checkMenu("all without the menu", false);
		keyboard.holdShift(false);
		script.run(() -> Script.check("the anchors are still anchors",
				set().isAnchor(poles.get(ANCHOR)) && set().isAnchor(poles.get(WALL_ANCHOR))));
		choose(WALL_ANCHOR, DyeColor.YELLOW);
		choose(ANCHOR, DyeColor.LIGHT_BLUE);
		choose(CEILING_TETHER, DyeColor.LIME);
	}

	private void choose(String name, DyeColor color) {
		lookAt(name);
		pressMark();
		hover(nameOf(color));
		click();
		checkMark("marked with " + color.getName() + ": " + name, name, MarkColors.markOf(color));
	}

	private void viewMarks() {
		startViewing();
		view("floor-tether", 51.9, 1.5, 2.3, 53.5, 0.6, 3.5);
		view("floor-anchor", 51.7, 1.6, 6.1, 53.5, 0.7, 7.5);
		view("wall-tether", 56.4, 2.5, 1.9, 57.5, 1.8, 3.5);
		view("wall-anchor", 56.1, 2.6, 5.9, 57.4, 1.8, 7.5);
		view("all", 49.0, 2.6, 1.0, 55.5, 1.0, 5.5);
		view("ceiling-tether", 52.9, 2.9, 10.3, 54.5, 3.4, 11.5);
		view("close", 53.0, 0.8, 2.8, 53.5, 0.45, 3.5);
		view("close-anchor", 53.0, 0.9, 6.7, 53.5, 0.6, 7.5);
		view("front", 54.0, 1.8, 5.5, 57.5, 1.8, 5.5);
		view("above", 53.6, 3.5, 5.5, 53.5, 0.0, 5.5);
		view("far", 24.0, 2.0, 5.5, 54.0, 1.0, 5.5);
		use(TetherStyle.GLOW);
		stopViewing();
	}

	private void view(String name, double fromX, double fromY, double fromZ, double x, double y, double z) {
		view(fromX, fromY, fromZ, x, y, z);
		inEveryStyle("marks-" + name);
	}

	/** Between the mark and the head, from the side of the trail. */
	private void lookAt(String name) {
		script.run(() -> {
			PolePosition pole = set().position(poles.get(name));
			TestWorld.lookFrom(client, pole.headX() - 3, trail.y(), pole.headZ(),
					pole.baseX() + (pole.headX() - pole.baseX()) * 0.8, pole.baseY() + (pole.headY() - pole.baseY()) * 0.8,
					pole.headZ());
		}).waitTicks(TICKS_TO_ARRIVE).run(() -> Script.check("looked at: " + name, lookedAt.id() == poles.get(name)));
	}

	private void pressMark() {
		keyboard.press(InputConstants.KEY_U, 'u');
	}

	/** Moves the mouse to the middle of a widget of the menu. */
	private void hover(Component name) {
		script.run(() -> {
			AbstractWidget widget = find(name);
			Script.check("in the menu: " + name.getString(), widget != null);
			if (widget != null) {
				Window window = client.getWindow();
				client.mouseHandler.onMove(window.handle(),
						(widget.getX() + widget.getWidth() / 2.0) * window.getScreenWidth() / window.getGuiScaledWidth(),
						(widget.getY() + widget.getHeight() / 2.0) * window.getScreenHeight() / window.getGuiScaledHeight(), 0, 0);
			}
		}).waitTicks(TICKS_TO_SHOW);
	}

	/** Where the mouse is. */
	private void click() {
		script.run(() -> clickButton(InputConstants.PRESS)).waitTicks(1).run(() -> clickButton(InputConstants.RELEASE))
				.waitTicks(TICKS_TO_SHOW);
	}

	private void clickButton(int action) {
		client.mouseHandler.onButton(client.getWindow().handle(),
				new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0), action);
	}

	private @Nullable AbstractWidget find(Component name) {
		if (client.gui.screen() != null) {
			for (GuiEventListener child : client.gui.screen().children()) {
				if (child instanceof AbstractWidget widget && widget.getMessage().equals(name)) {
					return widget;
				}
			}
		}
		return null;
	}

	private static Component nameOf(DyeColor color) {
		return Component.translatable("color.minecraft." + color.getName());
	}

	private void checkMenu(String what, boolean open) {
		script.run(() -> {
			TetherCrumbs.LOGGER.info("Self-test: the screen is {}", client.gui.screen());
			Script.check(what, isMenuOpen() == open && (open || client.gui.screen() == null));
		});
	}

	private boolean isMenuOpen() {
		return client.gui.screen() != null
				&& client.gui.screen().getTitle().equals(Component.translatable("tethercrumbs.mark.title"));
	}

	private void checkMark(String what, String name, int expected) {
		script.run(() -> Script.check(what, set().mark(poles.get(name)) == expected));
	}
}
