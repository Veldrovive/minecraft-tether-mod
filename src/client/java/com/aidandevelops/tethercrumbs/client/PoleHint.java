package com.aidandevelops.tethercrumbs.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/** Text under the crosshair that says what the keys do to the pole looked at. Not there without one. */
public final class PoleHint implements HudElement {
	/** From the middle of the screen, in GUI pixels: just clear of the attack indicator, which ends at 25. */
	private static final int TOP = 28;
	private static final int LINE_HEIGHT = 10;
	private static final int COLOR = 0xFFE0E0E0;

	private final TetherCrumbsConfig config = TetherCrumbsConfig.get();
	private final TetherWorld world;
	private final LookedAtPole lookedAt;
	private final TetherKeys keys;
	private @Nullable Component text;
	/** The line below it. */
	private @Nullable Component markText;
	/** What the texts were put together for, while there is one: they are only made anew when any of it changes. */
	private int hintedPole = TetherSet.NO_POLE;
	private boolean hintedBlock;
	private boolean hintedAnchor;
	private InputConstants.@Nullable Key attackKey;
	private InputConstants.@Nullable Key tetherKey;
	private InputConstants.@Nullable Key anchorKey;
	private InputConstants.@Nullable Key markKey;

	public PoleHint(TetherWorld world, LookedAtPole lookedAt, TetherKeys keys) {
		this.world = world;
		this.lookedAt = lookedAt;
		this.keys = keys;
	}

	public void register() {
		// Below the chat and titles, and hidden together with the rest of the HUD.
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
				Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, "pole_hint"), this);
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
		int pole = config.showPoleHint ? lookedAt.id() : TetherSet.NO_POLE;
		if (pole == TetherSet.NO_POLE) {
			hintedPole = TetherSet.NO_POLE;
			text = null;
			markText = null;
		} else if (hasChanged(client, pole)) {
			text = describe(hintedBlock, hintedAnchor, attackKey == null ? null : TetherKeys.nameOf(client.options.keyAttack),
					keys.tetherKeyName(), keys.anchorKeyName());
			Component markKeyName = keys.markKeyName();
			markText = markKeyName == null ? null : text("mark", markKeyName);
		}
	}

	/** Whether the texts would be others than those there are, and takes in what they go by. */
	private boolean hasChanged(Minecraft client, int pole) {
		boolean block = PoleKinds.isBlock(world.tethers().kind(pole));
		boolean anchor = world.tethers().isAnchor(pole);
		// A block is broken whatever the setting.
		InputConstants.Key attack = block || config.clickRemovesPole ? KeyMappingHelper.getBoundKeyOf(client.options.keyAttack)
				: null;
		InputConstants.Key tether = keys.tetherKey();
		InputConstants.Key switching = keys.anchorKey();
		InputConstants.Key marking = keys.markKey();
		boolean same = hintedPole != TetherSet.NO_POLE && block == hintedBlock && anchor == hintedAnchor && attack == attackKey
				&& tether == tetherKey && switching == anchorKey && marking == markKey;
		hintedPole = pole;
		hintedBlock = block;
		hintedAnchor = anchor;
		attackKey = attack;
		tetherKey = tether;
		anchorKey = switching;
		markKey = marking;
		return !same;
	}

	/**
	 * Puts the hint together from the names of the keys, each null if it does nothing or is not bound.
	 *
	 * @param block  whether the pole is a block, which the attack key breaks and the other key removes
	 * @param anchor whether it is an anchor
	 * @return null if no key does anything
	 */
	static @Nullable Component describe(boolean block, boolean anchor, @Nullable Component attackKey,
			@Nullable Component tetherKey, @Nullable Component anchorKey) {
		Component remove = block ? join("both_actions", action("break", attackKey), action("remove", tetherKey))
				: action("remove", join("either_key", attackKey, tetherKey));
		return join("both_actions", remove, action(anchor ? "make_tether" : "make_anchor", anchorKey));
	}

	private static @Nullable Component action(String name, @Nullable Component key) {
		return key == null ? null : text(name, key);
	}

	/** Both parts in the text of that name, or the only one there is. */
	private static @Nullable Component join(String name, @Nullable Component first, @Nullable Component second) {
		if (first == null || second == null) {
			return first == null ? second : first;
		}
		return text(name, first, second);
	}

	private static Component text(String name, Object... arguments) {
		return Component.translatable("tethercrumbs.hint." + name, arguments);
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
