package com.aidandevelops.tethercrumbs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * A dedicated server has none of the game's client classes, and loading a class that needs one stops it. The compiler
 * already keeps the game's own out of the main sources, but not those of the libraries, which are there on both sides.
 */
class ServerSideTest {
	private static final List<String> CLIENT_ONLY = List.of("net/minecraft/client/", "com/mojang/blaze3d/", "org/lwjgl/",
			"net/fabricmc/fabric/api/client/", "net/fabricmc/api/ClientModInitializer", "com/aidandevelops/tethercrumbs/client/",
			"com/aidandevelops/tethercrumbs/render/", "com/aidandevelops/tethercrumbs/compat/",
			"com/aidandevelops/tethercrumbs/dev/", "com/aidandevelops/tethercrumbs/mixin/", "com/aidandevelops/tethercrumbs/TetherCrumbsC");

	@Test
	void noClassOfTheMainSourcesNamesOneThatOnlyAClientHas() throws IOException, URISyntaxException {
		Path classes = Path.of(TetherCrumbs.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		List<Path> files;
		try (Stream<Path> all = Files.walk(classes)) {
			files = all.filter(file -> file.toString().endsWith(".class")).toList();
		}
		assertTrue(files.size() > 20, "looked in the wrong place: " + classes);
		for (Path file : files) {
			// Every class that a class refers to is in there by its name, as plain text.
			String content = Files.readString(file, StandardCharsets.ISO_8859_1);
			assertEquals(List.of(), CLIENT_ONLY.stream().filter(content::contains).toList(), file.toString());
		}
	}
}
