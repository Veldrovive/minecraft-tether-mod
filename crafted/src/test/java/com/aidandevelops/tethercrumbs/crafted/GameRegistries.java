package com.aidandevelops.tethercrumbs.crafted;

import java.lang.reflect.Field;

import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The game's own registries with the mod's blocks and items in them. In the game Fabric keeps the registries open until the
 * mods have registered; here they have to be opened again.
 */
final class GameRegistries {
	private static boolean filled;

	private GameRegistries() {
	}

	static synchronized void fill() throws ReflectiveOperationException {
		if (filled) {
			return;
		}
		filled = true;
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		open(BuiltInRegistries.BLOCK);
		open(BuiltInRegistries.ITEM);
		CraftedBlocks.register();
		BuiltInRegistries.BLOCK.freeze();
		BuiltInRegistries.ITEM.freeze();
		// Fabric does the first two and the game the third when they start.
		for (Block block : new Block[] {CraftedBlocks.TETHER, CraftedBlocks.TORCH_TETHER, CraftedBlocks.LINE_LIGHT}) {
			block.getStateDefinition().getPossibleStates().forEach(state -> state.initCache());
		}
		BuiltInRegistries.ITEM.forEach(item -> {
			if (item instanceof PoleItem poleItem) {
				poleItem.registerBlocks(Item.BY_BLOCK, poleItem);
			}
		});
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
				.forEach(DataComponentInitializers.PendingComponents::apply);
	}

	private static <T> void open(Registry<T> registry) throws ReflectiveOperationException {
		MappedRegistry<T> open = new MappedRegistry<>(registry.key(), Lifecycle.stable(), true);
		for (String name : new String[] {"frozen", "unregisteredIntrusiveHolders", "allTags"}) {
			Field field = MappedRegistry.class.getDeclaredField(name);
			field.setAccessible(true);
			field.set(registry, field.get(open));
		}
	}
}
