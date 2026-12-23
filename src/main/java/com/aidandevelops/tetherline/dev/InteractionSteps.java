package com.aidandevelops.tetherline.dev;

import static com.aidandevelops.tetherline.dev.TestTrail.LAST;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_ARRIVE;
import static com.aidandevelops.tetherline.dev.TestTrail.TICKS_TO_SHOW;

import java.util.Arrays;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.InputType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.TetherlineClient;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.client.LookedAtPole;
import com.aidandevelops.tetherline.client.PlayerConnection;
import com.aidandevelops.tetherline.client.PoleHint;
import com.aidandevelops.tetherline.client.SpoolGauge;
import com.aidandevelops.tetherline.client.TetherWorld;
import com.aidandevelops.tetherline.core.TetherSet;

/**
 * The part of {@link PlaySelfTest} about the pole looked at and the inventory button. Presses keys and buttons the way the
 * game's own input handlers do, so everything from the key mapping on is what a player's press goes through.
 */
final class InteractionSteps {
	/** A pole away from the trail, on the same field: blocks from the last pole. */
	private static final int POLE_AT = 15;
	/** The player looks at it from here. A block stands right behind it, still within the player's reach. */
	private static final int VIEW_DISTANCE = 3;
	/** The key itself, and the character it stands for: some of the game's code goes by the one and some by the other. */
	private static final KeyEvent ENTER = new KeyEvent(InputConstants.KEY_RETURN, '\r', 0, false);
	private static final KeyEvent TAB = new KeyEvent(InputConstants.KEY_TAB, '\t', 0, false);
	private static final String BLOCK = "stone";
	private static final String GRASS = "short_grass";

	private final Minecraft client = Minecraft.getInstance();
	private final TetherlineConfig config = TetherlineConfig.get();
	private final Script script;
	private final TestTrail trail;
	private final TetherWorld world;
	private final PlayerConnection connection;
	private final LookedAtPole lookedAt;
	private final PoleHint hint;
	private int pole;
	private int polesBefore;
	private int recipeBookBefore;

	InteractionSteps(Script script, TestTrail trail, TetherWorld world, PlayerConnection connection,
			LookedAtPole lookedAt, PoleHint hint) {
		this.script = script;
		this.trail = trail;
		this.world = world;
		this.connection = connection;
		this.lookedAt = lookedAt;
		this.hint = hint;
	}

	/** Leaves the tethers as they were. */
	void add() {
		lookAndPressKeys();
		click();
		hold();
		clickWithSettingOff();
		blockTheView();
		lookThroughGrass();
		useInventoryButton();
	}

	private void lookAndPressKeys() {
		placeAndLook();
		script.run(() -> checkHint("a pole", "Left Button or J: remove   K: make anchor"))
				.screenshot("play-20-hint-pole").run(() -> press(ownKey("place_anchor"))).waitTicks(TICKS_TO_SHOW)
				.run(() -> {
					release(ownKey("place_anchor"));
					Script.check("K makes the pole looked at an anchor", set().isAnchor(pole));
					checkHint("an anchor", "Left Button or J: remove   K: make tether");
				}).screenshot("play-21-hint-anchor").run(() -> client.gui.hud.toggle()).waitTicks(TICKS_TO_SHOW)
				.screenshot("play-22-hint-hud-hidden").run(() -> client.gui.hud.toggle());
		lookAtSky();
		script.run(() -> Script.check("looking elsewhere, there is no pole and no hint", nothingLookedAt()))
				.screenshot("play-23-hint-gone");
		lookAtPole();
		script.run(() -> press(ownKey("place_tether"))).waitTicks(TICKS_TO_SHOW).run(() -> {
			release(ownKey("place_tether"));
			Script.check("J removes the pole looked at", !set().contains(pole));
			checkBlockBehind("J leaves the block behind alone", true);
			Script.check("the hint is gone with the pole", nothingLookedAt());
		});
	}

