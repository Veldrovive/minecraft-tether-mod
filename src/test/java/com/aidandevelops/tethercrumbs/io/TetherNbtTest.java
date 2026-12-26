package com.aidandevelops.tethercrumbs.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;

public class TetherNbtTest {
	public static void assertSame(TetherSnapshot expected, TetherSnapshot actual) {
		assertEquals(expected.nextId(), actual.nextId());
		assertEquals(expected.poleCount(), actual.poleCount());
		assertEquals(expected.linkCount(), actual.linkCount());
		for (int pole = 0; pole < expected.poleCount(); pole++) {
			assertEquals(expected.id(pole), actual.id(pole));
			assertEquals(expected.position(pole), actual.position(pole));
			assertEquals(expected.kind(pole), actual.kind(pole));
			assertEquals(expected.isAnchor(pole), actual.isAnchor(pole));
			assertEquals(expected.mark(pole), actual.mark(pole));
			assertEquals(ownerOf(expected, pole), ownerOf(actual, pole));
			assertEquals(expected.linkStart(pole), actual.linkStart(pole));
		}
		for (int link = 0; link < expected.linkCount(); link++) {
			assertEquals(expected.lowerPole(link), actual.lowerPole(link));
		}
	}

	private static @Nullable UUID ownerOf(TetherSnapshot snapshot, int pole) {
		return snapshot.owner(pole) == TetherSnapshot.NO_OWNER ? null : snapshot.owners().get(snapshot.owner(pole));
	}

	/** With gaps in the ids and the last id gone. */
	public static TetherSnapshot sample(int poles) {
		TetherSet set = TestSets.world(poles, 11);
		for (int id = 5; id < poles; id += 7) {
			set.remove(id);
		}
		set.remove(poles - 1);
		return set.snapshot();
	}

	@Test
	void roundTrips() throws IOException {
		for (TetherSnapshot snapshot : new TetherSnapshot[] {TetherSnapshot.EMPTY, sample(50), sample(20_000)}) {
			CompoundTag tag = TetherNbt.encode(snapshot);
			assertSame(snapshot, TetherNbt.decode(tag));
			// Decoding must leave the tag as it was.
			assertSame(snapshot, TetherNbt.decode(tag));
		}
	}

	/** After all poles were cleared. */
	@Test
	void theNextIdSurvivesWithoutPoles() throws IOException {
		CompoundTag tag = TetherNbt.encode(new TetherSet(sample(50)).emptied().snapshot());
		assertEquals(0, TetherNbt.decode(tag).poleCount());
		assertEquals(50, TetherNbt.decode(tag).nextId());
		tag.remove("nextId");
		assertEquals(0, TetherNbt.decode(tag).nextId());
	}

	@Test
	void ownersSurvive() throws IOException {
		TetherSet set = new TetherSet();
		UUID[] placers = {TestSets.ALEX, TestSets.ALEX, null, TestSets.STEVE, TestSets.ALEX};
		for (int i = 0; i < placers.length; i++) {
			set.place(PolePosition.onFloor(i * 9, 0, 0), PoleKinds.DRAWN, false, placers[i], TetherRules.DEFAULT, TestSets.CLEAR);
		}
		TetherSet restored = new TetherSet(TetherNbt.decode(TetherNbt.encode(set.snapshot())));
		for (int id = 0; id < placers.length; id++) {
			assertEquals(placers[id], restored.owner(id));
		}
		assertEquals(3, restored.countOwnedBy(TestSets.ALEX));
	}

