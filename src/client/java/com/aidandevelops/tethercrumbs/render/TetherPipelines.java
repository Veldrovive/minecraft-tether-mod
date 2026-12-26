package com.aidandevelops.tethercrumbs.render;

import java.util.List;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;

import com.aidandevelops.tethercrumbs.TetherCrumbs;

/**
 * The mod's render pipelines: two for poles and two for lines, which are lit by the world or give off light. What a
 * {@link TetherStyle} looks like beyond that is in its {@link StyleTextures}. Attribute names are matched to the shaders'
 * inputs by the game, which compiles the pipelines when they are first used: its list of pipelines to compile at start is
 * closed before mods load.
 */
final class TetherPipelines {
	static final int VERTEX_BINDING = 0;
	/** One value per draw instead of per vertex, so a cell needs no uniform of its own. */
	static final int ORIGIN_BINDING = 1;
	/** The texture of the lines or the poles, and the lightmap, by the names under which all of the game's shaders know them. */
	static final String TEXTURE = "Sampler0";
	static final String LIGHTMAP = "Sampler2";

	private static final VertexFormat RIBBON_VERTEX = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("TangentSide", GpuFormat.RGBA8_SNORM)
			.addAttribute("PathDistance", GpuFormat.R32_FLOAT)
			.addAttribute("HopDistance", GpuFormat.R32_FLOAT)
			.addAttribute("Light", GpuFormat.RG8_UNORM)
			.addAttribute("HopDirection", GpuFormat.R16_SNORM)
			.addAttribute("PlaceLength", GpuFormat.RG16_UNORM)
			.build();
	private static final VertexFormat POLE_VERTEX = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA8_UNORM)
			.addAttribute("Light", GpuFormat.RG16_SINT)
			.addAttribute("TexturePlace", GpuFormat.RG16_UNORM)
			.build();
	private static final VertexFormat ORIGIN = VertexFormat.builder(1)
			.addAttribute("CellOrigin", GpuFormat.RGB32_SINT)
			.build();

	private static final RenderPipeline.Snippet COMMON = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.FOG)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withBindGroupLayout(BindGroupLayout.builder()
					.withUniform(FrameUniforms.NAME, UniformType.UNIFORM_BUFFER).build())
			.withVertexBinding(ORIGIN_BINDING, ORIGIN)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.buildSnippet();

	private static final RenderPipeline.Snippet LIT = RenderPipeline.builder()
			.withBindGroupLayout(BindGroupLayouts.SAMPLER2)
			.withShaderDefine("LIT")
			.buildSnippet();

	private static final RenderPipeline POLE = createPole("pole").build();
	private static final RenderPipeline LIT_POLE = createPole("lit_pole").withSnippet(LIT).build();
	// Blended for its soft edge, yet it writes depth: it is drawn before water, glass and the sky, which would otherwise be
	// painted over it.
	private static final RenderPipeline LINE = createLine("glow")
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).build();
	private static final RenderPipeline LIT_LINE = createLine("lit_line").withSnippet(LIT)
			.withColorTargetState(ColorTargetState.DEFAULT).build();
	/** All of them, for the test that compiles their shaders. */
	static final List<RenderPipeline> ALL = List.of(POLE, LIT_POLE, LINE, LIT_LINE);

	private TetherPipelines() {
	}

	static RenderPipeline pole(TetherStyle style) {
		return style.lit ? LIT_POLE : POLE;
	}

	static RenderPipeline line(TetherStyle style) {
		return style.lit ? LIT_LINE : LINE;
	}

	private static RenderPipeline.Builder createPole(String name) {
		return RenderPipeline.builder(COMMON)
				.withLocation(id("pipeline/" + name))
				.withVertexShader(id("core/pole"))
				.withFragmentShader(id("core/pole"))
				.withVertexBinding(VERTEX_BINDING, POLE_VERTEX)
				.withColorTargetState(ColorTargetState.DEFAULT);
	}

	private static RenderPipeline.Builder createLine(String name) {
		return RenderPipeline.builder(COMMON)
				.withLocation(id("pipeline/" + name))
				.withVertexShader(id("core/ribbon"))
				.withFragmentShader(id("core/" + name))
				.withVertexBinding(VERTEX_BINDING, RIBBON_VERTEX)
				.withCull(false);
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, path);
	}
}
