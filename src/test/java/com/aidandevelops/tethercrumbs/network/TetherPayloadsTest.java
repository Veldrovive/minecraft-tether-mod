package com.aidandevelops.tethercrumbs.network;

import static com.aidandevelops.tethercrumbs.core.TestSets.ALEX;
import static com.aidandevelops.tethercrumbs.core.TestSets.CLEAR;
import static com.aidandevelops.tethercrumbs.core.TestSets.STEVE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Function;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.config.ServerRules.RemovePermission;
import com.aidandevelops.tethercrumbs.core.LinkChanges;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.Mount;
import com.aidandevelops.tethercrumbs.core.Placement;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.SightTest;
import com.aidandevelops.tethercrumbs.core.TestSets;
import com.aidandevelops.tethercrumbs.core.TetherRules;
import com.aidandevelops.tethercrumbs.core.TetherSet;
import com.aidandevelops.tethercrumbs.io.TetherNbt;
import com.aidandevelops.tethercrumbs.io.TetherNbtTest;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.AnchorSwitched;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.Hello;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.Place;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.PlaceAt;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.PolePlaced;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.PoleRemoved;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.Refused;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.Mark;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.PoleMarked;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.Remove;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.SwitchAnchor;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.Upload;
import com.aidandevelops.tethercrumbs.network.TetherPayloads.WholeSet;

/** Written and read, which the game does not do with these in the world of a single player. */
class TetherPayloadsTest {
	private static <T> T sent(T payload, BiConsumer<T, FriendlyByteBuf> write, Function<FriendlyByteBuf, T> read) {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		write.accept(payload, buffer);
		T received = read.apply(buffer);
		assertEquals(0, buffer.readableBytes(), "bytes left over make the game disconnect");
		return received;
	}

	private static <T> void assertArrives(T payload, BiConsumer<T, FriendlyByteBuf> write,
			Function<FriendlyByteBuf, T> read) {
		assertEquals(payload, sent(payload, write, read));
	}

	@Test
	void smallOnesArriveAsTheyWere() {
		assertArrives(new Hello(TetherPayloads.VERSION, new ServerRules(48, false, 1_000_000,
				RemovePermission.PLACER_AND_OPERATORS, false)), Hello::write, Hello::read);
		assertArrives(new Hello(TetherPayloads.VERSION, new ServerRules(16, true, 0, RemovePermission.ANYONE, true)),
				Hello::write, Hello::read);
		assertArrives(new PolePlaced(0, PolePosition.onFloor(0, 0, 0), PoleKinds.TORCH_TETHER, true, null, IntList.of(), LinkChanges.NONE), PolePlaced::write,
				PolePlaced::read);
		assertArrives(new PolePlaced(Integer.MAX_VALUE - 1, PolePosition.onFloor(-29_999_999, -1024, 29_999_999),
				PoleKinds.DRAWN, false, ALEX, IntList.of(5, 0, Integer.MAX_VALUE - 2),
				new LinkChanges(IntList.of(0, 5, 5, 9), IntList.of(0, Integer.MAX_VALUE - 2))), PolePlaced::write, PolePlaced::read);
		assertArrives(new PoleRemoved(300, new LinkChanges(IntList.of(), IntList.of(299, 301))), PoleRemoved::write, PoleRemoved::read);
		assertArrives(new AnchorSwitched(7, true), AnchorSwitched::write, AnchorSwitched::read);
		for (int mark = Marks.NONE; mark <= Marks.COLORS; mark++) {
			assertArrives(new PoleMarked(300, mark), PoleMarked::write, PoleMarked::read);
			assertArrives(new Mark(-1, mark), Mark::write, Mark::read);
		}
		assertArrives(new Place(true), Place::write, Place::read);
		assertArrives(new Remove(-1), Remove::write, Remove::read);
		assertArrives(new SwitchAnchor(9), SwitchAnchor::write, SwitchAnchor::read);
		for (Refusal reason : Refusal.values()) {
			assertArrives(new Refused(reason), Refused::write, Refused::read);
		}
	}

	/** Every mount with every inset it can have, on both sides of the origin and at the edges of the world. */
	@Test
	void positionsArriveWhateverTheMount() {
		int count = 0;
		for (int packed = 0; packed <= Byte.MAX_VALUE; packed++) {
			byte mount = (byte) packed;
			PolePosition[] positions;
			try {
				positions = new PolePosition[] {PolePosition.of(0, 0, 0, mount), PolePosition.of(-1, -1, -1, mount),
						PolePosition.of(-29_999_984, -64 * 16 + 15, 29_999_983, mount),
						PolePosition.of(Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, mount)};
			} catch (IllegalArgumentException e) {
				continue;
			}
			for (PolePosition position : positions) {
				assertArrives(new PlaceAt(position, false), PlaceAt::write, PlaceAt::read);
				assertArrives(new PlaceAt(position, true), PlaceAt::write, PlaceAt::read);
				assertArrives(new PolePlaced(8, position, PoleKinds.TETHER, false, STEVE, IntList.of(7, 1), LinkChanges.NONE), PolePlaced::write,
						PolePlaced::read);
				assertArrives(new PolePlaced(0, position, PoleKinds.DRAWN, true, null, IntList.of(), LinkChanges.NONE), PolePlaced::write, PolePlaced::read);
			}
			count++;
		}
		assertEquals(2 + 4 * 16, count);
	}

