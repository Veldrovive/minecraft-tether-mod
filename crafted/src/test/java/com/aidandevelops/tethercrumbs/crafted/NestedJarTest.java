package com.aidandevelops.tethercrumbs.crafted;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** The first jar as it is by itself and as it is inside the second: the same but for what Mod Menu is told. */
class NestedJarTest {
	private static final String MOD_JSON = "fabric.mod.json";

	private static Map<String, byte[]> files(InputStream jar) throws IOException {
		Map<String, byte[]> files = new TreeMap<>();
		try (ZipInputStream zip = new ZipInputStream(jar)) {
			for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
				if (!entry.isDirectory()) {
					files.put(entry.getName(), zip.readAllBytes());
				}
			}
		}
		return files;
	}

	private static Map<String, byte[]> jar(String property) throws IOException {
		return files(Files.newInputStream(Path.of(System.getProperty(property))));
	}

	private static JsonObject modJson(Map<String, byte[]> jar) {
		return JsonParser.parseString(new String(jar.get(MOD_JSON), StandardCharsets.UTF_8)).getAsJsonObject();
	}

	@Test
	void onlyInsideTheSecondJarIsTheFirstAPartOfIt() throws IOException {
		Map<String, byte[]> alone = jar("tethercrumbs.firstJar");
		Map<String, byte[]> second = jar("tethercrumbs.secondJar");
		String path = modJson(second).getAsJsonArray("jars").get(0).getAsJsonObject().get("file").getAsString();
		assertNotNull(second.get(path), path);
		Map<String, byte[]> nested = files(new ByteArrayInputStream(second.get(path)));

		assertEquals(alone.keySet(), nested.keySet());
		alone.forEach((name, content) -> {
			if (!name.equals(MOD_JSON)) {
				assertArrayEquals(content, nested.get(name), name);
			}
		});

		// Mod Menu makes up an entry for a parent that is not there.
		assertFalse(modJson(alone).has("custom"));
		JsonObject nestedJson = modJson(nested);
		JsonObject modMenu = nestedJson.remove("custom").getAsJsonObject().getAsJsonObject("modmenu");
		assertEquals(modJson(second).get("id"), modMenu.get("parent"));
		assertEquals("[\"library\"]", modMenu.get("badges").toString());
		assertEquals(modJson(alone), nestedJson);
	}
}
