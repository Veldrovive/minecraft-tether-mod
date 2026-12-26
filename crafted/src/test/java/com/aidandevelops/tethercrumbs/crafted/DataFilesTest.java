package com.aidandevelops.tethercrumbs.crafted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagFile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootTable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Reads the mod's data files as the game does, so that what they name must be there. */
class DataFilesTest {
	private static final Path RESOURCES = Path.of("src/main/resources");
	private static final String MOD = "tethercrumbs";
	private static final Set<String> POLES = Set.of(CraftedBlocks.TETHER_ID, CraftedBlocks.TORCH_TETHER_ID);
	/** The item of an anchor by that of the plain pole. */
	private static final Map<String, String> ANCHORS = Map.of(CraftedBlocks.TETHER_ID, CraftedBlocks.ANCHOR_TETHER_ID,
			CraftedBlocks.TORCH_TETHER_ID, CraftedBlocks.TORCH_ANCHOR_TETHER_ID);
	private static final Set<String> ITEMS = Set.of("tether", "torch_tether", "anchor_tether", "torch_anchor_tether");
	/** What the recipe of one item for another makes, by its name. */
	private static final Map<String, String> SWAPS = Map.of("anchor_tether", "anchor_tether", "tether_from_anchor_tether", "tether",
			"torch_anchor_tether", "torch_anchor_tether", "torch_tether_from_torch_anchor_tether", "torch_tether");

	private static DynamicOps<JsonElement> ops;

