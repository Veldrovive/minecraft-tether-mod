package com.aidandevelops.tethercrumbs.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.io.TetherFiles;
import com.aidandevelops.tethercrumbs.io.TetherNbt;

/**
 * The tethers of one dimension on a server. The game writes them with the rest of the world, into
 * {@code data/tethercrumbs/tethers.dat} in the dimension's folder, if they are marked as changed. Server thread only.
 */
public final class TetherData extends SavedData {
	private static final Codec<TetherData> CODEC = CompoundTag.CODEC.comapFlatMap(TetherData::decode,
			data -> TetherNbt.encode(data.tethers.snapshot()));
	/** The mod's own format has a number of its own, so the game's updating of old data has nothing to do here. */
	private static final SavedDataType<TetherData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "tethers"), () -> new TetherData(new TetherSet()),
			CODEC, null);

	private TetherSet tethers;
	private boolean saveReported;

	private TetherData(TetherSet tethers) {
		this.tethers = tethers;
	}

	private static DataResult<TetherData> decode(CompoundTag tag) {
		try {
			return DataResult.success(new TetherData(new TetherSet(TetherNbt.decode(tag))));
		} catch (IOException e) {
			return DataResult.error(e::getMessage);
		}
	}

	/** Reads them the first time. A file that cannot be read is moved out of the way of the next save. */
	public static TetherData of(ServerLevel level) {
		SavedDataStorage storage = level.getDataStorage();
		TetherData data = storage.get(TYPE);
		if (data == null) {
			if (isSaved(level)) {
				TetherFiles.moveAside(file(level));
			}
			data = storage.computeIfAbsent(TYPE);
			// Nothing worth a file yet.
			data.setDirty(false);
		}
		return data;
	}

	/** Whether the world has a file of tethers for this dimension, be it one without any. */
	public static boolean isSaved(ServerLevel level) {
		return Files.exists(file(level));
	}

	private static Path file(ServerLevel level) {
		Path folder = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT));
		return TYPE.id().withSuffix(".dat").resolveAgainst(folder.resolve("data"));
	}

	/** Whoever changes them must call {@link #setDirty()}. */
	public TetherSet tethers() {
		return tethers;
	}

	public void replace(TetherSet replacement) {
		tethers = replacement;
		setDirty();
	}

	/** Leaves a line in the log the first time that there is something to save, for whoever looks after the server. */
	void reportSave(ServerLevel level) {
		if (isDirty() && !saveReported) {
			saveReported = true;
			TetherCrumbs.LOGGER.info("Tether Crumbs is saving tethers in {} for the first time since the start: {}",
					level.dimension().identifier(), tethers.poleCount());
		}
	}
}
