package com.aidandevelops.tethercrumbs.crafted;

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
 * As the test of the same name in the first mod. Here the compiler lets through the client classes of that mod too, because
 * its jar has both sides.
 */
class ServerSideTest {
	private static final List<String> CLIENT_ONLY = List.of("net/minecraft/client/", "com/mojang/blaze3d/", "org/lwjgl/",
			"net/fabricmc/fabric/api/client/", "net/fabricmc/api/ClientModInitializer", "com/aidandevelops/tethercrumbs/client/",
			"com/aidandevelops/tethercrumbs/render/", "com/aidandevelops/tethercrumbs/compat/",
			"com/aidandevelops/tethercrumbs/dev/", "com/aidandevelops/tethercrumbs/mixin/", "com/aidandevelops/tethercrumbs/TetherCrumbsC");

	@Test
	void noClassNamesOneThatOnlyAClientHas() throws IOException, URISyntaxException {
		Path classes = Path.of(TetherCrumbsCrafted.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		List<Path> files;
		try (Stream<Path> all = Files.walk(classes)) {
			files = all.filter(file -> file.toString().endsWith(".class")).toList();
		}
		assertTrue(files.size() > 10, "looked in the wrong place: " + classes);
		for (Path file : files) {
			// Every class that a class refers to is in there by its name, as plain text.
			String content = Files.readString(file, StandardCharsets.ISO_8859_1);
			assertEquals(List.of(), CLIENT_ONLY.stream().filter(content::contains).toList(), file.toString());
		}
	}
}
