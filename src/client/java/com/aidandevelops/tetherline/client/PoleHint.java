package com.aidandevelops.tetherline.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tetherline.Tetherline;
import com.aidandevelops.tetherline.TetherlineConfig;
import com.aidandevelops.tetherline.core.TetherSet;

/** Text under the crosshair that says what the keys do to the pole looked at. Not there without one. */
public final class PoleHint implements HudElement {
	/** From the middle of the screen, in GUI pixels: just clear of the attack indicator, which ends at 25. */
	private static final int TOP = 28;
	private static final int LINE_HEIGHT = 10;
	private static final int COLOR = 0xFFE0E0E0;

	private final TetherlineConfig config = TetherlineConfig.get();
	private final TetherWorld world;
	private final LookedAtPole lookedAt;
	private final TetherKeys keys;
	private @Nullable Component text;
	/** The line below it. */
	private @Nullable Component markText;

	public PoleHint(TetherWorld world, LookedAtPole lookedAt, TetherKeys keys) {
		this.world = world;
		this.lookedAt = lookedAt;
		this.keys = keys;
	}

	public void register() {
		// Below the chat and titles, and hidden together with the rest of the HUD.
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
				Identifier.fromNamespaceAndPath(Tetherline.MOD_ID, "pole_hint"), this);
	}

	/** The first line that is on the screen now, or null for nothing. */
	public @Nullable Component text() {
		return text;
	}

	/** The line about marking, or null for nothing. */
	public @Nullable Component markText() {
		return markText;
	}

	/** Must run after the keys, so that what they change shows at once. */
	public void tick(Minecraft client) {
		int pole = lookedAt.id();
		text = pole == TetherSet.NO_POLE || !config.showPoleHint ? null
				: describe(world.tethers().isAnchor(pole),
						config.clickRemovesPole ? TetherKeys.nameOf(client.options.keyAttack) : null, keys.tetherKeyName(),
						keys.anchorKeyName());
		Component markKey = keys.markKeyName();
		markText = pole == TetherSet.NO_POLE || !config.showPoleHint || markKey == null ? null : text("mark", markKey);
	}

	/**
	 * Puts the hint together from the names of the keys, each null if it does nothing or is not bound.
	 *
	 * @param anchor whether the pole is an anchor
	 * @return null if no key does anything
	 */
	static @Nullable Component describe(boolean anchor, @Nullable Component attackKey, @Nullable Component tetherKey,
			@Nullable Component anchorKey) {
		Component removeKeys = join("either_key", attackKey, tetherKey);
		return join("both_actions",
				removeKeys == null ? null : text("remove", removeKeys),
				anchorKey == null ? null : text(anchor ? "make_tether" : "make_anchor", anchorKey));
	}

	/** Both parts in the text of that name, or the only one there is. */
	private static @Nullable Component join(String name, @Nullable Component first, @Nullable Component second) {
		if (first == null || second == null) {
			return first == null ? second : first;
		}
		return text(name, first, second);
	}

	private static Component text(String name, Object... arguments) {
		return Component.translatable("tetherline.hint." + name, arguments);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int top = graphics.guiHeight() / 2 + TOP;
		drawLine(graphics, text, top);
		drawLine(graphics, markText, top + LINE_HEIGHT);
	}

	private static void drawLine(GuiGraphicsExtractor graphics, @Nullable Component line, int top) {
		if (line != null) {
			graphics.centeredText(Minecraft.getInstance().font, line, graphics.guiWidth() / 2, top, COLOR);
		}
	}
}