	private void click() {
		placeAndLook();
		script.run(() -> press(client.options.keyAttack)).waitTicks(1).run(() -> {
			Script.check("a click removes the pole looked at", !set().contains(pole));
			Script.check("without swinging the arm", !client.player.isSwinging());
			// Without the mouse the game does not mine while the button is held, and the next check proves less.
			TetherlineClient.LOGGER.info("Self-test: the game has the mouse: {}", client.mouseHandler.isMouseGrabbed());
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			checkBlockBehind("the block behind stands, though the button is still down", true);
			Script.check("and is not being mined", !client.gameMode.isDestroying());
			release(client.options.keyAttack);
			press(client.options.keyAttack);
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			release(client.options.keyAttack);
			checkBlockBehind("the next click hits it", false);
		});
	}

	private void hold() {
		placeAndLook();
		lookAtSky();
		script.run(() -> press(client.options.keyAttack));
		lookAtPole();
		script.run(() -> {
			release(client.options.keyAttack);
			Script.check("a button held down since before does not remove the pole", lookedAt.id() == pole);
		});
		removePole();
	}

	private void clickWithSettingOff() {
		script.run(() -> {
			config.clickRemovesPole = false;
			config.save();
		});
		placeAndLook();
		script.run(() -> {
			checkHint("a pole that cannot be clicked", "J: remove   K: make anchor");
			press(client.options.keyAttack);
		}).screenshot("play-24-hint-without-click").waitTicks(TICKS_TO_SHOW).run(() -> {
			release(client.options.keyAttack);
			Script.check("with the setting off a click does nothing to the pole", set().contains(pole));
			checkBlockBehind("but hits the block behind", false);
			config.clickRemovesPole = true;
			config.save();
		});
		removePole();
	}

	private void blockTheView() {
		placeAndLook();
		script.run(() -> {
			setBlock(1, 0, BLOCK);
			setBlock(1, 1, BLOCK);
		}).waitTicks(TICKS_TO_SHOW)
				.run(() -> Script.check("behind a block the pole is not looked at", nothingLookedAt()))
				.screenshot("play-25-block-in-front").run(() -> {
					setBlock(1, 0, "air");
					setBlock(1, 1, "air");
				}).waitTicks(TICKS_TO_SHOW)
				.run(() -> Script.check("with the block gone it is again", lookedAt.id() == pole))
				.run(() -> TestWorld.command(client, "summon armor_stand %.2f %.2f %.2f".formatted(poleX() + 1.0, trail.y(),
						trail.z(LAST)))).waitTicks(TICKS_TO_SHOW)
				.run(() -> Script.check("behind an entity the pole is not looked at", nothingLookedAt()))
				.run(() -> TestWorld.command(client, "kill @e[type=armor_stand]")).waitTicks(TICKS_TO_ARRIVE);
		removePole();
	}

	/** Grass in the pole's own block and in the one before it, which the game then has under the crosshair. */
	private void lookThroughGrass() {
		placeAndLook();
		script.run(() -> {
			setBlock(0, 0, GRASS);
			setBlock(1, 0, GRASS);
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			Script.check("the game has the grass before the pole under the crosshair",
					client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
							&& hit.getBlockPos().equals(blockAt(1, 0)) && isGrass(1));
			Script.check("in grass the pole is looked at", lookedAt.id() == pole);
			checkHint("a pole in grass", "Left Button or J: remove   K: make anchor");
		}).screenshot("play-26-pole-in-grass").run(() -> press(client.options.keyAttack)).waitTicks(TICKS_TO_SHOW)
				.run(() -> {
					Script.check("a click removes the pole in grass", !set().contains(pole));
					Script.check("the grass still stands, though the button is still down", isGrass(0) && isGrass(1));
					release(client.options.keyAttack);
					setBlock(0, 0, "air");
					setBlock(1, 0, "air");
				}).waitTicks(TICKS_TO_SHOW);
	}

