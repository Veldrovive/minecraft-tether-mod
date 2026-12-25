package com.aidandevelops.tethercrumbs.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplacedFileTest {
	@TempDir
	private Path folder;

	/** A zip file, seen as a file system, does not move onto a file that is there in one step. */
	@Test
	void replacesWhereItCannotBeDoneInOneStep() throws IOException {
		try (FileSystem zip = FileSystems.newFileSystem(folder.resolve("files.zip"), Map.of("create", "true"))) {
			Path file = zip.getPath("/config/settings.json");
			ReplacedFile.write(file, null, path -> Files.writeString(path, "old"));
			Path other = Files.writeString(zip.getPath("/other"), "other");
			assertThrows(FileAlreadyExistsException.class, () -> Files.move(other, file, StandardCopyOption.ATOMIC_MOVE));

			ReplacedFile.write(file, null, path -> Files.writeString(path, "new"));
			assertEquals("new", Files.readString(file));
			assertFalse(Files.exists(zip.getPath("/config/settings.json.tmp")));
		}
	}

	@Test
	void aFailureHalfWayLeavesTheOldFileAlone() throws IOException {
		Path file = folder.resolve("settings.json");
		ReplacedFile.write(file, null, path -> Files.writeString(path, "old"));
		assertThrows(IOException.class, () -> ReplacedFile.write(file, null, path -> {
			Files.writeString(path, "ne");
			throw new IOException();
		}));
		assertEquals("old", Files.readString(file));
		assertFalse(Files.exists(folder.resolve("settings.json.tmp")));
	}
}
