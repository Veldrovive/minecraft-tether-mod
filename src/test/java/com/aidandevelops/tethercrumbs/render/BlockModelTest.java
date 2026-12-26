package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;

/** The models of poles that are blocks, in the other mod, against what this one takes such poles to be. */
class BlockModelTest {
	private static final double PIXELS = 16.0;

	private static JsonArray boxes(String name) throws IOException {
		Path file = Path.of("crafted/src/main/resources/assets/tethercrumbs/models/block/" + name + ".json");
		return JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("elements");
	}

	private static double at(JsonElement box, String corner, int axis) {
		return box.getAsJsonObject().getAsJsonArray(corner).get(axis).getAsDouble() / PIXELS;
	}

	@ParameterizedTest
	@CsvSource({"tether, false, false", "anchor_tether, false, true", "torch_tether, true, false", "torch_anchor_tether, true, true"})
	void linesMeetTheBandAndTheTopIsWhereItIsTakenToBe(String name, boolean isTorch, boolean isAnchor) throws IOException {
		double top = 0;
		boolean isHeadInBand = false;
		for (JsonElement box : boxes(name)) {
			top = Math.max(top, at(box, "to", 1));
			assertTrue(at(box, "to", 0) - 0.5 <= PoleShape.MAX_RADIUS, name);
			isHeadInBand |= at(box, "to", 0) - 0.5 > PoleShape.BLOCK_POST_RADIUS && at(box, "from", 1) < PolePosition.HEAD_HEIGHT
					&& at(box, "to", 1) > PolePosition.HEAD_HEIGHT;
		}
		assertEquals(PoleShape.height(isTorch ? PoleKinds.TORCH_TETHER : PoleKinds.TETHER, isAnchor), top, 1e-6);
		assertTrue(isHeadInBand);
	}

	/** Which a mark is tied around. */
	@Test
	void thePostIsAsThickAsItIsTakenToBe() throws IOException {
		for (String name : new String[] {"tether", "anchor_tether", "torch_tether", "torch_anchor_tether"}) {
			JsonElement post = boxes(name).get(0);
			assertEquals(0.5 + PoleShape.BLOCK_POST_RADIUS, at(post, "to", 0), 1e-9);
			assertEquals(0, at(post, "from", 1));
		}
	}
}
