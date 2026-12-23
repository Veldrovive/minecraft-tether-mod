package com.aidandevelops.tetherline.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aidandevelops.tetherline.core.TetherSnapshot;

/**
 * Tether sets on disk, one compressed NBT file per dimension of a world. Safe to use off the game thread, as long as
 * one file is not saved from two threads at once.
 */
public final class TetherFiles {
	private static final Logger LOGGER = LoggerFactory.getLogger("tetherline");
	private static final String FOLDER = "tetherline";

	private TetherFiles() {
	}

	/**
	 * Where a dimension's tethers are kept: {@code <gameDir>/tetherline/<worldKind>/<worldName>/<dimension>.dat}.
	 * Each part becomes exactly one file name, whatever characters it has, and different parts give different names.
	 *
	 * @param worldKind such as {@code singleplayer} or {@code multiplayer}
	 * @param worldName the save folder or the server address
	 * @param dimension the dimension's id, such as {@code minecraft:overworld}
	 */
	public static Path resolve(Path gameDir, String worldKind, String worldName, String dimension) {
		return gameDir.resolve(FOLDER).resolve(fileName(worldKind)).resolve(fileName(worldName))
				.resolve(fileName(dimension) + ".dat");
	}

	/** Percent-encodes what some file system does not allow in a name, including the names "." and "..". */
	private static String fileName(String text) {
		if (text.isEmpty()) {
			return "%";
		}
		StringBuilder name = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			boolean atEdge = i == 0 || i == text.length() - 1;
			if (c < ' ' || c == 0x7F || "<>:\"/\\|?*%".indexOf(c) >= 0 || atEdge && (c == '.' || c == ' ')) {
				name.append(String.format("%%%02X", (int) c));
			} else {
				name.append(c);
			}
		}
		return name.toString();
	}

	/**
	 * Reads a file, or its backup if the file is missing or unreadable; empty if neither can be read. An unreadable
	 * one (damaged, or from a newer version of the mod) is renamed to end in {@code .unreadable}, out of the way of
	 * later saves.
	 */
	public static TetherSnapshot load(Path file) {
		for (Path candidate : new Path[] {file, backupOf(file)}) {
			if (!Files.exists(candidate)) {
				continue;
			}
			try {
				// The quota keeps a damaged length from asking for all memory; it is enough for millions of poles.
				return TetherNbt.decode(NbtIo.readCompressed(candidate, NbtAccounter.uncompressedQuota()));
			} catch (IOException | RuntimeException e) {
				// Minecraft reports some kinds of malformed NBT with unchecked exceptions.
				LOGGER.warn("Could not read tethers from {}", candidate, e);
				moveAside(candidate);
			}
		}
		return TetherSnapshot.EMPTY;
	}

	private static void moveAside(Path unreadable) {
		Path aside = unreadable.resolveSibling(unreadable.getFileName() + ".unreadable");
		try {
			Files.move(unreadable, aside, StandardCopyOption.REPLACE_EXISTING);
			LOGGER.warn("Kept the unreadable file as {}", aside);
		} catch (IOException e) {
			LOGGER.error("Could not move the unreadable file {} aside; saving will replace it", unreadable, e);
		}
	}

	/** Replaces a file in one step, keeping the previous one as the backup. */
	public static void save(Path file, TetherSnapshot snapshot) throws IOException {
		Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
		Files.createDirectories(file.getParent());
		try {
			NbtIo.writeCompressed(TetherNbt.encode(snapshot), temporary);
			if (Files.exists(file)) {
				Files.move(file, backupOf(file), StandardCopyOption.REPLACE_EXISTING);
			}
			Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	private static Path backupOf(Path file) {
		return file.resolveSibling(file.getFileName() + ".bak");
	}
}
