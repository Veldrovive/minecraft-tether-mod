package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

import javax.imageio.ImageIO;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.render.PoleShape.Box;
import com.aidandevelops.tethercrumbs.render.PoleShape.Patch;

/** Says nothing about what is on the pictures, which are there to be painted over. */
class StyleTexturesTest {
	@Test
	void everyStyleHasItsPictures() throws IOException {
		for (TetherStyle style : TetherStyle.values()) {
			assertIsPicture(StyleTextures.lineId(style));
			assertIsPicture(StyleTextures.poleId(style));
		}
	}

	private static void assertIsPicture(Identifier id) throws IOException {
		try (InputStream file = StyleTexturesTest.class.getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath())) {
			assertNotNull(file, id.toString());
			assertNotNull(ImageIO.read(file), id.toString());
		}
	}

	/** So that what is painted on one part does not show on another. */
	@Test
	void partsHavePlacesOfTheirOwnOnThePicture() {
		for (TetherStyle style : TetherStyle.values()) {
			Set<Patch> patches = new HashSet<>();
			for (PoleShape shape : new PoleShape[] {style.shape(PoleKinds.TORCH_TETHER, false),
					style.shape(PoleKinds.TORCH_TETHER, true), style.mark(false), style.mark(true)}) {
				for (Box box : shape.boxes(Mount.FLOOR)) {
					patches.add(box.patch());
				}
			}
			for (Patch one : patches) {
				assertTrue(one.left() >= 0 && one.top() >= 0 && one.left() + one.width() <= Patch.SHEET_SIZE
						&& one.top() + one.height() <= Patch.SHEET_SIZE, style + ": " + one);
				for (Patch other : patches) {
					assertFalse(one != other && one.left() < other.left() + other.width() && other.left() < one.left() + one.width()
							&& one.top() < other.top() + other.height() && other.top() < one.top() + one.height(),
							style + ": " + one + " and " + other);
				}
			}
		}
	}
}
