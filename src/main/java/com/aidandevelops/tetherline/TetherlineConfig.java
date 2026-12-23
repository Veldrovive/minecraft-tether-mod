package com.aidandevelops.tetherline;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.render.TetherLook;
import com.aidandevelops.tetherline.render.TetherStyle;

/**
 * The mod's settings, stored as {@code config/tetherline.json}. Read and written with Gson so the mod does not
 * need a config library to run; the settings screen is a separate, optional class.
 *
 * <p>There is one instance for as long as the game runs, so it can be held on to, and its fields read every frame.
 * Whoever changes them calls {@link #save()} afterwards, which is what makes a change take effect everywhere.
 * Game thread only.
 */
public final class TetherlineConfig {
	/** The values a setting can have. Floats hold the whole numbers among them exactly. */
	public record Range(float min, float max, float step) {
		int clamp(int value) {
			return Math.clamp(value, (int) min, (int) max);
		}

		float clamp(float value, float fallback) {
			return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
		}
	}

	public static final Range LINK_DISTANCE = new Range(8, 48, 1);
	public static final Range LINKS_PER_POLE = new Range(1, 8, 1);
	public static final Range DRAW_DISTANCE = new Range(64, 512, 32);
	public static final Range RIBBON_WIDTH = new Range(0.04F, 0.3F, 0.01F);
	/** At the upper end a ribbon over level ground just stays clear of it. */
	public static final Range DROOP_PERCENT = new Range(0, 8, 1);
	public static final Range WAVE_SPEED = new Range(0.5F, 16, 0.5F);
	public static final Range WAVE_SPACING = new Range(4, 40, 1);
	public static final Range WAVE_DEPTH_PERCENT = new Range(5, 80, 5);
	public static final Range SPOOL_OFFSET = new Range(0, 200, 1);
	public static final Range SPOOL_SCALE = new Range(0.5F, 3, 0.25F);
	public static final Range BRIGHTNESS = new Range(1, 15, 1);

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static @Nullable TetherlineConfig instance;

	/** A corner of the screen. */
	public enum Corner {
		TOP_LEFT(false, false),
		TOP_RIGHT(true, false),
		BOTTOM_LEFT(false, true),
		BOTTOM_RIGHT(true, true);

		public final boolean right;
		public final boolean bottom;

		Corner(boolean right, boolean bottom) {
			this.right = right;
			this.bottom = bottom;
		}
	}

	/** Writes a colour as {@code "#RRGGBB"}, for those who edit the file by hand. */
	private static final class HexColor extends TypeAdapter<Integer> {
		@Override
		public void write(JsonWriter out, Integer color) throws IOException {
			out.value("#%06X".formatted(color));
		}

		@Override
		public Integer read(JsonReader in) throws IOException {
			String text = in.nextString();
			try {
				return Integer.decode(text);
			} catch (NumberFormatException e) {
				throw new JsonSyntaxException("Not a colour: " + text, e);
			}
		}
	}

	/** In blocks, as are all lengths here. */
	public int linkDistance = (int) TetherRules.DEFAULT.linkDistance();
	public int linksPerPole = TetherRules.DEFAULT.maxLinksPerPole();
	public int drawDistance = TetherLook.DEFAULT_DRAW_DISTANCE;
	public boolean clickRemovesPole = true;

	public TetherStyle style = TetherStyle.GLOW;
	/** Colours are 0xRRGGBB. */
	@JsonAdapter(HexColor.class)
	public int tetherColor = TetherLook.DEFAULT_TETHER_COLOR;
	@JsonAdapter(HexColor.class)
	public int anchorColor = TetherLook.DEFAULT_ANCHOR_COLOR;
	public float ribbonWidth = TetherLook.DEFAULT_RIBBON_WIDTH;
	/** Droop at the middle of a link, as a part of its length. */
	public int droopPercent = TetherLook.DEFAULT_DROOP_PERCENT;

