package com.aidandevelops.tethercrumbs.render;

import java.util.Locale;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;

import com.aidandevelops.tethercrumbs.TetherCrumbs;

/**
 * The two textures of each {@link TetherStyle}, {@code textures/line/<name>.png} and {@code textures/pole/<name>.png}. The
 * game's texture manager holds them, so a resource pack can replace them and they are read again when packs are.
 */
final class StyleTextures {
	private TextureHandle line;
	private TextureHandle pole;

	/** Needs the GPU device. */
	StyleTextures() {
		// Across the line it must not run over to the other edge; along it, it repeats.
		GpuSampler lineSampler = RenderSystem.getSamplerCache()
				.getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, true);
		TextureManager manager = Minecraft.getInstance().getTextureManager();
		for (TetherStyle style : TetherStyle.values()) {
			manager.registerProvider(lineId(style), new LineTextureProvider(lineSampler));
		}
	}

	static Identifier lineId(TetherStyle style) {
		return id("line", style);
	}

	static Identifier poleId(TetherStyle style) {
		return id("pole", style);
	}

	private static Identifier id(String folder, TetherStyle style) {
		return Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID,
				"textures/" + folder + "/" + style.name().toLowerCase(Locale.ROOT) + ".png");
	}

	/** Takes the textures of this style for the frame that begins. Must run outside a render pass. */
	void select(TetherStyle style) {
		TextureManager manager = Minecraft.getInstance().getTextureManager();
		line = manager.getTexture(lineId(style));
		pole = manager.getTexture(poleId(style));
	}

	void bindLine(RenderPass pass) {
		bind(pass, line);
	}

	void bindPole(RenderPass pass) {
		bind(pass, pole);
	}

	private static void bind(RenderPass pass, TextureHandle texture) {
		pass.setUniform(TetherPipelines.TEXTURE, texture.textureView(), texture.sampler());
	}
}