	/** With a pole near, so that the spool would be on the screen if the button did not take its place. */
	private void useInventoryButton() {
		placeAndLook();
		script.run(() -> {
			setBlock(-1, 0, "air");
			TestWorld.command(client, "gamemode survival @a");
			TestWorld.command(client, "give @a stone 5");
			polesBefore = set().poleCount();
		}).waitTicks(TICKS_TO_SHOW);
		lookAtInventoryButton();
		openInventory(InventoryScreen.class);
		script.run(() -> clickOn(button())).waitTicks(TICKS_TO_SHOW).run(() -> checkAnchorPlaced("a click"))
				.screenshot("play-40-anchor-from-inventory");
		openInventory(InventoryScreen.class);
		script.run(() -> {
			focusWithTab();
			client.gui.screen().keyPressed(ENTER);
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			Script.check("where a pole stands it places none, pressed with the Enter key",
					set().poleCount() == polesBefore + 1);
			Script.check("and closes the inventory all the same", client.gui.screen() == null);
		}).screenshot("play-41-refused-from-inventory").run(() -> set().remove(poleAtFeet()));
		clickWithItemInHand();
		script.run(() -> {
			set().remove(poleAtFeet());
			config.spoolCorner = TetherlineConfig.Corner.BOTTOM_LEFT;
			config.save();
		});
		openInventory(InventoryScreen.class);
		script.run(() -> checkButtonPlace("in the left corner")).run(this::clickRecipeBook).waitTicks(TICKS_TO_SHOW)
				.run(() -> checkButtonPlace("in the left corner, recipe book open")).screenshot("play-42-left-corner")
				.run(this::clickRecipeBook).run(() -> {
					client.gui.screen().onClose();
					config.spoolCorner = TetherlineConfig.Corner.BOTTOM_RIGHT;
					config.save();
					TestWorld.command(client, "gamemode creative @a");
				}).waitTicks(TICKS_TO_ARRIVE);
		openInventory(CreativeModeInventoryScreen.class);
		script.run(() -> checkButtonPlace("creative")).screenshot("play-43-creative").run(() -> {
			Script.check("the Tab key comes to the button, creative", focusWithTab());
		}).waitTicks(TICKS_TO_SHOW).screenshot("play-44-creative-highlighted").run(() -> clickOn(button()))
				.waitTicks(TICKS_TO_SHOW).run(() -> checkAnchorPlaced("a click in creative")).run(() -> {
					set().remove(poleAtFeet());
					config.showInventoryButton = false;
					config.save();
				});
		openInventory(CreativeModeInventoryScreen.class);
		script.run(() -> {
			Script.check("with the setting off there is no button", button() == null);
		}).screenshot("play-45-setting-off").run(() -> {
			client.gui.screen().onClose();
			config.showInventoryButton = true;
			config.save();
		}).waitTicks(TICKS_TO_SHOW);
		removePole();
	}

	private void lookAtInventoryButton() {
		script.screenshot("play-30-spool-before-inventory");
		openInventory(InventoryScreen.class);
		script.run(() -> {
			Script.check("a pole is near, so there would be a spool",
					connection.spool().state(Util.getMillis()) == SpoolGauge.State.CONNECTED);
			checkButtonPlace("recipe book closed");
			recipeBookBefore = recipeBook().getX();
		}).screenshot("play-31-inventory").run(this::clickRecipeBook).waitTicks(TICKS_TO_SHOW).run(() -> {
			Script.check("the recipe book pushes the panel aside", recipeBook().getX() != recipeBookBefore);
			checkButtonPlace("recipe book open");
		}).screenshot("play-32-inventory-recipe-book").run(this::clickRecipeBook).waitTicks(TICKS_TO_SHOW)
				.run(() -> Script.check("the Tab key comes to the button", focusWithTab())).waitTicks(TICKS_TO_SHOW)
				.run(() -> Script.check("and lights it up", button().isHighlighted()))
				.screenshot("play-33-inventory-tooltip");
		for (int guiScale = 1; guiScale <= 4; guiScale++) {
			int scale = guiScale;
			script.run(() -> client.options.guiScale().set(scale)).waitTicks(TICKS_TO_SHOW)
					.run(() -> checkButtonPlace("GUI scale " + scale)).screenshot("play-34-button-gui-scale-" + scale)
					.run(this::focusWithTab).waitTicks(TICKS_TO_SHOW)
					.screenshot("play-35-highlighted-gui-scale-" + scale);
		}
		script.run(() -> client.options.guiScale().set(0)).waitTicks(TICKS_TO_SHOW)
				.run(() -> client.gui.screen().onClose()).waitTicks(TICKS_TO_SHOW);
	}

