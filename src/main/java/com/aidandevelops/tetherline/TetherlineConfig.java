package com.aidandevelops.tetherline;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The mod's settings, stored as {@code config/tetherline.json}. Read and written with Gson so the mod does not
 * need a config library to run; the settings screen is a separate, optional class.
 */
public final class TetherlineConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(TetherlineClient.MOD_ID + ".json");
	private static TetherlineConfig instance;

	public boolean polesCastLight = true;

	public static synchronized TetherlineConfig get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	private static TetherlineConfig load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE)) {
				TetherlineConfig loaded = GSON.fromJson(reader, TetherlineConfig.class);
				if (loaded != null) {
					return loaded;
				}
			} catch (IOException | JsonParseException e) {
				TetherlineClient.LOGGER.warn("Could not read {}, using defaults", FILE, e);
			}
		}
		return new TetherlineConfig();
	}

	public void save() {
		Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(temporary)) {
				GSON.toJson(this, writer);
			}
			Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			TetherlineClient.LOGGER.warn("Could not write {}", FILE, e);
		}
	}
}
