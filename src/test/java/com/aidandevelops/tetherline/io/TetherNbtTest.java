package com.aidandevelops.tetherline.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tetherline.core.TestSets;
import com.aidandevelops.tetherline.core.TetherRules;
import com.aidandevelops.tetherline.core.TetherSet;
import com.aidandevelops.tetherline.core.TetherSnapshot;

public class TetherNbtTest {
	public static void assertSame(TetherSnapshot expected, TetherSnapshot actual) {
		assertEquals(expected.nextId(), actual.nextId());
		assertEquals(expected.poleCount(), actual.poleCount());
		assertEquals(expected.linkCount(), actual.linkCount());
		for (int pole = 0; pole < expected.poleCount(); pole++) {
			assertEquals(expected.id(pole), actual.id(pole));
			assertEquals(expected.blockX(pole), actual.blockX(pole));
			assertEquals(expected.ySixteenths(pole), actual.ySixteenths(pole));
			assertEquals(expected.blockZ(pole), actual.blockZ(pole));
			assertEquals(expected.isAnchor(pole), actual.isAnchor(pole));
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

	@Test
	void ownersSurvive() throws IOException {
		TetherSet set = new TetherSet();
		UUID[] placers = {TestSets.ALEX, TestSets.ALEX, null, TestSets.STEVE, TestSets.ALEX};
		for (int i = 0; i < placers.length; i++) {
			set.place(i * 9, 0, 0, false, placers[i], TetherRules.DEFAULT, TestSets.CLEAR);
		}
		TetherSet restored = new TetherSet(TetherNbt.decode(TetherNbt.encode(set.snapshot())));
		for (int id = 0; id < placers.length; id++) {
			assertEquals(placers[id], restored.owner(id));
		}
		assertEquals(3, restored.countOwnedBy(TestSets.ALEX));
	}

	@Test
	void readsTheFormatWithoutOwners() throws IOException {
		TetherSnapshot snapshot = sample(50);
		CompoundTag tag = TetherNbt.encode(snapshot);
		tag.putInt("format", 1);
		tag.remove("owners");
		tag.remove("ownerRuns");
		assertSame(snapshot, TetherNbt.decode(tag));
	}

	@Test
	void allPolesCanBeGivenToOnePlayer() throws IOException {
		TetherSnapshot given = TetherNbt.decode(TetherNbt.encode(sample(50).ownedBy(TestSets.STEVE)));
		assertEquals(List.of(TestSets.STEVE), given.owners());
		assertEquals(given.poleCount(), new TetherSet(given).countOwnedBy(TestSets.STEVE));
	}

	@Test
	void extremePositionsSurviveTheSteps() throws IOException {
		TetherSet set = new TetherSet();
		int[] corners = {Integer.MIN_VALUE, Integer.MAX_VALUE, 0, -30_000_000, 30_000_000};
		for (int corner : corners) {
			set.place(corner, corner, corner, false, TetherRules.DEFAULT, TestSets.CLEAR);
		}
		assertEquals(corners.length, set.poleCount());
		assertSame(set.snapshot(), TetherNbt.decode(TetherNbt.encode(set.snapshot())));
	}

	@Test
	void aRestoredSetBehavesLikeTheOriginal() throws IOException {
		TetherSet original = TestSets.world(2000, 12);
		TetherSet restored = new TetherSet(TetherNbt.decode(TetherNbt.encode(original.snapshot())));
		restored.recomputeDistances();
		for (int id = 0; id < 2000; id++) {
			assertEquals(original.distance(id), restored.distance(id));
		}
		assertEquals(original.place(0, 0, 0, false, TetherRules.DEFAULT, TestSets.CLEAR),
				restored.place(0, 0, 0, false, TetherRules.DEFAULT, TestSets.CLEAR));
	}

	@Test
	void rejectsWhatIsNotAValidSet() {
		assertThrows(IOException.class, () -> TetherNbt.decode(new CompoundTag()));
		assertInvalid(tag -> tag.putInt("format", 3));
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

	private static void assertInvalid(Consumer<CompoundTag> damage) {
		CompoundTag tag = TetherNbt.encode(sample(50));
		damage.accept(tag);
		assertThrows(IOException.class, () -> TetherNbt.decode(tag));
	}
}
