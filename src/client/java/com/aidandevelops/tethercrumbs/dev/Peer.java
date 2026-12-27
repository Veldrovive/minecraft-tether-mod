package com.aidandevelops.tethercrumbs.dev;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.client.TetherWorld;

/**
 * The other of two games that run a self-test together on one server. They tell each other how far they are, and what
 * tethers they see there, with files in their game folders. The other's folder is given with
 * {@code -Dtethercrumbs.selftest.peer=<folder>}; neither may hold such files from an earlier run.
 */
final class Peer {
	private final Script script;
	private final TetherWorld world;
	private final Path own = Minecraft.getInstance().gameDirectory.toPath();
	private final Path other = Path.of(System.getProperty("tethercrumbs.selftest.peer"));

	Peer(Script script, TetherWorld world) {
		this.script = script;
		this.world = world;
	}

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
		return hasTold(moment) && told(moment).equals(text);
	}

	/** What the other has told, which must be there. */
	String told(String moment) {
		try {
			return Files.readString(file(other, moment));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Adds a step that waits for the other to get to a moment. */
	void waitFor(String moment) {
		script.waitFor("the other game has got to: " + moment, TestServer.LONG_WAIT_TICKS, () -> hasTold(moment));
	}

	/** Adds the steps to go on when the other player has the same tethers. The other's are those of {@link #see}. */
	void show(String moment) {
		show(moment, () -> "");
	}

	/** @param more what else must be the same in both games, as text */
	void show(String moment, Supplier<String> more) {
		script.waitFor("distances are known, " + moment, () -> !world.tethers().distancesStale()).run(() -> {
			String here = here(more);
			TetherCrumbs.LOGGER.info("Self-test: {}\n{}", moment, here);
			tell(moment, here);
			TestServer.waiting("have the other game see this: " + moment);
		}).waitFor("the other player has seen it: " + moment, TestServer.LONG_WAIT_TICKS, () -> hasTold(moment));
	}

	void see(String moment) {
		see(moment, () -> "");
	}

	void see(String moment, Supplier<String> more) {
		script.waitFor("the same poles, ids and links here, " + moment, TestServer.LONG_WAIT_TICKS,
				() -> hasTold(moment, here(more))).run(() -> {
					TetherCrumbs.LOGGER.info("Self-test: {} as seen here\n{}", moment, here(more));
					tell(moment, "");
				});
	}

	private String here(Supplier<String> more) {
		return TetherDump.of(world.tethers()) + more.get();
	}
}
