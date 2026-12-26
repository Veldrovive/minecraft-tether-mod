package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.BufferOverflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.TetherCrumbsConfig;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;

class MeshGuardTest {
	private final MeshGuard guard = new MeshGuard();
	private final TetherCrumbsConfig config = new TetherCrumbsConfig();
	private final List<LogEvent> logged = new ArrayList<>();
	private final AbstractAppender appender = new AbstractAppender("test", null, null, true, Property.EMPTY_ARRAY) {
		@Override
		public void append(LogEvent event) {
			logged.add(event.toImmutable());
		}
	};

	@BeforeEach
	void listen() {
		appender.start();
		((Logger) LogManager.getLogger(TetherCrumbs.LOGGER.getName())).addAppender(appender);
	}

	@AfterEach
	void stopListening() {
		((Logger) LogManager.getLogger(TetherCrumbs.LOGGER.getName())).removeAppender(appender);
	}

	private static TetherSet onePole(int x) {
		TetherSet set = new TetherSet();
		set.place(PolePosition.onFloor(x, 0, 0), false, TetherRules.DEFAULT, TestSets.CLEAR);
		return set;
	}

	/** Marks the pole when its light is asked for, which is after its vertices were counted. */
	private CellGeometry overflowing(TetherSet set) {
		config.style = TetherStyle.ROPE;
		set.setMark(0, 0);
		return CellGeometry.build(set, set.cellOf(0), config, false, (x, y, z) -> {
			set.setMark(0, 1);
			return 0;
		});
	}

	@Test
	void aCellThatOverflowsIsLeftOutAndLoggedOnce() {
		TetherSet set = onePole(0);
		TetherSet elsewhere = onePole(100);
		assertThrows(BufferOverflowException.class, () -> overflowing(set));

		assertNull(guard.build(set.cellOf(0), () -> overflowing(set)));
		assertNull(guard.build(set.cellOf(0), () -> overflowing(set)));
		assertEquals(1, logged.size());
		assertEquals(BufferOverflowException.class, logged.getFirst().getThrown().getClass());

		assertNull(guard.build(elsewhere.cellOf(0), () -> overflowing(elsewhere)));
		assertEquals(2, logged.size());
	}

	@Test
	void aCellThatFailedIsBuiltWhenItCanBe() {
		TetherSet set = onePole(0);
		assertNull(guard.build(set.cellOf(0), () -> overflowing(set)));
		try (CellGeometry geometry = guard.build(set.cellOf(0),
				() -> CellGeometry.build(set, set.cellOf(0), config, false, LightSource.NONE))) {
			assertNotNull(geometry);
		}
	}

	/** The other way about: a mark that goes away while the cell is built leaves a part of the buffer unwritten. */
	@Test
	void aCellThatIsNotFilledIsLeftOut() {
		TetherSet set = onePole(0);
		set.setMark(0, 1);
		config.style = TetherStyle.ROPE;
		assertNull(guard.build(set.cellOf(0), () -> CellGeometry.build(set, set.cellOf(0), config, false, (x, y, z) -> {
			set.setMark(0, 0);
			return 0;
		})));
		assertEquals(IllegalStateException.class, logged.getFirst().getThrown().getClass());
	}

	@Test
	void aRibbonThatOverflowsIsLeftOutAndLoggedOnce() {
		ByteBuffer data = ByteBuffer.allocate(RibbonShape.vertices(4) * RibbonShape.VERTEX_BYTES);
		Runnable tooLong = () -> RibbonShape.write(data.clear(), 5, 0, 0, 0, 0, 0, 6, 0, 0, 6, 1, 5, t -> 0);
		assertFalse(guard.writePlayerRibbon(tooLong));
		assertFalse(guard.writePlayerRibbon(tooLong));
		assertEquals(1, logged.size());
		assertEquals(BufferOverflowException.class, logged.getFirst().getThrown().getClass());
		assertTrue(guard.writePlayerRibbon(() -> RibbonShape.write(data.clear(), 4, 0, 0, 0, 0, 0, 6, 0, 0, 6, 1, 5, t -> 0)));
	}
}