	@Test
	void mountsSurvive() throws IOException {
		Random random = new Random(12);
		TetherSet set = new TetherSet();
		for (int i = 0; i < 2000; i++) {
			set.place(TestSets.anyPosition(random, 100), i % 30 == 0, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		assertSame(set.snapshot(), TetherNbt.decode(TetherNbt.encode(set.snapshot())));
	}

	@Test
	void marksSurvive() throws IOException {
		TetherSet set = new TetherSet(sample(2000));
		TetherSnapshot without = set.snapshot();
		for (int id = 0; id < 2000; id += 3) {
			if (set.contains(id)) {
				set.setMark(id, id % (Marks.COLORS + 1));
			}
		}
		TetherSnapshot marked = set.snapshot();
		TetherSnapshot read = TetherNbt.decode(TetherNbt.encode(marked));
		assertSame(marked, read);
		assertEquals(3, new TetherSet(read).mark(3));
		// A byte a pole, and nothing more than the empty array when there are none.
		assertEquals(marked.poleCount(), size(TetherNbt.encode(marked)) - size(TetherNbt.encode(without)));
	}

	@Test
	void kindsSurvive() throws IOException {
		TetherSet drawn = new TetherSet();
		TetherSet mixed = new TetherSet();
		for (int i = 0; i < 300; i++) {
			PolePosition position = PolePosition.onFloor(i * 9, 0, 0);
			drawn.place(position, i == 0, TetherRules.DEFAULT, TestSets.CLEAR);
			mixed.place(position, i % 3, i == 0, null, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		TetherSnapshot read = TetherNbt.decode(TetherNbt.encode(mixed.snapshot()));
		assertSame(mixed.snapshot(), read);
		assertEquals(PoleKinds.TORCH_TETHER, new TetherSet(read).kind(2));
		// A byte a pole, and nothing more than the empty array when all are drawn.
		assertEquals(300, size(TetherNbt.encode(mixed.snapshot())) - size(TetherNbt.encode(drawn.snapshot())));
		assertEquals(0, TetherNbt.encode(drawn.snapshot()).getByteArray("kinds").orElseThrow().length);
	}

	private static int size(CompoundTag tag) throws IOException {
		ByteArrayOutputStream plain = new ByteArrayOutputStream();
		NbtIo.write(tag, new DataOutputStream(plain));
		return plain.size();
	}

	@Test
	void extremePositionsSurviveTheSteps() throws IOException {
		TetherSet set = new TetherSet();
		int[] corners = {Integer.MIN_VALUE, Integer.MAX_VALUE, 0, -30_000_000, 30_000_000};
		for (int corner : corners) {
			set.place(PolePosition.onFloor(corner, corner, corner), false, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		assertEquals(corners.length, set.poleCount());
		assertSame(set.snapshot(), TetherNbt.decode(TetherNbt.encode(set.snapshot())));
	}

	/** Where links were chosen again, they lead from any pole to any other, not only from new ones to older ones. */
	@Test
	void linksThatWereChosenAgainSurvive() throws IOException {
		TetherSet set = new TetherSet();
		int hub = TestSets.place(set, 0, 0, 0, false, TetherRules.DEFAULT).id();
		int[][] around = {{12, 0}, {-12, 0}, {0, 12}, {0, -12}};
		for (int[] at : around) {
			TestSets.place(set, at[0], 0, at[1], false, TetherRules.DEFAULT);
		}
		int[] later = {0};
		set.forEachNeighbour(hub, id -> later[0] += id > hub ? 1 : 0);
		assertEquals(4, later[0]);
		TestSets.place(set, 6, 0, 0, false, TetherRules.DEFAULT);
		set.remove(2, TetherRules.DEFAULT, TestSets.CLEAR);
		assertSame(set.snapshot(), TetherNbt.decode(TetherNbt.encode(set.snapshot())));

		TetherSet world = TestSets.world(2000, 5);
		for (int id = 0; id < 2000; id += 7) {
			world.remove(id, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		world.relink(0, 0, 0, 1e6, TetherRules.of(10), TestSets.CLEAR);
		assertSame(world.snapshot(), TetherNbt.decode(TetherNbt.encode(world.snapshot())));
	}

	/** One more would be written as a negative number. */
	@Test
	void theMostLinksThatAPoleGetsSurvive() throws IOException {
		TetherSet set = TestSets.hub();
		assertEquals(TetherSet.MAX_LINKS_TO_LOWER, set.linkCount());
		assertSame(set.snapshot(), TetherNbt.decode(TetherNbt.encode(set.snapshot())));
	}

	@Test
	void aRestoredSetBehavesLikeTheOriginal() throws IOException {
		TetherSet original = TestSets.world(2000, 12);
		TetherSet restored = new TetherSet(TetherNbt.decode(TetherNbt.encode(original.snapshot())));
		restored.recomputeDistances();
		original.recomputeDistances();
		for (int id = 0; id < 2000; id++) {
			assertEquals(original.distance(id), restored.distance(id));
		}
		assertEquals(original.place(PolePosition.onFloor(0, 0, 0), false, TetherRules.DEFAULT, TestSets.CLEAR),
				restored.place(PolePosition.onFloor(0, 0, 0), false, TetherRules.DEFAULT, TestSets.CLEAR));
	}

	@Test
	void rejectsWhatIsNotAValidSet() {
		assertThrows(IOException.class, () -> TetherNbt.decode(new CompoundTag()));
		assertInvalid(tag -> tag.putInt("format", 5));
		assertInvalid(tag -> tag.putInt("format", 0));
		assertInvalid(tag -> tag.remove("mounts"));
		assertInvalid(tag -> tag.putByteArray("mounts", new byte[3]));
		assertInvalid(tag -> tag.putByteArray("mounts", bytesWith(6)));
		assertInvalid(tag -> tag.putByteArray("mounts", bytesWith(8)));
		assertInvalid(tag -> tag.putByteArray("mounts", bytesWith(-128)));
		assertInvalid(tag -> tag.remove("kinds"));
		assertInvalid(tag -> tag.putByteArray("kinds", new byte[3]));
		assertInvalid(tag -> tag.putByteArray("kinds", bytesWith(3)));
		assertInvalid(tag -> tag.putByteArray("kinds", bytesWith(-1)));
		assertInvalid(tag -> tag.remove("marks"));
		assertInvalid(tag -> tag.putByteArray("marks", new byte[3]));
		assertInvalid(tag -> tag.putByteArray("marks", bytesWith(17)));
		assertInvalid(tag -> tag.putByteArray("marks", bytesWith(-1)));
		assertInvalid(tag -> tag.remove("links"));
		assertInvalid(tag -> tag.remove("ownerRuns"));
		assertInvalid(tag -> tag.putIntArray("owners", new int[3]));
		assertInvalid(tag -> tag.getIntArray("ownerRuns").orElseThrow()[0] = 0);
		assertInvalid(tag -> tag.getIntArray("ownerRuns").orElseThrow()[0] = -2);
		assertInvalid(tag -> tag.putInt("nextId", 3));
		assertInvalid(tag -> tag.putIntArray("y", new int[3]));
		assertInvalid(tag -> tag.putIntArray("anchors", new int[] {1000}));
		assertInvalid(tag -> tag.putIntArray("idRuns", new int[] {0, Integer.MAX_VALUE}));
		assertInvalid(tag -> tag.putIntArray("idRuns", new int[] {0, 1}));
		assertInvalid(tag -> tag.getIntArray("links").orElseThrow()[0] = 0);
		assertInvalid(tag -> tag.getIntArray("links").orElseThrow()[0] = 100);
		assertInvalid(tag -> tag.getByteArray("linkCounts").orElseThrow()[3] = -1);
		assertInvalid(tag -> tag.getByteArray("linkCounts").orElseThrow()[3]++);
	}

	/** One a pole. */
	private static byte[] bytesWith(int wrong) {
		byte[] bytes = new byte[sample(50).poleCount()];
		bytes[7] = (byte) wrong;
		return bytes;
	}

	private static void assertInvalid(Consumer<CompoundTag> damage) {
		CompoundTag tag = TetherNbt.encode(sample(50));
		damage.accept(tag);
		assertThrows(IOException.class, () -> TetherNbt.decode(tag));
	}
}
