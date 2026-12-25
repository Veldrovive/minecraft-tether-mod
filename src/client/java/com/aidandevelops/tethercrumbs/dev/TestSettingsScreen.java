package com.aidandevelops.tethercrumbs.dev;

import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.gui.YACLScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.network.chat.Component;

import com.aidandevelops.tethercrumbs.compat.YaclConfigScreen;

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

	static TabNavigationBar tabBar(Minecraft client) {
		return client.gui.screen().children().stream().filter(TabNavigationBar.class::isInstance)
				.map(TabNavigationBar.class::cast).findFirst().orElseThrow();
	}

	/** Does what setting an option and pressing the button that saves do. */
	static <T> void change(Minecraft client, String name, T value) {
		@SuppressWarnings("unchecked")
		Option<T> option = (Option<T>) option(client, name);
		option.requestSet(value);
		option.applyValue();
		settings(client).saveFunction().run();
	}

	private static Option<?> option(Minecraft client, String name) {
		Component label = Component.translatable("tethercrumbs.config." + name);
		return settings(client).categories().stream()
				.flatMap(category -> category.groups().stream())
				.<Option<?>>flatMap(group -> group.options().stream())
				.filter(candidate -> candidate.name().equals(label)).findFirst().orElseThrow();
	}

	private static YetAnotherConfigLib settings(Minecraft client) {
		return ((YACLScreen) client.gui.screen()).config;
	}
}
