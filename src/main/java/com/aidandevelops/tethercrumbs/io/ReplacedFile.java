package com.aidandevelops.tethercrumbs.io;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.jspecify.annotations.Nullable;

/** Writes files so that, whenever the game stops, there is the old one or the new one and never half of one. */
public final class ReplacedFile {
	private ReplacedFile() {
	}

	/** Writes the whole content to a file that is not there yet. */
	@FunctionalInterface
	public interface Content {
		void writeTo(Path file) throws IOException;
	}

	/**
	 * Writes next to the file and then puts that in its place; makes its folder if there is none. If it fails, no temporary
	 * file is left.
	 *
	 * @param backup where the previous file goes, or null to keep none
	 */
	public static void write(Path file, @Nullable Path backup, Content content) throws IOException {
		Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
		Files.createDirectories(file.getParent());
		try {
			content.writeTo(temporary);
			if (backup != null && Files.exists(file)) {
				Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING);
			}
			replace(temporary, file);
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	private static void replace(Path from, Path to) throws IOException {
		try {
			Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException | FileAlreadyExistsException e) {
			// Not every file system can do it in one step, or do so onto a file that is there.
			Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