	@Test
	void aPositionTakesThirteenBytes() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		new PlaceAt(new PolePosition(-5, 1000, 6, Mount.EAST, 15), true).write(buffer);
		assertEquals(3 * Integer.BYTES + 1 + 1, buffer.readableBytes());
	}

	/** Such as a floor with an inset, a mount there is none of, or the highest bit. */
	@Test
	void aMountThatIsNoneIsNotTaken() {
		for (int packed : new int[] {6, 7, 8, 9, 0x7E, 0x80, 0xFF}) {
			FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
			buffer.writeInt(0).writeInt(0).writeInt(0).writeByte(packed).writeBoolean(true);
			assertThrows(DecoderException.class, () -> PlaceAt.read(buffer));
		}
	}

	@Test
	void aMarkThatIsNoneIsNotTaken() {
		for (int mark : new int[] {-1, Marks.COLORS + 1, Byte.MAX_VALUE, Byte.MIN_VALUE}) {
			FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
			buffer.writeVarInt(0).writeByte(mark);
			FriendlyByteBuf again = new FriendlyByteBuf(buffer.copy());
			assertThrows(DecoderException.class, () -> Mark.read(buffer));
			assertThrows(DecoderException.class, () -> PoleMarked.read(again));
		}
	}

	@Test
	void aKindThatIsNoneIsNotTaken() {
		for (int kind : new int[] {-1, 3, Byte.MAX_VALUE, Byte.MIN_VALUE}) {
			FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
			buffer.writeVarInt(0).writeInt(0).writeInt(0).writeInt(0).writeByte(0).writeByte(kind).writeBoolean(true);
			buffer.writeBoolean(false).writeVarIntArray(new int[0]).writeVarIntArray(new int[0]).writeVarIntArray(new int[0]);
			assertThrows(DecoderException.class, () -> PolePlaced.read(buffer));
		}
	}

	@Test
	void aReasonOrAPermissionThatIsNoneIsNotTaken() {
		for (int none : new int[] {-1, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
			assertUnknown(none, none);
		}
		assertUnknown(Refusal.values().length, RemovePermission.values().length);
	}

	private static void assertUnknown(int reason, int permission) {
		FriendlyByteBuf refused = new FriendlyByteBuf(Unpooled.buffer());
		refused.writeVarInt(reason);
		assertThrows(DecoderException.class, () -> Refused.read(refused));
		FriendlyByteBuf hello = new FriendlyByteBuf(Unpooled.buffer());
		hello.writeVarInt(TetherPayloads.VERSION).writeVarInt(16).writeBoolean(true).writeByte(0);
		hello.writeVarInt(permission);
		assertThrows(DecoderException.class, () -> Hello.read(hello));
	}

	@Test
	void aSetOfAllMountsKindsAndMarksArrives() throws IOException {
		Random random = new Random(5);
		TetherSet mixed = new TetherSet();
		for (int i = 0; i < 3000; i++) {
			mixed.place(TestSets.anyPosition(random, 120), random.nextInt(3), i % 50 == 0, i % 3 == 0 ? ALEX : null, TetherRules.DEFAULT,
					CLEAR);
		}
		for (int id = 0; id < mixed.nextId(); id++) {
			mixed.setMark(id, random.nextInt(Marks.COLORS + 1));
		}
		WholeSet set = new WholeSet(mixed.snapshot());
		TetherNbtTest.assertSame(set.tethers(), sent(set, WholeSet::write, WholeSet::read).tethers());
		Upload upload = new Upload(TetherNbt.encode(set.tethers()));
		TetherNbtTest.assertSame(set.tethers(), TetherNbt.decode(sent(upload, Upload::write, Upload::read).tethers()));
	}

	@Test
	void anotherVersionIsRecognizedWhateverFollowsIt() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeVarInt(TetherPayloads.VERSION + 1);
		buffer.writeUtf("something new");
		Hello hello = Hello.read(buffer);
		assertEquals(TetherPayloads.VERSION + 1, hello.version());
		assertNull(hello.rules());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void rulesOutOfRangeAreBroughtIntoIt() {
		int[][] toldAndTaken = {{0, 1}, {-1, 1}, {Integer.MIN_VALUE, 1}, {1, 1}, {64, 64}, {128, 128}, {129, 128},
				{Integer.MAX_VALUE, 128}, {Float.floatToRawIntBits(Float.NaN), 128}};
		for (int[] distance : toldAndTaken) {
			ServerRules taken = sent(new Hello(TetherPayloads.VERSION, new ServerRules(distance[0], true, distance[0],
					RemovePermission.ANYONE, true)), Hello::write, Hello::read).rules();
			assertEquals(distance[1], taken.linkDistance());
			assertEquals(distance[1], taken.placing().linkDistance());
			assertEquals(Math.clamp(distance[0], 0, 1_000_000), taken.tethersPerPlayer());
		}
	}

	@Test
	void setsArriveAsTheyWere() throws IOException {
		WholeSet set = new WholeSet(TetherNbtTest.sample(5000));
		TetherNbtTest.assertSame(set.tethers(), sent(set, WholeSet::write, WholeSet::read).tethers());
		Upload upload = new Upload(TetherNbt.encode(set.tethers()));
		TetherNbtTest.assertSame(set.tethers(), TetherNbt.decode(sent(upload, Upload::write, Upload::read).tethers()));
	}

	@Test
	void theLargestUploadFits() {
		TetherSet dense = new TetherSet();
		for (int i = 0; i < TetherPayloads.MAX_UPLOADED_POLES; i++) {
			dense.place(new PolePosition(i % 70 * 3 - 20_000_000, i, i / 70 * 3, Mount.EAST, i % 16), i % 2 == 0,
					TetherRules.of(48), CLEAR);
		}
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		new Upload(TetherNbt.encode(dense.snapshot())).write(buffer);
		assertTrue(buffer.readableBytes() < TetherPayloads.MAX_UPLOAD_BYTES, buffer.readableBytes() + " bytes");
	}

	/** Pairs that are none, or more of them than are told one by one. */
	@Test
	void linkChangesThatAreNoneAreNotTaken() {
		int[] tooMany = new int[4098];
		for (int i = 0; i < tooMany.length; i++) {
			tooMany[i] = i;
		}
		for (int[] pairs : new int[][] {{1}, {1, 1}, {2, 1}, {-1, 1}, {1, 2, 1, 2}, tooMany}) {
			for (boolean removed : new boolean[] {true, false}) {
				FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
				buffer.writeVarInt(300).writeVarIntArray(removed ? pairs : new int[0]);
				buffer.writeVarIntArray(removed ? new int[0] : pairs);
				assertThrows(DecoderException.class, () -> PoleRemoved.read(buffer));
			}
		}
	}

	@Test
	void damagedSetsAreNotTaken() {
		FriendlyByteBuf notASet = new FriendlyByteBuf(Unpooled.buffer());
		notASet.writeNbt(new CompoundTag());
		assertThrows(DecoderException.class, () -> WholeSet.read(notASet));
		FriendlyByteBuf nothing = new FriendlyByteBuf(Unpooled.buffer());
		nothing.writeNbt(null);
		assertThrows(DecoderException.class, () -> Upload.read(nothing));
	}

	/** What a client has after any sequence of changes is what the server has, whenever it joined. */
	@Test
	void theMirrorEqualsTheServersSet() {
		Random random = new Random(26);
		TetherSet server = new TetherSet();
		TetherSet mirror = new TetherSet();
		SightTest sight = TestSets.wallAt(3);
		for (int step = 0; step < 5000; step++) {
			if (step % 1000 == 500) {
				mirror = new TetherSet(sent(new WholeSet(server.snapshot()), WholeSet::write, WholeSet::read).tethers());
			}
			int id = random.nextInt(server.nextId() + 1);
			int action = random.nextInt(10);
			if (action < 6) {
				PolePosition position = TestSets.anyPosition(random, 100);
				if (server.place(position, action % 3, action == 0, action < 4 ? ALEX : STEVE,
						TetherRules.DEFAULT, sight) instanceof Placement.Placed placed) {
					PolePlaced told = sent(new PolePlaced(placed.id(), position, action % 3, action == 0, server.owner(placed.id()),
							placed.linkedTo(), placed.others()), PolePlaced::write, PolePlaced::read);
					mirror.add(told.id(), told.position(), told.kind(), told.anchor(), told.owner(), told.linkedTo(), told.others());
				}
			} else if (server.contains(id) && action < 9) {
				PoleRemoved told = sent(new PoleRemoved(id, server.remove(id, TetherRules.DEFAULT, sight)), PoleRemoved::write,
						PoleRemoved::read);
				mirror.remove(told.id(), told.others());
			} else if (server.contains(id)) {
				boolean anchor = !server.isAnchor(id);
				server.setAnchor(id, anchor);
				mirror.setAnchor(id, anchor);
			}
			if (step % 100 == 99) {
				TetherNbtTest.assertSame(server.snapshot(), mirror.snapshot());
			}
		}
	}
}
