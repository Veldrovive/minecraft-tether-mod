package com.aidandevelops.tethercrumbs.config;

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

import com.aidandevelops.tethercrumbs.config.ServerRules.RemovePermission;
import com.aidandevelops.tethercrumbs.core.TetherRules;

class ServerRulesTest {
	private static final ServerRules DEFAULTS = new ServerRules(16, true, 0, RemovePermission.ANYONE, false);
	private static final UUID ALEX = new UUID(1, 2);
	private static final UUID STEVE = new UUID(3, 4);

	@TempDir
	private Path folder;
	private Path file;

	@BeforeEach
	void resolveFile() {
		file = folder.resolve("config/tethercrumbs-server.json");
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
		assertTrue(Files.readString(file).contains("\"tethersMustBeCrafted\": true"));
		assertEquals(DEFAULTS, ServerRules.read(file));
		assertEquals(TetherRules.DEFAULT, DEFAULTS.placing());
	}

	@Test
	void readsEveryRule() throws IOException {
		assertEquals(new ServerRules(32, false, 100, RemovePermission.PLACER_AND_OPERATORS, true), read("""
				{"linkDistance": 32, "polesCastLight": false, "tethersPerPlayer": 100,
				"whoMayRemove": "placer_and_operators", "tethersMustBeCrafted": false}
				"""));
	}

	/** From before links were made by the present rule. */
	@Test
	void rulesThatAreGoneAreIgnored() throws IOException {
		String old = "{\"linkDistance\": 20, \"linksPerPole\": 4, \"smallestLoop\": \"any\", \"polesCastLight\": false}";
		assertEquals(new ServerRules(20, false, 0, RemovePermission.ANYONE, false), read(old));
		assertEquals(old, Files.readString(file));
	}

	@Test
	void valuesAreBroughtIntoRange() throws IOException {
		assertEquals(new ServerRules(8, true, 0, RemovePermission.ANYONE, false),
				read("{\"linkDistance\": -5, \"tethersPerPlayer\": -1}"));
		assertEquals(new ServerRules(48, true, 1_000_000, RemovePermission.ANYONE, false),
				read("{\"linkDistance\": 1000, \"tethersPerPlayer\": 2000000000}"));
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
	void whereNothingCanBeCraftedPlacingIsFree() {
		ServerRules crafted = new ServerRules(20, false, 7, RemovePermission.PLACER_AND_OPERATORS, false);
		assertEquals(new ServerRules(20, false, 7, RemovePermission.PLACER_AND_OPERATORS, true), crafted.withFreePlacing());
		assertEquals(crafted.withFreePlacing(), crafted.withFreePlacing().withFreePlacing());
	}

	@Test
	void zeroMeansAnyNumberOfTethers() {
		assertTrue(DEFAULTS.allowAnother(1_000_000));
		ServerRules three = new ServerRules(16, true, 3, RemovePermission.ANYONE, true);
		assertTrue(three.allowAnother(2));
		assertFalse(three.allowAnother(3));
	}

	@Test
	void whoMayRemove() {
		assertTrue(DEFAULTS.allowChange(ALEX, STEVE, false));
		assertTrue(DEFAULTS.allowChange(null, STEVE, false));
		ServerRules strict = new ServerRules(16, true, 0, RemovePermission.PLACER_AND_OPERATORS, true);
		assertTrue(strict.allowChange(ALEX, ALEX, false));
		assertFalse(strict.allowChange(ALEX, STEVE, false));
		assertFalse(strict.allowChange(null, STEVE, false));
		assertTrue(strict.allowChange(ALEX, STEVE, true));
	}
}
