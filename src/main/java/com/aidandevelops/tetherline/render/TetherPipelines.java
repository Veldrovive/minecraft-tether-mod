package com.aidandevelops.tetherline.render;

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

import com.aidandevelops.tetherline.TetherlineClient;

/**
 * The mod's two render pipelines. Attribute names are matched to the shaders' inputs by the game, which compiles the
 * pipelines when they are first used: its list of pipelines to compile at start is closed before mods load.
 */
final class TetherPipelines {
	static final int VERTEX_BINDING = 0;
	/** One value per draw instead of per vertex, so a cell needs no uniform of its own. */
	static final int ORIGIN_BINDING = 1;

	private static final VertexFormat RIBBON_VERTEX = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("TangentSide", GpuFormat.RGBA8_SNORM)
			.addAttribute("PathDistance", GpuFormat.R32_FLOAT)
			.build();
	private static final VertexFormat POLE_VERTEX = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA8_UNORM)
			.build();
	private static final VertexFormat ORIGIN = VertexFormat.builder(1)
			.addAttribute("CellOrigin", GpuFormat.RGB32_SINT)
			.build();

	private static final RenderPipeline.Snippet COMMON = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.FOG)
			.withBindGroupLayout(BindGroupLayout.builder()
					.withUniform(FrameUniforms.NAME, UniformType.UNIFORM_BUFFER).build())
			.withVertexBinding(ORIGIN_BINDING, ORIGIN)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.buildSnippet();

	/**
	 * Blended for its soft edge, yet it writes depth: it is drawn before water, glass and the sky, which would
	 * otherwise be painted over it.
	 */
	static final RenderPipeline RIBBON = RenderPipeline.builder(COMMON)
			.withLocation(id("pipeline/ribbon"))
			.withVertexShader(id("core/ribbon"))
			.withFragmentShader(id("core/ribbon"))
			.withVertexBinding(VERTEX_BINDING, RIBBON_VERTEX)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withCull(false)
			.build();

	static final RenderPipeline POLE = RenderPipeline.builder(COMMON)
			.withLocation(id("pipeline/pole"))
			.withVertexShader(id("core/pole"))
			.withFragmentShader(id("core/pole"))
			.withVertexBinding(VERTEX_BINDING, POLE_VERTEX)
			.withColorTargetState(ColorTargetState.DEFAULT)
			.build();

	private TetherPipelines() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(TetherlineClient.MOD_ID, path);
	}
}
