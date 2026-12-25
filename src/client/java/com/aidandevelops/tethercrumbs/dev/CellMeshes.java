package com.aidandevelops.tethercrumbs.dev;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import com.aidandevelops.tethercrumbs.render.TetherRenderer;

/** Remembers the meshes a renderer has, to tell later whether they are still the same ones, for {@link PerfSelfTest}. */
final class CellMeshes {
	private static final Set<Object> KNOWN = Collections.newSetFromMap(new IdentityHashMap<>());

	private CellMeshes() {
	}

	/** Remembers those there are now, and tells how many. */
	static int made(TetherRenderer renderer) {
		KNOWN.clear();
		forEach(renderer);
		return KNOWN.size();
	}

	/** How many there are now that were not there then. */
	static int changed(TetherRenderer renderer) {
		int known = KNOWN.size();
		forEach(renderer);
		return KNOWN.size() - known;
	}

	private static void forEach(TetherRenderer renderer) {
		for (Object cell : (List<?>) PerfProbe.get(renderer, "cells")) {
			Object mesh = PerfProbe.get(cell, "mesh");
			if (mesh != null) {
				KNOWN.add(mesh);
			}
		}
	}
}
