package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.TestTrail.TICKS_TO_SHOW;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.sdl.SDLKeyboard;

/** Presses keys where the game's window hands them over, so also through what other mods do with them; and mouse buttons. */
final class TestKeyboard {
	private final Minecraft client = Minecraft.getInstance();
	private final Script script;

	TestKeyboard(Script script) {
		this.script = script;
	}

	/** The game asks SDL whether Shift is down, whose state of the keyboard nothing but a real key or this changes. */
	void holdShift(boolean down) {
		script.run(() -> {
			SDLKeyboard.SDL_GetKeyboardState().put(InputConstants.KEY_LSHIFT, (byte) (down ? 1 : 0));
			send(InputConstants.KEY_LSHIFT, 0, down);
			Script.check("Shift is " + (down ? "held" : "let go"), client.hasShiftDown() == down);
		}).waitTicks(TICKS_TO_SHOW);
	}

	void press(int key, int character) {
		script.run(() -> send(key, character, true)).waitTicks(1).run(() -> send(key, character, false))
				.waitTicks(TICKS_TO_SHOW);
	}

	/** At once. For a mouse button: only from the key mapping on is it what a player's press goes through. */
	void hold(KeyMapping button) {
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(button);
		KeyMapping.set(key, true);
		KeyMapping.click(key);
	}

	void letGo(KeyMapping button) {
		KeyMapping.set(KeyMappingHelper.getBoundKeyOf(button), false);
	}

	private void send(int key, int character, boolean down) {
		client.keyboardHandler.keyPress(client.getWindow().handle(), down ? InputConstants.PRESS : InputConstants.RELEASE,
				new KeyEvent(key, character, client.hasShiftDown() ? InputConstants.MOD_SHIFT : 0, false));
	}
}