	/** Outside the panel a click throws what is held on the cursor. One on the button must not. */
	private void clickWithItemInHand() {
		openInventory(InventoryScreen.class);
		script.run(() -> {
			// Not with a click: the screen looks for the slot under the real mouse.
			client.gameMode.handleContainerInput(inventory().getMenu().containerId, slotWith(Items.STONE).index, 0,
					ContainerInput.PICKUP, client.player);
			Script.check("an item is held on the cursor", inventory().getMenu().getCarried().is(Items.STONE));
			clickOn(button());
		}).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			checkAnchorPlaced("a click with an item held");
			Script.check("the item is back in the inventory", client.player.getInventory().countItem(Items.STONE) == 5);
		});
	}

	private void checkAnchorPlaced(String by) {
		Script.check(by + " on the button places an anchor",
				set().poleCount() == polesBefore + 1 && set().isAnchor(poleAtFeet()));
		Script.check("and closes the inventory", client.gui.screen() == null);
	}

	/** Puts up a pole with a block behind it and goes to look at it. */
	private void placeAndLook() {
		script.run(() -> TestWorld.lookFrom(client, poleX(), trail.y(), trail.z(LAST), poleX() + 9.0, trail.y() + 1.6,
				trail.z(LAST))).waitTicks(TICKS_TO_ARRIVE).run(() -> {
			polesBefore = set().poleCount();
			setBlock(-1, 0, BLOCK);
			press(ownKey("place_tether"));
		}).waitTicks(TICKS_TO_SHOW).run(() -> {
			release(ownKey("place_tether"));
			Script.check("J places a pole", set().poleCount() == polesBefore + 1);
			pole = poleAtFeet();
		});
		lookAtPole();
		script.run(() -> Script.check("the pole is looked at", lookedAt.id() == pole));
	}

	private void lookAtPole() {
		script.run(() -> TestWorld.lookFrom(client, poleX() + VIEW_DISTANCE, trail.y(), trail.z(LAST), poleX(),
				trail.y() + 0.5, trail.z(LAST))).waitTicks(TICKS_TO_ARRIVE);
	}

	private void lookAtSky() {
		script.run(() -> TestWorld.lookFrom(client, poleX() + VIEW_DISTANCE, trail.y(), trail.z(LAST), poleX(),
				trail.y() + 9.0, trail.z(LAST))).waitTicks(TICKS_TO_ARRIVE);
	}

	private void removePole() {
		script.run(() -> set().remove(pole));
	}

	private void openInventory(Class<? extends Screen> expected) {
		script.run(() -> press(client.options.keyInventory)).waitFor("the inventory opens",
				() -> expected.isInstance(client.gui.screen())).waitTicks(TICKS_TO_SHOW)
				.run(() -> release(client.options.keyInventory));
	}

	private void checkHint(String of, String expected) {
		Component text = hint.text();
		String shown = text == null ? "nothing" : text.getString();
		TetherlineClient.LOGGER.info("Self-test: the hint is: {}", shown);
		Script.check("the hint for " + of, shown.equals(expected));
	}

	private boolean nothingLookedAt() {
		return lookedAt.id() == TetherSet.NO_POLE && hint.text() == null;
	}

	private void checkBlockBehind(String what, boolean stands) {
		Script.check(what, client.level.getBlockState(blockAt(-1, 0)).isAir() != stands);
	}

	private boolean isGrass(int dx) {
		return client.level.getBlockState(blockAt(dx, 0)).is(Blocks.SHORT_GRASS);
	}

	/** Where the spool is with the default offsets and size, and on top of no slot and no widget of the game or another mod. */
	private void checkButtonPlace(String when) {
		Screen screen = client.gui.screen();
		AbstractWidget button = button();
		ScreenRectangle place = button.getRectangle();
		TetherlineClient.LOGGER.info("Self-test: the button, {}: {} on a screen of {} x {}", when, place, screen.width,
				screen.height);
		int left = config.spoolCorner.right ? screen.width - 4 - 12 : 4;
		Script.check("the button is in the spool's place, " + when,
				place.equals(new ScreenRectangle(left, screen.height - 4 - 14, 12, 14)));
		boolean free = true;
		for (AbstractWidget widget : Screens.getWidgets(screen)) {
			ScreenRectangle other = widget.getRectangle();
			TetherlineClient.LOGGER.info("Self-test: widget {} \"{}\" at {}", widget.getClass().getName(),
					widget.getMessage().getString(), other);
			free &= widget == button || !other.overlaps(place);
		}
		Script.check("the button is on top of nothing, " + when, free);
		// Nothing is under the mouse while the keyboard is in use.
		client.setLastInputType(InputType.MOUSE);
		GuiEventListener clicked = screen.getChildAt(place.left() + 6, place.top() + 7).orElse(null);
		TetherlineClient.LOGGER.info("Self-test: a click there goes to {}", clicked);
		Script.check("a click there goes to the button, " + when, clicked == button);
	}

	/** As a player without a mouse gets there. */
	private boolean focusWithTab() {
		client.setLastInputType(InputType.KEYBOARD_TAB);
		Screen screen = client.gui.screen();
		for (int presses = 1; presses <= 30; presses++) {
			screen.keyPressed(TAB);
			if (button().isFocused()) {
				TetherlineClient.LOGGER.info("Self-test: the button has the focus after {} presses of Tab", presses);
				return true;
			}
		}
		return false;
	}

	private void clickRecipeBook() {
		clickOn(recipeBook());
	}

	private AbstractWidget recipeBook() {
		// Vanilla's class for it is private.
		return Screens.getWidgets(client.gui.screen()).stream()
				.filter(widget -> widget.getClass().getSimpleName().equals("RecipeBookToggleButton")).findFirst()
				.orElseThrow();
	}

	private Slot slotWith(Item item) {
		return inventory().getMenu().slots.stream().filter(slot -> slot.getItem().is(item)).findFirst().orElseThrow();
	}

	private void clickOn(AbstractWidget widget) {
		MouseButtonEvent event = new MouseButtonEvent(widget.getX() + widget.getWidth() / 2.0,
				widget.getY() + widget.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
		Screen screen = client.gui.screen();
		// As the game does first; without it nothing is under the mouse.
		client.setLastInputType(InputType.MOUSE);
		screen.mouseClicked(event, false);
		screen.mouseReleased(event);
	}

	private InventoryScreen inventory() {
		return (InventoryScreen) client.gui.screen();
	}

	private @Nullable AbstractWidget button() {
		Component name = Component.translatable("tetherline.inventory.place_anchor");
		return Screens.getWidgets(client.gui.screen()).stream().filter(widget -> widget.getMessage().equals(name))
				.findFirst().orElse(null);
	}

	private KeyMapping ownKey(String name) {
		return Arrays.stream(client.options.keyMappings)
				.filter(mapping -> mapping.getName().equals("key.tetherline." + name)).findFirst().orElseThrow();
	}

	private static void press(KeyMapping mapping) {
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(mapping);
		KeyMapping.set(key, true);
		KeyMapping.click(key);
	}

	private static void release(KeyMapping mapping) {
		KeyMapping.set(KeyMappingHelper.getBoundKeyOf(mapping), false);
	}

	/** @param dx blocks from the pole toward the player */
	private void setBlock(int dx, int dy, String block) {
		BlockPos position = blockAt(dx, dy);
		TestWorld.command(client, "setblock %d %d %d %s".formatted(position.getX(), position.getY(), position.getZ(), block));
	}

	private BlockPos blockAt(int dx, int dy) {
		return BlockPos.containing(poleX() + dx, trail.y() + dy, trail.z(LAST));
	}

	private double poleX() {
		return trail.x(LAST) + POLE_AT;
	}

	private int poleAtFeet() {
		return set().nearestPoles(client.player.getX(), client.player.getY(), client.player.getZ(), 1.0, 1).getInt(0);
	}

	private TetherSet set() {
		return world.tethers();
	}
}
