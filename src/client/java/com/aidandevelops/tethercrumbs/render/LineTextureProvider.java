package com.aidandevelops.tethercrumbs.render;

import java.io.IOException;
import java.nio.file.Path;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Loads the texture of a line, of any size, with its smaller levels down to where the shorter side is a single texel, for lines far away. The
 * game's own loader stops at the first odd width or height, and in the smaller levels gives holes a colour.
 */
record LineTextureProvider(GpuSampler sampler) implements TextureProvider<TextureContents, TextureResources> {
	@Override
	public TextureContents prepareState(ResourceManager resources, Identifier id) throws IOException {
		return TextureContents.load(resources, id);
	}

	@Override
	public TextureContents missingState() {
		return TextureContents.createMissing();
	}

	@Override
	public TextureResources createTexture(TextureContents contents, Identifier id) {
		NativeImage image = contents.image();
		int width = image.getWidth();
		int height = image.getHeight();
		int[] pixels = new int[width * height];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				pixels[y * width + x] = image.getPixel(x, y);
			}
		}

		GpuDevice device = RenderSystem.getDevice();
		int levels = TextureLevels.count(width, height);
		GpuTexture texture = device.createTexture(id::toString,
				GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, width, height, 1, levels);
		image.writeToGpuTexture(device.createCommandEncoder(), texture, 0, 0, 0, 0);
		for (int level = 1; level < levels; level++) {
			int levelWidth = TextureLevels.size(width, level);
			int[] smaller = TextureLevels.shrink(pixels, width, height, level);
			try (NativeImage levelImage = new NativeImage(levelWidth, TextureLevels.size(height, level), false)) {
				for (int i = 0; i < smaller.length; i++) {
					levelImage.setPixel(i % levelWidth, i / levelWidth, smaller[i]);
				}
				levelImage.writeToGpuTexture(device.createCommandEncoder(), texture, level, 0, 0, 0);
			}
		}
		return new TextureResources(texture, device.createTextureView(texture), sampler);
	}

	@Override
	public void dumpContents(Identifier id, Path directory, TextureResources texture) {
		texture.dumpContents(id, directory);
	}

	@Override
	public void releaseTexture(TextureResources texture) {
		texture.close();
	}
}
