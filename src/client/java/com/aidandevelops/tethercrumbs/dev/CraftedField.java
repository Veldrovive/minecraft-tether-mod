package com.aidandevelops.tethercrumbs.dev;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.client.TetherWorld;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * The blocks and items of the second jar on the field of a {@link TestTrail}, as this client sees them. That jar is known
 * here by the names of its things alone. Places are relative to the field's origin; everything is done and answered at once.
 */
final class CraftedField {
	static final String TETHER = "tether";
	static final String TORCH_TETHER = "torch_tether";
	static final String ANCHOR_TETHER = "anchor_tether";
	static final String TORCH_ANCHOR_TETHER = "torch_anchor_tether";
	static final String LINE_LIGHT = "line_light";

	/** What is looked through for blocks and items: more than these tests use of the field. */
	private static final int MIN_X = -10;
	private static final int MAX_X = 45;
	private static final int MIN_Y = -2;
	private static final int MAX_Y = 10;
	private static final int MIN_Z = -14;
	private static final int MAX_Z = 18;

	private final Minecraft client = Minecraft.getInstance();
	private final TetherWorld world;
	private final TestTrail trail;

	CraftedField(TetherWorld world, TestTrail trail) {
		this.world = world;
		this.trail = trail;
	}

	static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, name);
	}

	BlockPos cell(int x, int y, int z) {
		return new BlockPos(trail.originX() + x, (int) trail.y() + y, trail.originZ() + z);
	}

	PolePosition position(int x, int y, int z, Mount mount) {
		BlockPos cell = cell(x, y, z);
		return new PolePosition(cell.getX(), cell.getY(), cell.getZ(), mount);
	}

	// Blocks

	void setBlock(int x, int y, int z, String block) {
		BlockPos cell = cell(x, y, z);
		TestWorld.command(client, "setblock %d %d %d %s".formatted(cell.getX(), cell.getY(), cell.getZ(), block));
	}

	BlockState state(BlockPos cell) {
		return client.level.getBlockState(cell);
	}

	/** @param block the name of one of the second jar's */
	static boolean is(BlockState state, String block) {
		return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id(block));
	}

	private static boolean isPole(BlockState state) {
		return is(state, TETHER) || is(state, TORCH_TETHER);
	}

	/** The value as it is written in commands, or an empty text if the block has no such property. */
	static String property(BlockState state, String name) {
		Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
		return property == null ? "" : valueOf(state, property);
	}

	private static <T extends Comparable<T>> String valueOf(BlockState state, Property<T> property) {
		return property.getName(state.getValue(property));
	}

	int blockLight(BlockPos cell) {
		return client.level.getBrightness(LightLayer.BLOCK, cell);
	}

	Set<BlockPos> lineLights() {
		return find(state -> is(state, LINE_LIGHT));
	}

	Set<BlockPos> poleBlocks() {
		return find(CraftedField::isPole);
	}

	/** Every block of the second jar on the field as text, one a line, so that two games can be compared. */
	String blocks() {
		Set<BlockPos> cells = new TreeSet<>(poleBlocks());
		cells.addAll(lineLights());
		return cells.stream().map(cell -> cell.toShortString() + ": " + state(cell) + "\n").collect(Collectors.joining());
	}

	private Set<BlockPos> find(Predicate<BlockState> wanted) {
		Set<BlockPos> found = new HashSet<>();
		for (BlockPos cell : BlockPos.betweenClosed(cell(MIN_X, MIN_Y, MIN_Z), cell(MAX_X, MAX_Y, MAX_Z))) {
			if (wanted.test(state(cell))) {
				found.add(cell.immutable());
			}
		}
		return found;
	}

	// Poles

	/** Its id, or {@link TetherSet#NO_POLE}. */
	int poleIn(int x, int y, int z) {
		BlockPos cell = cell(x, y, z);
		return world.tethers().poleInCell(cell.getX(), cell.getY(), cell.getZ());
	}

	/** Whether the block is there and the set has the same pole: of its kind, mounted as it is, and an anchor or not. */
	boolean stands(int x, int y, int z, Mount mount, String block, boolean anchor) {
		BlockState state = state(cell(x, y, z));
		TetherSet set = world.tethers();
		int pole = poleIn(x, y, z);
		return is(state, block) && property(state, "facing").equals(facing(mount))
				&& property(state, "anchor").equals(String.valueOf(anchor)) && pole != TetherSet.NO_POLE
				&& set.position(pole).equals(position(x, y, z, mount)) && set.isAnchor(pole) == anchor
				&& set.kind(pole) == (block.equals(TORCH_TETHER) ? PoleKinds.TORCH_TETHER : PoleKinds.TETHER);
	}

	/** The way the block of a pole points. */
	private static String facing(Mount mount) {
		return switch (mount) {
			case FLOOR -> "up";
			case CEILING -> "down";
			default -> mount.name().toLowerCase(Locale.ROOT);
		};
	}

	/** Whether neither the block nor the pole is there. */
	boolean isGone(int x, int y, int z) {
		return poleIn(x, y, z) == TetherSet.NO_POLE && !isPole(state(cell(x, y, z)));
	}

	/** What there is in a cell, for the log. */
	String describe(int x, int y, int z) {
		TetherSet set = world.tethers();
		int pole = poleIn(x, y, z);
		return state(cell(x, y, z)) + ", " + (pole == TetherSet.NO_POLE ? "no pole" : "pole %d of kind %d%s at %s".formatted(pole,
				set.kind(pole), set.isAnchor(pole) ? ", an anchor," : "", set.position(pole)));
	}

	// Items

	/** How many of the second jar's items the player carries, whichever they are. */
	int carried() {
		return carried(stack -> stack.is(BlockPoles.TETHERS));
	}

	int carried(String item) {
		return carried(stack -> isItem(stack, item));
	}

	private int carried(Predicate<ItemStack> wanted) {
		Inventory inventory = client.player.getInventory();
		int count = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			count += wanted.test(stack) ? stack.getCount() : 0;
		}
		return count;
	}

	/** How many of the second jar's items lie on the field, whichever they are. */
	int lying() {
		return lying(stack -> stack.is(BlockPoles.TETHERS));
	}

	int lying(String item) {
		return lying(stack -> isItem(stack, item));
	}

	private int lying(Predicate<ItemStack> wanted) {
		AABB field = AABB.encapsulatingFullBlocks(cell(MIN_X, MIN_Y, MIN_Z), cell(MAX_X, MAX_Y, MAX_Z));
		return client.level.getEntitiesOfClass(ItemEntity.class, field, entity -> wanted.test(entity.getItem())).stream()
				.mapToInt(entity -> entity.getItem().getCount()).sum();
	}

	private static boolean isItem(ItemStack stack, String item) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id(item));
	}
}
