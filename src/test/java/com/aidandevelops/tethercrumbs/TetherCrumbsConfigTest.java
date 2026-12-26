package com.aidandevelops.tethercrumbs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.aidandevelops.tethercrumbs.TetherCrumbsConfig.Corner;
import com.aidandevelops.tethercrumbs.config.JsonFile;
import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.config.ServerRules.RemovePermission;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.render.TetherStyle;
import com.aidandevelops.tethercrumbs.render.WaveAnimation;

class TetherCrumbsConfigTest {
	@TempDir
	private Path folder;
	private Path file;

	@BeforeEach
	void resolveFile() {
		file = folder.resolve("config/tethercrumbs.json");
	}

	private TetherCrumbsConfig read(String json) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, json);
		return TetherCrumbsConfig.read(file);
	}

	/** Goes through all settings, so that none that is added later is forgotten. */
	private static void assertSameSettings(TetherCrumbsConfig expected, TetherCrumbsConfig actual) {
		try {
			for (Field field : TetherCrumbsConfig.class.getFields()) {
				if (!Modifier.isStatic(field.getModifiers())) {
					assertEquals(field.get(expected), field.get(actual), field.getName());
				}
			}
		} catch (IllegalAccessException e) {
			throw new AssertionError(e);
		}
	}

	@Test
	void theOwnWorldGoesByTheSettingsAndLimitsNobody() {
		TetherCrumbsConfig config = new TetherCrumbsConfig();
		config.linkDistance = 32;
		config.polesCastLight = false;
		assertEquals(new ServerRules(32, true, 0, RemovePermission.ANYONE, false), config.hostRules());
		config.tethersMustBeCrafted = false;
		assertEquals(new ServerRules(32, true, 0, RemovePermission.ANYONE, true), config.hostRules());
		assertEquals(config.rules(), config.hostRules().placing());
	}

	@Test
	void whatIsWrittenIsReadBack() {
		TetherCrumbsConfig config = new TetherCrumbsConfig();
		config.linkDistance = 32;
		config.drawDistance = 128;
		config.clickRemovesPole = false;
		config.pickaxePlacesPole = false;
		config.tethersMustBeCrafted = false;
		config.style = TetherStyle.CHAIN;
		config.tetherColor = 0x00000A;
		config.anchorColor = 0xFF00FF;
		config.ribbonWidth = 0.22F;
		config.droopPercent = 0;
		config.waves = false;
		config.waveSpeed = 0.5F;
		config.waveSpacing = 40;
		config.waveDepthPercent = 80;
		config.waveAnimation = WaveAnimation.WIGGLE;
		config.wiggleHeightCm = 30;
		config.wiggleLength = 0.75F;
		config.showSpool = false;
		config.spoolCorner = Corner.TOP_LEFT;
		config.spoolOffsetX = 200;
		config.spoolOffsetY = 0;
		config.spoolScale = 2.25F;
		config.ribbonToPlayer = false;
		config.showPoleHint = false;
		config.showInventoryButton = false;
		config.polesCastLight = false;
		config.poleBrightness = 1;
		config.anchorBrightness = 15;
		config.linesCastLight = true;
		config.lineBrightness = 14;
		config.lastMarkColor = DyeColor.LIGHT_BLUE;
		JsonFile.write(file, config);
		assertSameSettings(config, TetherCrumbsConfig.read(file));
	}

	@Test
	void coloursAreWrittenTheWayPeopleWriteThem() throws IOException {
		JsonFile.write(file, new TetherCrumbsConfig());
		assertTrue(Files.readString(file).contains("\"tetherColor\": \"#28D7FF\""));
		assertEquals(0xABCDEF, read("{\"tetherColor\": \"#abcdef\"}").tetherColor);
	}

	@Test
	void defaultsAreWithinTheirRanges() throws IOException {
		JsonFile.write(file, new TetherCrumbsConfig());
		assertSameSettings(new TetherCrumbsConfig(), TetherCrumbsConfig.read(file));
	}

	@Test
	void aPickaxePlacesPolesUnlessItIsSwitchedOff() throws IOException {
		assertTrue(read("{\"clickRemovesPole\": false}").pickaxePlacesPole);
		assertFalse(read("{\"pickaxePlacesPole\": false}").pickaxePlacesPole);
	}

	@Test
	void missingSettingsHaveTheirDefaults() throws IOException {
		TetherCrumbsConfig expected = new TetherCrumbsConfig();
		expected.linkDistance = 20;
		assertSameSettings(expected, read("{\"linkDistance\": 20, \"unknownSetting\": 1}"));
	}

	/** From before links were made by the present rule. They are gone when the file is next written. */
	@Test
	void settingsThatAreGoneAreIgnored() throws IOException {
		TetherCrumbsConfig config = read("{\"linkDistance\": 20, \"linksPerPole\": 2, \"smallestLoop\": 3}");
		assertEquals(20, config.linkDistance);
		JsonFile.write(file, config);
		assertFalse(Files.readString(file).contains("linksPerPole") || Files.readString(file).contains("smallestLoop"));
	}

	@Test
	void withoutAUsableFileThereAreTheDefaults() throws IOException {
		assertSameSettings(new TetherCrumbsConfig(), TetherCrumbsConfig.read(file));
		for (String broken : new String[] {"", "null", "[]", "{", "gibberish", "{\"linkDistance\": \"far\"}",
				"{\"linkDistance\": 99999999999}", "{\"tetherColor\": \"blue\"}", "{\"tetherColor\": {}}"}) {
			assertSameSettings(new TetherCrumbsConfig(), read(broken));
		}
	}

	@Test
	void nullsAndUnknownNamesAreDefaults() throws IOException {
		assertSameSettings(new TetherCrumbsConfig(), read("""
				{"linkDistance": null, "tetherColor": null, "ribbonWidth": null, "waves": null, "spoolCorner": "MIDDLE",
				"style": "SPAGHETTI", "waveAnimation": "JUMP", "wiggleHeightCm": null, "wiggleLength": null,
				"lastMarkColor": "TURQUOISE"}
				"""));
		assertEquals(Corner.BOTTOM_RIGHT, read("{\"spoolCorner\": null}").spoolCorner);
		assertEquals(TetherStyle.GLOW, read("{\"style\": null}").style);
		assertEquals(WaveAnimation.AUTO, read("{\"waveAnimation\": null}").waveAnimation);
		assertEquals(WaveAnimation.BOTH, read("{\"waveAnimation\": \"BOTH\"}").waveAnimation);
	}

	@Test
	void valuesAreBroughtIntoRange() throws IOException {
		TetherCrumbsConfig low = read("""
				{"linkDistance": -5, "drawDistance": 0, "ribbonWidth": 0,
				"droopPercent": -1, "waveSpeed": -3, "waveSpacing": 0, "waveDepthPercent": 0, "wiggleHeightCm": 1, "wiggleLength": 0,
				"spoolOffsetX": -1, "spoolOffsetY": -1, "spoolScale": 0, "poleBrightness": 0, "anchorBrightness": -15,
				"lineBrightness": 0}
				""");
		assertEquals(8, low.linkDistance);
		assertEquals(64, low.drawDistance);
		assertEquals(0.04F, low.ribbonWidth);
		assertEquals(0, low.droopPercent);
		assertEquals(0.5F, low.waveSpeed);
		assertEquals(4, low.waveSpacing);
		assertEquals(5, low.waveDepthPercent);
		assertEquals(2, low.wiggleHeightCm);
		assertEquals(0.5F, low.wiggleLength);
		assertEquals(0, low.spoolOffsetX);
		assertEquals(0, low.spoolOffsetY);
		assertEquals(0.5F, low.spoolScale);
		assertEquals(1, low.poleBrightness);
		assertEquals(1, low.anchorBrightness);
		assertEquals(1, low.lineBrightness);

		TetherCrumbsConfig high = read("""
				{"linkDistance": 1000, "drawDistance": 100000, "ribbonWidth": 9, "droopPercent": 100,
				"waveSpeed": 1000, "waveSpacing": 1000, "waveDepthPercent": 1000, "wiggleHeightCm": 31, "wiggleLength": 7,
				"spoolOffsetX": 1000, "spoolOffsetY": 1000, "spoolScale": 1000, "poleBrightness": 16, "anchorBrightness": 1000,
				"lineBrightness": 16, "anchorColor": 305419896}
				""");
		assertEquals(48, high.linkDistance);
		assertEquals(512, high.drawDistance);
		assertEquals(0.3F, high.ribbonWidth);
		assertEquals(8, high.droopPercent);
		assertEquals(16, high.waveSpeed);
		assertEquals(40, high.waveSpacing);
		assertEquals(80, high.waveDepthPercent);
		assertEquals(30, high.wiggleHeightCm);
		assertEquals(6, high.wiggleLength);
		assertEquals(200, high.spoolOffsetX);
		assertEquals(200, high.spoolOffsetY);
		assertEquals(3, high.spoolScale);
		assertEquals(15, high.poleBrightness);
		assertEquals(15, high.anchorBrightness);
		assertEquals(15, high.lineBrightness);
		assertEquals(0x345678, high.anchorColor);
	}

	@Test
	void numbersThatAreNoneAreDefaults() throws IOException {
		assertSameSettings(new TetherCrumbsConfig(),
				read("{\"ribbonWidth\": NaN, \"waveSpeed\": Infinity, \"spoolScale\": -Infinity, \"wiggleLength\": NaN}"));
	}

	@Test
	void rulesComeFromTheSettings() {
		TetherCrumbsConfig config = new TetherCrumbsConfig();
		assertEquals(TetherRules.DEFAULT, config.rules());
		config.linkDistance = 48;
		TetherRules rules = config.rules();
		assertEquals(48, rules.linkDistance());
		assertEquals(TetherRules.DEFAULT.minSpacing(), rules.minSpacing());
		assertEquals(TetherRules.DEFAULT.sightTests(), rules.sightTests());
	}

	@Test
	void nothingIsLeftBesideTheFile() throws IOException {
		JsonFile.write(file, new TetherCrumbsConfig());
		assertFalse(Files.exists(file.resolveSibling("tethercrumbs.json.tmp")));
	}
}
