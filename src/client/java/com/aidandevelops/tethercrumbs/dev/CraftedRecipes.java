package com.aidandevelops.tethercrumbs.dev;

import static com.aidandevelops.tethercrumbs.dev.CraftedField.ANCHOR_TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TORCH_ANCHOR_TETHER;
import static com.aidandevelops.tethercrumbs.dev.CraftedField.TORCH_TETHER;

import java.util.Arrays;
import java.util.List;

import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import com.aidandevelops.tethercrumbs.TetherCrumbs;

/** Asks the server of a single-player save what it makes of the ingredients of the second jar's recipes. */
final class CraftedRecipes {
	private final IntegratedServer server;

	CraftedRecipes(IntegratedServer server) {
		this.server = server;
	}

	void check() {
		check("an iron nugget over a stick", TETHER, 4, Items.IRON_NUGGET, Items.STICK);
		check("coal over an iron nugget over a stick", TORCH_TETHER, 4, Items.COAL, Items.IRON_NUGGET, Items.STICK);
		check("charcoal over an iron nugget over a stick", TORCH_TETHER, 4, Items.CHARCOAL, Items.IRON_NUGGET, Items.STICK);
		check("a tether alone", ANCHOR_TETHER, 1, item(TETHER));
		check("an anchor tether alone", TETHER, 1, item(ANCHOR_TETHER));
		check("a torch tether alone", TORCH_ANCHOR_TETHER, 1, item(TORCH_TETHER));
		check("a torch anchor tether alone", TORCH_TETHER, 1, item(TORCH_ANCHOR_TETHER));
	}

	/** @param column from top to bottom */
	private void check(String ingredients, String result, int count, Item... column) {
		List<ItemStack> stacks = Arrays.stream(column).map(ItemStack::new).toList();
		CraftingInput input = CraftingInput.of(1, stacks.size(), stacks);
		ItemStack made = server.submit(() -> server.getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, input, server.overworld())
				.map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY)).join();
		TetherCrumbs.LOGGER.info("Self-test: {} gives {}", ingredients, made);
		Script.check("%s gives %d %s".formatted(ingredients, count, result), made.is(item(result)) && made.getCount() == count);
	}

	private static Item item(String name) {
		return BuiltInRegistries.ITEM.getValue(CraftedField.id(name));
	}
}
