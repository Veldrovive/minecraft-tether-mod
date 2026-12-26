package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.SpvModule;
import com.mojang.renderpearl.frontend.shaders.SPIRVModule;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.util.shaderc.ShadercIncludeResolve;
import org.lwjgl.util.shaderc.ShadercIncludeResult;
import org.lwjgl.util.shaderc.ShadercIncludeResultRelease;

/** Compiles the shaders of every pipeline as the game does, which is otherwise only done when they are first drawn with. */
class ShaderTest {
	/** The version of Vulkan the game compiles for. */
	private static final int TARGET = 4202496;

	@BeforeAll
	static void startRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void theShadersOfAllPipelinesCompileAndFitTogether() throws Exception {
		for (RenderPipeline pipeline : TetherPipelines.ALL) {
			String name = pipeline.getLocation().toString();
			Set<String> bound = BindGroupLayout.flattenUniforms(pipeline.getBindGroupLayouts()).stream()
					.map(BindGroupLayout.UniformDescription::name).collect(Collectors.toSet());
			Map<ShaderType, SpvModule.Reflection> shaders = new HashMap<>();
			for (Map.Entry<ShaderType, Identifier> shader : pipeline.getShaders().entrySet()) {
				SpvModule.Reflection reflection = compile(pipeline, shader.getKey(), shader.getValue()).reflect();
				shaders.put(shader.getKey(), reflection);
				reflection.descriptors().forEach(uniform -> assertTrue(bound.contains(uniform.name()), name + ": " + uniform.name()));
			}
			Set<String> attributes = pipeline.getVertexFormatBindings().stream().filter(format -> format != null)
					.map(VertexFormat::getElements).flatMap(elements -> elements.stream()).map(VertexFormatElement::name)
					.collect(Collectors.toSet());
			shaders.get(ShaderType.VERTEX).inputs().forEach(input -> assertTrue(attributes.contains(input.name()),
					name + ": " + input.name()));
			Map<Integer, String> passedOn = shaders.get(ShaderType.VERTEX).outputs().stream().collect(Collectors.toMap(
					SpvModule.Reflection.InterfaceVariable::location, SpvModule.Reflection.InterfaceVariable::name));
			shaders.get(ShaderType.FRAGMENT).inputs().forEach(input -> assertEquals(input.name(),
					passedOn.get(input.location()), name));
		}
	}

	private static SpvModule compile(RenderPipeline pipeline, ShaderType type, Identifier id) {
		long compiler = Shaderc.shaderc_compiler_initialize();
		long options = Shaderc.shaderc_compile_options_initialize();
		Shaderc.shaderc_compile_options_set_target_env(options, Shaderc.shaderc_target_env_vulkan, TARGET);
		Shaderc.shaderc_compile_options_set_auto_bind_uniforms(options, true);
		Shaderc.shaderc_compile_options_set_generate_debug_info(options);
		Shaderc.shaderc_compile_options_set_optimization_level(options, Shaderc.shaderc_optimization_level_zero);
		pipeline.getShaderDefines().flags().forEach(flag -> Shaderc.shaderc_compile_options_add_macro_definition(options, flag, ""));
		// What little these take is left to the end of the tests.
		ShadercIncludeResolve resolve = ShadercIncludeResolve.create((data, requested, kind, from, depth) -> {
			Identifier include = Identifier.parse(MemoryUtil.memASCII(requested));
			ShadercIncludeResult result = ShadercIncludeResult.calloc();
			result.source_name(MemoryUtil.memUTF8(include.toString(), false));
			result.content(MemoryUtil.memUTF8(read(include, "include/", ""), false));
			return result.address();
		});
		Shaderc.shaderc_compile_options_set_include_callbacks(options, resolve,
				ShadercIncludeResultRelease.create((data, result) -> { }), 0L);
		long result = Shaderc.shaderc_compile_into_spv(compiler, read(id, "", type.getExtension()),
				type == ShaderType.FRAGMENT ? Shaderc.shaderc_fragment_shader : Shaderc.shaderc_vertex_shader, id.toString(), "main",
				options);
		assertEquals(Shaderc.shaderc_compilation_status_success, Shaderc.shaderc_result_get_compilation_status(result),
				() -> id + ": " + Shaderc.shaderc_result_get_error_message(result));
		return new SPIRVModule(id.toString(), Shaderc.shaderc_result_get_bytes(result), type, "main");
	}

	private static String read(Identifier id, String folder, String extension) {
		String path = "/assets/" + id.getNamespace() + "/shaders/" + folder + id.getPath() + extension;
		try (InputStream file = ShaderTest.class.getResourceAsStream(path)) {
			assertNotNull(file, path);
			return new String(file.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
