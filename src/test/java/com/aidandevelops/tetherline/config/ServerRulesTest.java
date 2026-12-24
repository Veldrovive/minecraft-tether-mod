package com.aidandevelops.tetherline.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.aidandevelops.tetherline.config.ServerRules.RemovePermission;
import com.aidandevelops.tetherline.core.TetherRules;

class ServerRulesTest {
	private static final ServerRules DEFAULTS = new ServerRules(16, 4, 5, true, 0, RemovePermission.ANYONE);
	private static final UUID ALEX = new UUID(1, 2);
	private static final UUID STEVE = new UUID(3, 4);

	@TempDir
	private Path folder;
	private Path file;

	@BeforeEach
	void resolveFile() {
		file = folder.resolve("config/tetherline-server.json");
	}

	private ServerRules read(String json) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, json);
		return ServerRules.read(file);
	}

	@Test
	void theFirstStartWritesTheDefaults() throws IOException {
		assertEquals(DEFAULTS, ServerRules.read(file));
		assertTrue(Files.readString(file).contains("\"whoMayRemove\": \"anyone\""));
		assertTrue(Files.readString(file).contains("\"smallestLoop\": 5"));
		assertEquals(DEFAULTS, ServerRules.read(file));
		assertEquals(TetherRules.DEFAULT, DEFAULTS.placing());
	}

	@Test
	void readsEveryRule() throws IOException {
		assertEquals(new ServerRules(32, 2, 7, false, 100, RemovePermission.PLACER_AND_OPERATORS), read("""
				{"linkDistance": 32, "linksPerPole": 2, "smallestLoop": 7, "polesCastLight": false, "tethersPerPlayer": 100,
				"whoMayRemove": "placer_and_operators"}
				"""));
	}

	@Test
	void valuesAreBroughtIntoRange() throws IOException {
		assertEquals(new ServerRules(8, 1, 3, true, 0, RemovePermission.ANYONE),
				read("{\"linkDistance\": -5, \"linksPerPole\": 0, \"smallestLoop\": 2, \"tethersPerPlayer\": -1}"));
		assertEquals(new ServerRules(48, 8, 8, true, 1_000_000, RemovePermission.ANYONE),
				read("{\"linkDistance\": 1000, \"linksPerPole\": 1000, \"smallestLoop\": 9, \"tethersPerPlayer\": 2000000000}"));
	}

	@Test
	void whatCannotBeReadIsDefaultAndTheFileIsLeftToBeMended() throws IOException {
		assertEquals(DEFAULTS, read("{\"whoMayRemove\": \"nobody\"}"));
		assertEquals(DEFAULTS, read("{\"whoMayRemove\": null}"));
		for (String broken : new String[] {"", "[]", "{", "{\"linkDistance\": \"far\"}"}) {
			assertEquals(DEFAULTS, read(broken));
			assertEquals(broken, Files.readString(file));
		}
	}

	@Test
	void zeroMeansAnyNumberOfTethers() {
		assertTrue(DEFAULTS.allowAnother(1_000_000));
		ServerRules three = new ServerRules(16, 4, 5, true, 3, RemovePermission.ANYONE);
		assertTrue(three.allowAnother(2));
		assertFalse(three.allowAnother(3));
	}

	@Test
	void whoMayRemove() {
		assertTrue(DEFAULTS.allowChange(ALEX, STEVE, false));
		assertTrue(DEFAULTS.allowChange(null, STEVE, false));
		ServerRules strict = new ServerRules(16, 4, 5, true, 0, RemovePermission.PLACER_AND_OPERATORS);
		assertTrue(strict.allowChange(ALEX, ALEX, false));
		assertFalse(strict.allowChange(ALEX, STEVE, false));
		assertFalse(strict.allowChange(null, STEVE, false));
		assertTrue(strict.allowChange(ALEX, STEVE, true));
	}
}
