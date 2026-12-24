package com.aidandevelops.tetherline.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.Tetherline;

/** Settings files, meant to be edited by hand as well. Problems with one are logged and never stop the game. */
public final class JsonFile {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private JsonFile() {
	}

	/** Null if there is no file or it cannot be read. What the file leaves out keeps the value a new object has. */
	public static <T> @Nullable T read(Path file, Class<T> type) {
		if (!Files.exists(file)) {
			return null;
		}
		try (Reader reader = Files.newBufferedReader(file)) {
			return GSON.fromJson(reader, type);
		} catch (IOException | JsonParseException e) {
			Tetherline.LOGGER.warn("Could not read {}, using defaults", file, e);
			return null;
		}
	}

	public static void write(Path file, Object content) {
		Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(temporary)) {
				GSON.toJson(content, writer);
			}
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Tetherline.LOGGER.warn("Could not write {}", file, e);
		}
	}
}
