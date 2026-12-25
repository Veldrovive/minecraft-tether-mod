package com.aidandevelops.tethercrumbs.dev;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import net.minecraft.client.Minecraft;

/**
 * The other of two games that run a self-test together on one server. They tell each other how far they are, and what
 * tethers they see there, with files in their game folders. The other's folder is given with
 * {@code -Dtethercrumbs.selftest.peer=<folder>}; neither may hold such files from an earlier run.
 */
final class Peer {
	private final Path own = Minecraft.getInstance().gameDirectory.toPath();
	private final Path other = Path.of(System.getProperty("tethercrumbs.selftest.peer"));

	private static Path file(Path folder, String moment) {
		return folder.resolve("tethercrumbs-selftest-" + moment + ".txt");
	}

	void tell(String moment, String text) {
		Path file = file(own, moment);
		Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			Files.writeString(temporary, text);
			Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	boolean hasTold(String moment) {
		return Files.exists(file(other, moment));
	}

	boolean hasTold(String moment, String text) {
		try {
			return hasTold(moment) && Files.readString(file(other, moment)).equals(text);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
