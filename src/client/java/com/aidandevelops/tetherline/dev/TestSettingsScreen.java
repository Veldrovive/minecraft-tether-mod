package com.aidandevelops.tetherline.dev;

import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.gui.YACLScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import com.aidandevelops.tetherline.compat.YaclConfigScreen;

/** The settings screen for the self-tests: what it shows, and changing a setting in it. */
final class TestSettingsScreen {
	private TestSettingsScreen() {
	}

	static void open(Minecraft client) {
		client.gui.setScreen(YaclConfigScreen.create(null));
	}

	static void checkOption(Minecraft client, String name, Object value, boolean available) {
		Option<?> option = option(client, name);
		Script.check("the setting " + name + " shows " + value + (available ? " and can" : " and cannot") + " be changed",
				option.pendingValue().equals(value) && option.available() == available);
	}

	/** Does what moving a slider and pressing the button that saves do. */
	static void change(Minecraft client, String name, int value) {
		@SuppressWarnings("unchecked")
		Option<Integer> option = (Option<Integer>) option(client, name);
		option.requestSet(value);
		option.applyValue();
		settings(client).saveFunction().run();
	}

	private static Option<?> option(Minecraft client, String name) {
		Component label = Component.translatable("tetherline.config." + name);
		return settings(client).categories().stream()
				.flatMap(category -> category.groups().stream()).flatMap(group -> group.options().stream())
				.filter(candidate -> candidate.name().equals(label)).findFirst().orElseThrow();
	}

	private static YetAnotherConfigLib settings(Minecraft client) {
		return ((YACLScreen) client.gui.screen()).config;
	}
}