	public boolean waves = true;
	/** Blocks per second, toward the anchor. */
	public float waveSpeed = TetherLook.DEFAULT_WAVE_SPEED;
	public int waveSpacing = TetherLook.DEFAULT_WAVE_SPACING;
	/** How much of the brightness a band takes away at its darkest. */
	public int waveDepthPercent = TetherLook.DEFAULT_WAVE_DEPTH_PERCENT;

	public boolean showSpool = true;
	public Corner spoolCorner = Corner.BOTTOM_RIGHT;
	/** Distance of the spool from the edges of its corner, in GUI pixels. */
	public int spoolOffsetX = 4;
	public int spoolOffsetY = 4;
	/** 1 is one GUI pixel for each unit of the drawing. */
	public float spoolScale = 1.0F;
	public boolean ribbonToPlayer = true;
	public boolean showPoleHint = true;
	public boolean showInventoryButton = true;

	public boolean polesCastLight = true;
	/** Light levels, as of a torch or a lamp. */
	public int poleBrightness = 8;
	public int anchorBrightness = 12;

	private final transient List<Runnable> listeners = new ArrayList<>();

	/** The settings in use. A {@code new TetherlineConfig()} has the defaults. */
	public static TetherlineConfig get() {
		if (instance == null) {
			instance = read(file());
		}
		return instance;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(TetherlineClient.MOD_ID + ".json");
	}

	/** What the settings mean for placing and connecting. */
	public TetherRules rules() {
		return new TetherRules(linkDistance, linksPerPole, TetherRules.DEFAULT.minSpacing(),
				TetherRules.DEFAULT.sightTests());
	}

	/** Has something run after every change, to bring up to date what is derived from the settings and kept. */
	public void onChange(Runnable listener) {
		listeners.add(listener);
	}

	/** Puts changed settings into effect and writes them to the file. */
	public void save() {
		clamp();
		write(file());
		listeners.forEach(Runnable::run);
	}

	/** Always gives usable settings, whatever is in the file and also if there is none. */
	static TetherlineConfig read(Path file) {
		TetherlineConfig config = null;
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				config = GSON.fromJson(reader, TetherlineConfig.class);
			} catch (IOException | JsonParseException e) {
				TetherlineClient.LOGGER.warn("Could not read {}, using defaults", file, e);
			}
		}
		if (config == null) {
			return new TetherlineConfig();
		}
		config.clamp();
		return config;
	}

	void write(Path file) {
		Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(temporary)) {
				GSON.toJson(this, writer);
			}
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			TetherlineClient.LOGGER.warn("Could not write {}", file, e);
		}
	}

	/**
	 * Brings every value into its range, because the file can be edited by hand. Gson makes null of a style or a corner it
	 * does not know.
	 */
	private void clamp() {
		TetherlineConfig defaults = new TetherlineConfig();
		linkDistance = LINK_DISTANCE.clamp(linkDistance);
		linksPerPole = LINKS_PER_POLE.clamp(linksPerPole);
		drawDistance = DRAW_DISTANCE.clamp(drawDistance);
		style = Objects.requireNonNullElse(style, defaults.style);
		tetherColor &= 0xFFFFFF;
		anchorColor &= 0xFFFFFF;
		ribbonWidth = RIBBON_WIDTH.clamp(ribbonWidth, defaults.ribbonWidth);
		droopPercent = DROOP_PERCENT.clamp(droopPercent);
		waveSpeed = WAVE_SPEED.clamp(waveSpeed, defaults.waveSpeed);
		waveSpacing = WAVE_SPACING.clamp(waveSpacing);
		waveDepthPercent = WAVE_DEPTH_PERCENT.clamp(waveDepthPercent);
		spoolCorner = Objects.requireNonNullElse(spoolCorner, defaults.spoolCorner);
		spoolOffsetX = SPOOL_OFFSET.clamp(spoolOffsetX);
		spoolOffsetY = SPOOL_OFFSET.clamp(spoolOffsetY);
		spoolScale = SPOOL_SCALE.clamp(spoolScale, defaults.spoolScale);
		poleBrightness = BRIGHTNESS.clamp(poleBrightness);
		anchorBrightness = BRIGHTNESS.clamp(anchorBrightness);
	}
}
