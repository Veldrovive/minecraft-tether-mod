package com.aidandevelops.tetherline.dev;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import jdk.jfr.Recording;

/** Java Flight Recorder for {@link PerfSelfTest}. Two kinds, because tracing every call would show in the samples. */
final class PerfRecording {
	private static final String PACKAGE = "com.aidandevelops.tetherline.";
	private static final String[] TRACED = {
			"client.TetherWorld::tick", "client.TetherWorld::showServerSet", "client.ServerTethers::tick",
			"client.LookedAtPole::tick", "client.TetherKeys::tick", "client.PoleHint::tick",
			"client.PoleHint::extractRenderState", "client.PlayerConnection::tick", "client.PlayerConnection::check",
			"client.PoleLighting::tick", "client.PoleLight::around", "client.SpoolHud::extractRenderState",
			"client.PolePicker::pick", "render.TetherRenderer::prepare", "render.TetherRenderer::draw",
			"render.TetherRenderer::updateLight", "render.TetherRenderer::moveCentre", "render.CellGeometry::lightSignature",
			"render.TetherRenderer::buildMeshes", "render.TetherRenderer::findVisibleMeshes", "render.CellGeometry::build",
			"render.CellMesh::<init>", "render.CellMesh::close", "render.PlayerRibbon::write", "render.PlayerRibbon::upload",
			"render.PlayerRibbon::connect", "render.FrameUniforms::write", "world.BlockSight::clip",
			"world.BlockSight::clear", "world.BlockSight::floorBelow", "core.TetherSet::snapshot", "io.TetherNbt::encode",
			"io.TetherNbt::decode", "server.TetherServer::sendTethers", "server.TetherServer::changed",
			"server.TetherData::of"};

	private Recording recording;

	/** Samples of what the threads run and allocate. */
	void startSampling() {
		recording = new Recording();
		recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(1));
		recording.enable("jdk.NativeMethodSample").withPeriod(Duration.ofMillis(5));
		recording.enable("jdk.ObjectAllocationSample").with("throttle", "3000/s").withStackTrace();
		recording.enable("jdk.GarbageCollection");
		recording.enable("jdk.ThreadCPULoad").withPeriod(Duration.ofSeconds(1));
		recording.start();
	}

	/** Every call of the mod's entry points, with how long it took. */
	void startTracing() {
		recording = new Recording();
		String filter = PACKAGE + String.join(";" + PACKAGE, TRACED);
		recording.enable("jdk.MethodTrace").with("filter", filter).withThreshold(Duration.ZERO).withoutStackTrace();
		recording.start();
	}

	/** Every request to mesh a section of the world again. */
	void startTracingSections() {
		recording = new Recording();
		recording.enable("jdk.MethodTrace").with("filter", "net.minecraft.client.renderer.extract.LevelExtractor::setSectionDirty")
				.withThreshold(Duration.ZERO).withStackTrace();
		recording.start();
	}

	void stop(Path file) {
		try {
			Files.createDirectories(file.getParent());
			recording.stop();
			recording.dump(file);
			recording.close();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