	@BeforeAll
	static void fillRegistries() throws ReflectiveOperationException, IOException {
		GameRegistries.fill();
		ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY).createSerializationContext(JsonOps.INSTANCE);
		// Advancements name recipes, which are the only other thing here that is not built in.
		MappedRegistry<Recipe<?>> recipes = new MappedRegistry<>(Registries.RECIPE, Lifecycle.stable());
		for (String recipe : recipes()) {
			Registry.register(recipes, Identifier.fromNamespaceAndPath(MOD, recipe), read(Recipe.DIRECT_CODEC, recipeFile(recipe)));
		}
		List<Registry<?>> registries = new ArrayList<>(BuiltInRegistries.REGISTRY.stream().toList());
		registries.add(recipes.freeze());
		ops = new RegistryAccess.ImmutableRegistryAccess(registries).createSerializationContext(JsonOps.INSTANCE);
	}

	private static Set<String> recipes() {
		Set<String> recipes = new TreeSet<>(POLES);
		recipes.addAll(SWAPS.keySet());
		return recipes;
	}

	private static String recipeFile(String recipe) {
		return "data/tethercrumbs/recipe/" + recipe + ".json";
	}

	private static JsonObject json(String file) throws IOException {
		return JsonParser.parseString(Files.readString(RESOURCES.resolve(file))).getAsJsonObject();
	}

	private static <T> T read(Codec<T> codec, String file) throws IOException {
		return codec.parse(ops, json(file)).getOrThrow(problem -> new AssertionError(file + ": " + problem));
	}

	private static boolean gameHas(String file) {
		return DataFilesTest.class.getResource("/" + file) != null;
	}

	private static Set<String> modIds(Iterable<Identifier> ids) {
		Set<String> found = new TreeSet<>();
		ids.forEach(id -> {
			if (id.getNamespace().equals(MOD)) {
				found.add(id.getPath());
			}
		});
		return found;
	}

	/** Painted by hand, so nothing is said about what is on them. */
	@Test
	void picturesCanBeRead() throws IOException {
		try (Stream<Path> files = Files.walk(RESOURCES)) {
			List<Path> pictures = files.filter(file -> file.toString().endsWith(".png")).toList();
			assertTrue(pictures.size() >= 8);
			for (Path file : pictures) {
				assertNotNull(ImageIO.read(file.toFile()), file.toString());
			}
		}
	}

	@Test
	void everyOtherFileIsJson() throws IOException {
		try (Stream<Path> files = Files.walk(RESOURCES)) {
			List<Path> json = files.filter(Files::isRegularFile)
					.filter(file -> !file.toString().endsWith(".png")).toList();
			assertTrue(json.size() > 15);
			for (Path file : json) {
				assertTrue(file.toString().endsWith(".json"), file.toString());
				assertTrue(JsonParser.parseString(Files.readString(file)).isJsonObject(), file.toString());
			}
		}
	}

	@Test
	void theModRegistersThreeBlocksAndFourItems() {
		assertEquals(new TreeSet<>(Set.of("tether", "torch_tether", "line_light")), modIds(BuiltInRegistries.BLOCK.keySet()));
		assertEquals(new TreeSet<>(ITEMS), modIds(BuiltInRegistries.ITEM.keySet()));
	}

	@Test
	void recipesMakeFour() throws IOException {
		for (String pole : POLES) {
			String file = recipeFile(pole);
			ShapedRecipe recipe = (ShapedRecipe) read(Recipe.DIRECT_CODEC, file);
			assertEquals(1, recipe.getWidth());
			assertEquals(pole.equals(CraftedBlocks.TORCH_TETHER_ID) ? 3 : 2, recipe.getHeight());
			JsonObject result = json(file).getAsJsonObject("result");
			assertEquals(4, result.get("count").getAsInt());
			assertEquals(MOD + ":" + pole, result.get("id").getAsString());
		}
	}

	@Test
	void oneTetherMakesOneAnchorAndBack() throws IOException {
		for (Map.Entry<String, String> swap : SWAPS.entrySet()) {
			String file = recipeFile(swap.getKey());
			assertInstanceOf(ShapelessRecipe.class, read(Recipe.DIRECT_CODEC, file));
			assertEquals("[\"" + MOD + ":" + otherOf(swap.getValue()) + "\"]", json(file).get("ingredients").toString());
			JsonObject result = json(file).getAsJsonObject("result");
			assertEquals(1, result.get("count").getAsInt());
			assertEquals(MOD + ":" + swap.getValue(), result.get("id").getAsString());
		}
	}

	/** The anchor of a plain item and the plain item of an anchor. */
	private static String otherOf(String item) {
		return ANCHORS.containsKey(item) ? ANCHORS.get(item) : ANCHORS.entrySet().stream()
				.filter(pair -> pair.getValue().equals(item)).findFirst().orElseThrow().getKey();
	}

	@Test
	void advancementsUnlockTheRecipes() throws IOException {
		for (String pole : recipes()) {
			Advancement advancement = read(Advancement.CODEC, "data/tethercrumbs/advancement/recipes/decorations/" + pole + ".json");
			assertEquals(List.of(MOD + ":" + pole),
					advancement.rewards().recipes().stream().map(recipe -> recipe.identifier().toString()).toList());
			assertEquals("minecraft:recipes/root", advancement.parent().orElseThrow().toString());
		}
		assertTrue(gameHas("data/minecraft/advancement/recipes/root.json"));
	}

	@Test
	void aPoleDropsTheItemOfWhatItIs() throws IOException {
		for (String pole : POLES) {
			String file = "data/tethercrumbs/loot_table/blocks/" + pole + ".json";
			read(LootTable.DIRECT_CODEC, file);
			JsonArray entries = json(file).getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0)
					.getAsJsonObject().getAsJsonArray("children");
			assertEquals(2, entries.size());
			JsonObject anchor = entries.get(0).getAsJsonObject();
			assertEquals(MOD + ":" + ANCHORS.get(pole), anchor.get("name").getAsString());
			assertEquals("{\"type\":\"minecraft:match_block\",\"blocks\":\"" + MOD + ":" + pole + "\",\"state\":{\"anchor\":\"true\"}}",
					anchor.get("condition").toString());
			assertEquals(MOD + ":" + pole, entries.get(1).getAsJsonObject().get("name").getAsString());
			Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(MOD, pole));
			assertEquals(MOD + ":blocks/" + pole, block.getLootTable().orElseThrow().identifier().toString());
		}
	}

	@Test
	void theTagIsOneOfTheGameAndNamesBlocksOfTheMod() throws IOException {
		String file = "data/minecraft/tags/block/washed_away_by_fluids.json";
		assertTrue(gameHas(file));
		TagFile tag = read(TagFile.CODEC, file);
		assertEquals(2, tag.entries().size());
		json(file).getAsJsonArray("values").forEach(
				id -> assertTrue(BuiltInRegistries.BLOCK.containsKey(Identifier.parse(id.getAsString())), id.toString()));
	}

	/** The first mod, which cannot name the items, goes by this tag. */
	@Test
	void theItemsThatPlacePolesAreTagged() throws IOException {
		String file = "data/tethercrumbs/tags/item/tethers.json";
		read(TagFile.CODEC, file);
		Set<String> tagged = new TreeSet<>();
		json(file).getAsJsonArray("values").forEach(id -> tagged.add(id.getAsString()));
		Set<String> placing = new TreeSet<>();
		BuiltInRegistries.ITEM.forEach(item -> {
			if (item instanceof PoleItem) {
				placing.add(BuiltInRegistries.ITEM.getKey(item).toString());
			}
		});
		assertEquals(placing, tagged);
	}

	@Test
	void everyBlockAndItemHasAModelWithTexturesThatAreThere() throws IOException {
		for (String block : modIds(BuiltInRegistries.BLOCK.keySet())) {
			String file = "assets/tethercrumbs/blockstates/" + block + ".json";
			BlockStateModelDispatcher dispatcher = read(BlockStateModelDispatcher.CODEC, file);
			StateDefinition<Block, BlockState> states = BuiltInRegistries.BLOCK
					.getValue(Identifier.fromNamespaceAndPath(MOD, block)).getStateDefinition();
			assertEquals(Set.copyOf(states.getPossibleStates()), dispatcher.instantiate(states, () -> block).keySet());
			for (Map.Entry<String, JsonElement> variant : json(file).getAsJsonObject("variants").entrySet()) {
				String model = variant.getValue().getAsJsonObject().get("model").getAsString();
				checkModel(model);
				if (POLES.contains(block)) {
					assertEquals(MOD + ":block/" + (variant.getKey().contains("anchor=true") ? ANCHORS.get(block) : block), model);
				}
			}
		}
		for (String item : ITEMS) {
			JsonObject model = json("assets/tethercrumbs/items/" + item + ".json").getAsJsonObject("model");
			assertEquals("minecraft:model", model.get("type").getAsString());
			checkModel(model.get("model").getAsString());
		}
	}

	private static void checkModel(String id) throws IOException {
		String file = "assets/tethercrumbs/models/" + Identifier.parse(id).getPath() + ".json";
		assertEquals(MOD, Identifier.parse(id).getNamespace());
		try (Reader reader = new StringReader(Files.readString(RESOURCES.resolve(file)))) {
			assertNotNull(CuboidModel.fromStream(reader));
		}
		JsonObject textures = json(file).getAsJsonObject("textures");
		for (Map.Entry<String, JsonElement> texture : textures.entrySet()) {
			String name = texture.getValue().getAsString();
			assertTrue(name.startsWith("#") ? textures.has(name.substring(1))
					: hasTexture(Identifier.parse(name)), file + ": " + name);
		}
	}

	private static boolean hasTexture(Identifier id) {
		String file = "assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png";
		return id.getNamespace().equals(MOD) ? Files.exists(RESOURCES.resolve(file)) : gameHas(file);
	}

	@Test
	void everythingHasAName() throws IOException {
		JsonObject names = json("assets/tethercrumbs_crafted/lang/en_us.json");
		for (String pole : ITEMS) {
			Item item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(MOD, pole));
			assertTrue(names.has(item.getDescriptionId()), item.getDescriptionId());
		}
		for (String block : modIds(BuiltInRegistries.BLOCK.keySet())) {
			assertTrue(names.has("block.tethercrumbs." + block));
		}
	}
}
