package com.aidandevelops.tethercrumbs.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.InstanceCreator;
import com.google.gson.JsonParseException;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.io.ReplacedFile;

/** Settings files, meant to be edited by hand as well. Problems with one are logged and never stop the game. */
public final class JsonFile {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private JsonFile() {
	}

	/** Null if there is no file or it cannot be read. What the file leaves out keeps the value a new object has. */
	public static <T> @Nullable T read(Path file, Class<T> type) {
		return read(file, type, GSON);
	}

	/** @param fresh makes the object that is filled from the file, with the values for what the file leaves out */
	public static <T> @Nullable T read(Path file, Class<T> type, Supplier<T> fresh) {
		return read(file, type,
				GSON.newBuilder().registerTypeAdapter(type, (InstanceCreator<T>) ignored -> fresh.get()).create());
	}

	private static <T> @Nullable T read(Path file, Class<T> type, Gson gson) {
		if (!Files.exists(file)) {
			return null;
		}
		try (Reader reader = Files.newBufferedReader(file)) {
			return gson.fromJson(reader, type);
		} catch (IOException | JsonParseException e) {
			TetherCrumbs.LOGGER.warn("Could not read {}, using defaults", file, e);
			return null;
		}
	}

	public static void write(Path file, Object content) {
		try {
			ReplacedFile.write(file, null, temporary -> {
				try (Writer writer = Files.newBufferedWriter(temporary)) {
					GSON.toJson(content, writer);
				}
			});
		} catch (IOException e) {
			TetherCrumbs.LOGGER.warn("Could not write {}", file, e);
		}
	}
}
