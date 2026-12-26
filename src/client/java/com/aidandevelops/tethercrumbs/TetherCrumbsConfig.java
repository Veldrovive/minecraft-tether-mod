package com.aidandevelops.tethercrumbs;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.google.gson.JsonSyntaxException;
import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.client.BlockPoles;
import com.aidandevelops.tethercrumbs.config.JsonFile;
import com.aidandevelops.tethercrumbs.config.Range;
import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.config.ServerRules.RemovePermission;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.render.TetherLook;
import com.aidandevelops.tethercrumbs.render.TetherStyle;
import com.aidandevelops.tethercrumbs.render.WaveAnimation;

/**
 * The mod's settings, stored as {@code config/tethercrumbs.json}. Read and written with Gson so the mod does not
 * need a config library to run; the settings screen is a separate, optional class.
 *
 * <p>There is one instance for as long as the game runs, so it can be held on to, and its fields read every frame.
 * Whoever changes them calls {@link #save()} afterwards, which is what makes a change take effect everywhere.
 * Game thread only.
 *
 * <p>Some defaults depend on whether the mod with the tethers to craft is there: with it, a tether is placed by using the
 * item, and all other ways to place or remove one are off. What is in the file counts in both cases.
 */
public final class TetherCrumbsConfig {
	public static final Range DRAW_DISTANCE = new Range(64, 512, 32);
	public static final Range RIBBON_WIDTH = new Range(0.04F, 0.3F, 0.01F);
	/** At the upper end a ribbon over level ground just stays clear of it. */
	public static final Range DROOP_PERCENT = new Range(0, 8, 1);
	public static final Range WAVE_SPEED = new Range(0.5F, 16, 0.5F);
	public static final Range WAVE_SPACING = new Range(4, 40, 1);
	public static final Range WAVE_DEPTH_PERCENT = new Range(5, 80, 5);
	public static final Range WIGGLE_HEIGHT_CM = new Range(2, 30, 1);
	public static final Range WIGGLE_LENGTH = new Range(0.5F, 6, 0.25F);
	public static final Range SPOOL_OFFSET = new Range(0, 200, 1);
	public static final Range SPOOL_SCALE = new Range(0.5F, 3, 0.25F);
	public static final Range BRIGHTNESS = new Range(1, 15, 1);

	private static @Nullable TetherCrumbsConfig instance;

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
	public int drawDistance = TetherLook.DEFAULT_DRAW_DISTANCE;
	/** Whether the keys place poles, and the one for tethers removes them. Switching to an anchor and marking always work. */
	public boolean keysPlacePoles;
	public boolean clickRemovesPole;
	public boolean pickaxePlacesPole;
	/** In this player's own world. Without the mod that has the tethers to craft, placing is free all the same. */
	public boolean tethersMustBeCrafted = true;

	public TetherStyle style = TetherStyle.ROPE;
	/** Colours are 0xRRGGBB. */
	@JsonAdapter(HexColor.class)
	public int tetherColor = TetherLook.DEFAULT_TETHER_COLOR;
	@JsonAdapter(HexColor.class)
	public int anchorColor = TetherLook.DEFAULT_ANCHOR_COLOR;
	public float ribbonWidth = TetherLook.DEFAULT_RIBBON_WIDTH;
	/** Droop at the middle of a link, as a part of its length. */
	public int droopPercent = TetherLook.DEFAULT_DROOP_PERCENT;

	public boolean waves = true;
	public WaveAnimation waveAnimation = WaveAnimation.AUTO;
	/** Blocks per second, toward the anchor. */
	public float waveSpeed = TetherLook.DEFAULT_WAVE_SPEED;
	/** Only for lines that dim. */
	public int waveSpacing = TetherLook.DEFAULT_WAVE_SPACING;
	/** How much of the brightness a band takes away at its darkest. Only for lines that dim. */
	public int waveDepthPercent = TetherLook.DEFAULT_WAVE_DEPTH_PERCENT;
	/**
	 * In hundredths of a block, how far the line rises and sinks at most, which it does in the middle of a long link. Only
	 * for lines that wiggle.
	 */
	public int wiggleHeightCm = TetherLook.DEFAULT_WIGGLE_HEIGHT_CM;
	/** Of one wave, in links, however long these are. Only for lines that wiggle. */
	public float wiggleLength = TetherLook.DEFAULT_WIGGLE_LENGTH;

	public boolean showSpool = true;
	public Corner spoolCorner = Corner.BOTTOM_RIGHT;
	/** Distance of the spool from the edges of its corner, in GUI pixels. */
	public int spoolOffsetX = 4;
	public int spoolOffsetY = 4;
	/** 1 is one GUI pixel for each unit of the drawing. */
	public float spoolScale = 1.0F;
	public boolean ribbonToPlayer = true;
	public boolean showPoleHint = true;
	public boolean showInventoryButton;

