package com.aidandevelops.tethercrumbs.crafted;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.core.PoleKinds;

/** The blocks and items, in the first mod's namespace. */
final class CraftedBlocks {
	static final String TETHER_ID = "tether";
	static final String TORCH_TETHER_ID = "torch_tether";
	static final String ANCHOR_TETHER_ID = "anchor_tether";
	static final String TORCH_ANCHOR_TETHER_ID = "torch_anchor_tether";
	static final String LINE_LIGHT_ID = "line_light";
	private static final int TORCH_LIGHT = 14;
	private static final int LINE_LIGHT_LEVEL = 10;

	static final PoleBlock TETHER = register(TETHER_ID, properties -> new TetherBlock(PoleKinds.TETHER, properties),
			poleProperties());
	static final PoleBlock TORCH_TETHER = register(TORCH_TETHER_ID,
			properties -> new PoleBlock(PoleKinds.TORCH_TETHER, properties), poleProperties().lightLevel(state -> TORCH_LIGHT));
	static final Block LINE_LIGHT = register(LINE_LIGHT_ID, LineLightBlock::new, BlockBehaviour.Properties.of().replaceable()
			.noCollision().instabreak().noLootTable().noSound().noTerrainParticles().lightLevel(state -> LINE_LIGHT_LEVEL)
			.pushReaction(PushReaction.POPPED));

	/** In the order they have in the creative inventory. */
	private static final List<PoleItem> POLE_ITEMS = new ArrayList<>();

	private CraftedBlocks() {
	}

	/** Loading this class registers the blocks. */
	static void register() {
		registerItem(TETHER_ID, TETHER, false);
		registerItem(TORCH_TETHER_ID, TORCH_TETHER, false);
		registerItem(ANCHOR_TETHER_ID, TETHER, true);
		registerItem(TORCH_ANCHOR_TETHER_ID, TORCH_TETHER, true);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(
				output -> output.insertAfter(Items.REDSTONE_TORCH, POLE_ITEMS.toArray(ItemLike[]::new)));
	}

	/** The item that places such a pole. */
	static PoleItem item(PoleBlock block, boolean isAnchor) {
		return POLE_ITEMS.stream().filter(item -> item.getBlock() == block && item.isAnchor == isAnchor).findFirst().orElseThrow();
	}

	/** As a torch. */
	private static BlockBehaviour.Properties poleProperties() {
		return BlockBehaviour.Properties.of().noCollision().instabreak().sound(BlockSoundSets.WOOD)
				.pushReaction(PushReaction.POPPED);
	}

	private static <T extends Block> T register(String name, Function<BlockBehaviour.Properties, T> block,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, block.apply(properties.setId(key)));
	}

	private static void registerItem(String name, PoleBlock block, boolean isAnchor) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		Item.Properties properties = new Item.Properties().setId(key);
		// The block has one name, that of the plain pole.
		properties = isAnchor ? properties.useItemDescriptionPrefix() : properties.useBlockDescriptionPrefix();
		POLE_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, key, new PoleItem(block, isAnchor, properties)));
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, name);
	}
}
