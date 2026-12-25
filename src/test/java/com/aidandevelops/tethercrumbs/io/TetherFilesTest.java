package com.aidandevelops.tethercrumbs.io;

import static com.aidandevelops.tethercrumbs.io.TetherNbtTest.assertSame;
import static com.aidandevelops.tethercrumbs.io.TetherNbtTest.sample;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.aidandevelops.tethercrumbs.core.TetherSnapshot;

class TetherFilesTest {
	private final TetherSnapshot older = sample(100);
	private final TetherSnapshot newer = sample(300);

	@TempDir
	private Path gameDir;
	private Path file;

	@BeforeEach
	void resolveFile() {
		file = TetherFiles.resolve(gameDir, "multiplayer", "example.org:25565", "minecraft:overworld");
	}

	private Set<String> filesPresent() throws IOException {
		try (Stream<Path> files = Files.list(file.getParent())) {
			return files.map(path -> path.getFileName().toString()).collect(Collectors.toSet());
		}
	}

	@Test
	void namesAreSafeAndDistinct() {
		assertEquals(gameDir.resolve("tethercrumbs/multiplayer/example.org%3A25565/minecraft%3Aoverworld.dat"), file);
		assertEquals(gameDir.resolve("tethercrumbs/singleplayer/New World (1)/a%3Ab%2Fc.dat"),
				TetherFiles.resolve(gameDir, "singleplayer", "New World (1)", "a:b/c"));
		for (String hostile : new String[] {"..", ".", "", "../..", "/etc", "a\\..\\b", "\0"}) {
			Path path = TetherFiles.resolve(gameDir, "multiplayer", hostile, "d");
			assertEquals(path, path.normalize());
			assertEquals(gameDir.resolve("tethercrumbs/multiplayer"), path.getParent().getParent());
		}
		assertNotEquals(TetherFiles.resolve(gameDir, "k", "a:b", "d"), TetherFiles.resolve(gameDir, "k", "a%3Ab", "d"));
	}

	@Test
	void savesAndKeepsThePreviousFileAndNoTemporaryOne() throws IOException {
		TetherFiles.save(file, older);
		assertEquals(Set.of("minecraft%3Aoverworld.dat"), filesPresent());
		TetherFiles.save(file, newer);
		assertEquals(Set.of("minecraft%3Aoverworld.dat", "minecraft%3Aoverworld.dat.bak"), filesPresent());
		assertSame(newer, TetherFiles.load(file));
		Files.delete(file);
		assertSame(older, TetherFiles.load(file));
	}

	@Test
	void aMissingFileIsAnEmptySet() {
		assertEquals(0, TetherFiles.load(file).poleCount());
	}

	@Test
	void aDamagedFileFallsBackToTheBackupThenToEmpty() throws IOException {
		TetherFiles.save(file, older);
		TetherFiles.save(file, newer);
		byte[] whole = Files.readAllBytes(file);
		Files.write(file, Arrays.copyOf(whole, whole.length / 2));
		assertSame(older, TetherFiles.load(file));
		Files.write(file.resolveSibling(file.getFileName() + ".bak"), new byte[0]);
		assertEquals(0, TetherFiles.load(file).poleCount());
	}

	@Test
	void anUnreadableFileOutlivesLaterSaves() throws IOException {
		Path backup = file.resolveSibling(file.getFileName() + ".bak");
		byte[] damaged = {1, 2, 3};
		byte[] damagedBackup = {4, 5, 6};
		Files.createDirectories(file.getParent());
		Files.write(file, damaged);
		Files.write(backup, damagedBackup);
		assertEquals(0, TetherFiles.load(file).poleCount());
		TetherFiles.save(file, older);
		TetherFiles.save(file, newer);
		assertArrayEquals(damaged, Files.readAllBytes(file.resolveSibling(file.getFileName() + ".unreadable")));
		assertArrayEquals(damagedBackup, Files.readAllBytes(backup.resolveSibling(backup.getFileName() + ".unreadable")));
		assertSame(newer, TetherFiles.load(file));
	}

	@Test
	void aFailedSaveLeavesTheOldFileAndNoTemporaryOne() throws IOException {
		TetherFiles.save(file, older);
		// A folder in the backup's place, with something in it, cannot be replaced.
		Path backup = file.resolveSibling(file.getFileName() + ".bak");
		Files.createDirectories(backup.resolve("inside"));
		assertThrows(IOException.class, () -> TetherFiles.save(file, newer));
		assertSame(older, TetherFiles.load(file));
		assertEquals(Set.of("minecraft%3Aoverworld.dat", "minecraft%3Aoverworld.dat.bak"), filesPresent());
	}
}