	public boolean polesCastLight;
	/** Light levels, as of a torch or a lamp. */
	public int poleBrightness = 14;
	public int anchorBrightness = 14;
	public boolean linesCastLight = false;
	public int lineBrightness = 8;

	/** The colour a pole was last marked with, or null if none ever was. Not a setting: it is kept here to be remembered. */
	public @Nullable DyeColor lastMarkColor;

	private final transient List<Runnable> listeners = new ArrayList<>();

	/** The defaults. */
	public TetherCrumbsConfig() {
		this(BlockPoles.hasBlocks());
	}

	/** @param crafted whether there are tethers to craft */
	TetherCrumbsConfig(boolean crafted) {
		keysPlacePoles = !crafted;
		clickRemovesPole = !crafted;
		pickaxePlacesPole = !crafted;
		showInventoryButton = !crafted;
		polesCastLight = !crafted;
	}

	/** The settings in use. */
	public static TetherCrumbsConfig get() {
		if (instance == null) {
			instance = read(file(), BlockPoles.hasBlocks());
		}
		return instance;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(TetherCrumbs.MOD_ID + ".json");
	}

	/** What the settings mean for placing and connecting. */
	public TetherRules rules() {
		return TetherRules.of(linkDistance);
	}

	/** The rules of this player's own world, for whoever joins it as well. Whether poles cast light is up to each player. */
	public ServerRules hostRules() {
		return new ServerRules(linkDistance, true, 0, RemovePermission.ANYONE, !tethersMustBeCrafted);
	}

	/** Has something run after every change, to bring up to date what is derived from the settings and kept. */
	public void onChange(Runnable listener) {
		listeners.add(listener);
	}

	/** Puts changed settings into effect and writes them to the file. */
	public void save() {
		clamp();
		JsonFile.write(file(), this);
		listeners.forEach(Runnable::run);
	}

	/** Writes it to the file at once. No setting has changed, so nobody has to hear of it. */
	public void rememberMarkColor(DyeColor color) {
		if (color != lastMarkColor) {
			lastMarkColor = color;
			JsonFile.write(file(), this);
		}
	}

	/** Always gives usable settings, whatever is in the file and also if there is none. */
	static TetherCrumbsConfig read(Path file, boolean crafted) {
		TetherCrumbsConfig config = JsonFile.read(file, TetherCrumbsConfig.class, () -> new TetherCrumbsConfig(crafted));
		if (config == null) {
			return new TetherCrumbsConfig(crafted);
		}
		config.clamp();
		return config;
	}

	/**
	 * Brings every value into its range, because the file can be edited by hand. Gson makes null of a style, a corner,
	 * an animation or a dye it does not know.
	 */
	private void clamp() {
		TetherCrumbsConfig defaults = new TetherCrumbsConfig();
		linkDistance = ServerRules.LINK_DISTANCE.clamp(linkDistance);
		drawDistance = DRAW_DISTANCE.clamp(drawDistance);
		style = Objects.requireNonNullElse(style, defaults.style);
		tetherColor &= 0xFFFFFF;
		anchorColor &= 0xFFFFFF;
		ribbonWidth = RIBBON_WIDTH.clamp(ribbonWidth, defaults.ribbonWidth);
		droopPercent = DROOP_PERCENT.clamp(droopPercent);
		waveAnimation = Objects.requireNonNullElse(waveAnimation, defaults.waveAnimation);
		waveSpeed = WAVE_SPEED.clamp(waveSpeed, defaults.waveSpeed);
		waveSpacing = WAVE_SPACING.clamp(waveSpacing);
		waveDepthPercent = WAVE_DEPTH_PERCENT.clamp(waveDepthPercent);
		wiggleHeightCm = WIGGLE_HEIGHT_CM.clamp(wiggleHeightCm);
		wiggleLength = WIGGLE_LENGTH.clamp(wiggleLength, defaults.wiggleLength);
		spoolCorner = Objects.requireNonNullElse(spoolCorner, defaults.spoolCorner);
		spoolOffsetX = SPOOL_OFFSET.clamp(spoolOffsetX);
		spoolOffsetY = SPOOL_OFFSET.clamp(spoolOffsetY);
		spoolScale = SPOOL_SCALE.clamp(spoolScale, defaults.spoolScale);
		poleBrightness = BRIGHTNESS.clamp(poleBrightness);
		anchorBrightness = BRIGHTNESS.clamp(anchorBrightness);
		lineBrightness = BRIGHTNESS.clamp(lineBrightness);
	}
}
