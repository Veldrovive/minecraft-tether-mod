package com.aidandevelops.tethercrumbs.network;

import java.io.IOException;
import java.util.UUID;

import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.TetherCrumbs;
import com.aidandevelops.tethercrumbs.config.ServerRules;
import com.aidandevelops.tethercrumbs.core.LinkChanges;
import com.aidandevelops.tethercrumbs.core.Marks;
import com.aidandevelops.tethercrumbs.core.PoleKinds;
import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.TetherSnapshot;
import com.aidandevelops.tethercrumbs.io.TetherNbt;

/**
 * What a server and a client with the mod tell each other. The client asks, the server decides and tells everyone in
 * the dimension, in the order in which things happened there.
 *
 * <p>{@link Hello} keeps its name and its beginning for ever, so that two versions of the mod can at least tell that
 * they do not understand each other. The names of all others contain {@link #VERSION}: a change to any of them needs
 * the next number, and then nobody is sent anything they would misread.
 *
 * <p>In the world of a single player they are written and read as well, as on any server.
 */
public final class TetherPayloads {
	public static final int VERSION = 3;
	/**
	 * How many bytes a dimension's tethers may take: about 3 million poles. Whatever does not fit in one packet of the
	 * game, 1 MiB to a client, Fabric's networking takes apart and puts together again.
	 */
	private static final int MAX_SET_BYTES = 64 << 20;
	/** How many poles a player may add at once from their own file. */
	public static final int MAX_UPLOADED_POLES = 5000;
	/** Enough for that many poles, even with several times the links that the rule gives them. */
	static final int MAX_UPLOAD_BYTES = 512 << 10;
	/** For a new pole. Several times what the rule gives one, and little enough to make room for. */
	private static final int MAX_LINKS = 255;
	/** Two for each link: far more than change with one pole anywhere but among thousands within reach of each other. */
	private static final int MAX_CHANGED_IDS = 4096;

	private TetherPayloads() {
	}

	/** Must run on both sides before anyone connects. */
	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Hello.TYPE, CustomPacketPayload.codec(Hello::write, Hello::read));
		PayloadTypeRegistry.clientboundPlay().registerLarge(WholeSet.TYPE,
				CustomPacketPayload.codec(WholeSet::write, WholeSet::read), MAX_SET_BYTES);
		PayloadTypeRegistry.clientboundPlay().register(PolePlaced.TYPE,
				CustomPacketPayload.codec(PolePlaced::write, PolePlaced::read));
		PayloadTypeRegistry.clientboundPlay().register(PoleRemoved.TYPE,
				CustomPacketPayload.codec(PoleRemoved::write, PoleRemoved::read));
		PayloadTypeRegistry.clientboundPlay().register(AnchorSwitched.TYPE,
				CustomPacketPayload.codec(AnchorSwitched::write, AnchorSwitched::read));
		PayloadTypeRegistry.clientboundPlay().register(PoleMarked.TYPE,
				CustomPacketPayload.codec(PoleMarked::write, PoleMarked::read));
		PayloadTypeRegistry.clientboundPlay().register(Refused.TYPE,
				CustomPacketPayload.codec(Refused::write, Refused::read));
		PayloadTypeRegistry.clientboundPlay().register(UploadWanted.TYPE,
				CustomPacketPayload.codec((payload, out) -> { }, in -> new UploadWanted()));

		PayloadTypeRegistry.serverboundPlay().register(Place.TYPE, CustomPacketPayload.codec(Place::write, Place::read));
		PayloadTypeRegistry.serverboundPlay().register(PlaceAt.TYPE,
				CustomPacketPayload.codec(PlaceAt::write, PlaceAt::read));
		PayloadTypeRegistry.serverboundPlay().register(Remove.TYPE,
				CustomPacketPayload.codec(Remove::write, Remove::read));
		PayloadTypeRegistry.serverboundPlay().register(SwitchAnchor.TYPE,
				CustomPacketPayload.codec(SwitchAnchor::write, SwitchAnchor::read));
		PayloadTypeRegistry.serverboundPlay().register(Mark.TYPE, CustomPacketPayload.codec(Mark::write, Mark::read));
		PayloadTypeRegistry.serverboundPlay().registerLarge(Upload.TYPE,
				CustomPacketPayload.codec(Upload::write, Upload::read), MAX_UPLOAD_BYTES);
	}

	private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> versioned(String name) {
		return typeOf("v" + VERSION + "/" + name);
	}

	private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String path) {
		return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(TetherCrumbs.MOD_ID, path));
	}

	// Server to client

	/**
	 * The first thing a client hears, and again when the rules change.
	 *
	 * @param rules null if the version is not {@link #VERSION}: what follows it is then not known
	 */
	public record Hello(int version, @Nullable ServerRules rules) implements CustomPacketPayload {
		public static final Type<Hello> TYPE = typeOf("hello");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(version);
			out.writeVarInt(rules.linkDistance());
			out.writeBoolean(rules.polesCastLight());
			out.writeVarInt(rules.tethersPerPlayer());
			writeEnum(out, rules.whoMayRemove());
			out.writeBoolean(rules.freePlacing());
		}

		static Hello read(FriendlyByteBuf in) {
			int version = in.readVarInt();
			if (version != VERSION) {
				in.skipBytes(in.readableBytes());
				return new Hello(version, null);
			}
			return new Hello(version, ServerRules.told(in.readVarInt(), in.readBoolean(), in.readVarInt(),
					readEnum(in, ServerRules.RemovePermission.values()), in.readBoolean()));
		}

		@Override
		public Type<Hello> type() {
			return TYPE;
		}
	}

	/** All tethers of the dimension the player is in. Changes that follow are changes to these. */
	public record WholeSet(TetherSnapshot tethers) implements CustomPacketPayload {
		public static final Type<WholeSet> TYPE = versioned("set");

		void write(FriendlyByteBuf out) {
			out.writeNbt(TetherNbt.encode(tethers));
		}

		static WholeSet read(FriendlyByteBuf in) {
			try {
				return new WholeSet(TetherNbt.decode(readCompound(in)));
			} catch (IOException e) {
				throw new DecoderException(e);
			}
		}

		@Override
		public Type<WholeSet> type() {
			return TYPE;
		}
	}

	/**
	 * The pole has no mark yet.
	 *
	 * @param kind     one of the {@link PoleKinds}
	 * @param linkedTo ids of poles that stand
	 * @param others   links between those, changed by it: in the same payload, so that nobody ever has only half of the change
	 */
	public record PolePlaced(int id, PolePosition position, int kind, boolean anchor, @Nullable UUID owner,
			IntList linkedTo, LinkChanges others) implements CustomPacketPayload {
		public static final Type<PolePlaced> TYPE = versioned("pole_placed");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(id);
			writePosition(out, position);
			out.writeByte(kind);
			out.writeBoolean(anchor);
			out.writeNullable(owner, (buffer, player) -> buffer.writeUUID(player));
			out.writeVarIntArray(linkedTo.toIntArray());
			writeChanges(out, others);
		}

		static PolePlaced read(FriendlyByteBuf in) {
			return new PolePlaced(in.readVarInt(), readPosition(in), readKind(in), in.readBoolean(),
					in.readNullable(buffer -> buffer.readUUID()), IntArrayList.wrap(in.readVarIntArray(MAX_LINKS)),
					readChanges(in));
		}

		@Override
		public Type<PolePlaced> type() {
			return TYPE;
		}
	}

	/** @param others links between poles that stay, changed by it */
	public record PoleRemoved(int id, LinkChanges others) implements CustomPacketPayload {
		public static final Type<PoleRemoved> TYPE = versioned("pole_removed");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(id);
			writeChanges(out, others);
		}

		static PoleRemoved read(FriendlyByteBuf in) {
			return new PoleRemoved(in.readVarInt(), readChanges(in));
		}

		@Override
		public Type<PoleRemoved> type() {
			return TYPE;
		}
	}

	/** @param anchor what the pole is now */
	public record AnchorSwitched(int id, boolean anchor) implements CustomPacketPayload {
		public static final Type<AnchorSwitched> TYPE = versioned("anchor_switched");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(id);
			out.writeBoolean(anchor);
		}

		static AnchorSwitched read(FriendlyByteBuf in) {
			return new AnchorSwitched(in.readVarInt(), in.readBoolean());
		}

		@Override
		public Type<AnchorSwitched> type() {
			return TYPE;
		}
	}

	/** @param mark what the pole has now, one of the {@link Marks} */
	public record PoleMarked(int id, int mark) implements CustomPacketPayload {
		public static final Type<PoleMarked> TYPE = versioned("pole_marked");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(id);
			out.writeByte(mark);
		}

		static PoleMarked read(FriendlyByteBuf in) {
			return new PoleMarked(in.readVarInt(), readMark(in));
		}

		@Override
		public Type<PoleMarked> type() {
			return TYPE;
		}
	}

	/** Only to the player who asked. */
	public record Refused(Refusal reason) implements CustomPacketPayload {
		public static final Type<Refused> TYPE = versioned("refused");

		void write(FriendlyByteBuf out) {
			writeEnum(out, reason);
		}

		static Refused read(FriendlyByteBuf in) {
			return new Refused(readEnum(in, Refusal.values()));
		}

		@Override
		public Type<Refused> type() {
			return TYPE;
		}
	}

	/** The player gave the command to upload, which only the server sees: now the client is to send its {@link Upload}. */
	public record UploadWanted() implements CustomPacketPayload {
		public static final Type<UploadWanted> TYPE = versioned("upload_wanted");

		@Override
		public Type<UploadWanted> type() {
			return TYPE;
		}
	}

	// Client to server

	/** A pole where the player stands. Where that is, the server knows itself. */
	public record Place(boolean anchor) implements CustomPacketPayload {
		public static final Type<Place> TYPE = versioned("place");

		void write(FriendlyByteBuf out) {
			out.writeBoolean(anchor);
		}

		static Place read(FriendlyByteBuf in) {
			return new Place(in.readBoolean());
		}

		@Override
		public Type<Place> type() {
			return TYPE;
		}
	}

	/** A pole on a surface the player looks at. The server checks that it is there and within reach. */
	public record PlaceAt(PolePosition position, boolean anchor) implements CustomPacketPayload {
		public static final Type<PlaceAt> TYPE = versioned("place_at");

		void write(FriendlyByteBuf out) {
			writePosition(out, position);
			out.writeBoolean(anchor);
		}

		static PlaceAt read(FriendlyByteBuf in) {
			return new PlaceAt(readPosition(in), in.readBoolean());
		}

		@Override
		public Type<PlaceAt> type() {
			return TYPE;
		}
	}

	public record Remove(int id) implements CustomPacketPayload {
		public static final Type<Remove> TYPE = versioned("remove");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(id);
		}

		static Remove read(FriendlyByteBuf in) {
			return new Remove(in.readVarInt());
		}

		@Override
		public Type<Remove> type() {
			return TYPE;
		}
	}

	/** Makes an anchor of a tether and a tether of an anchor. */
	public record SwitchAnchor(int id) implements CustomPacketPayload {
		public static final Type<SwitchAnchor> TYPE = versioned("switch_anchor");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(id);
		}

		static SwitchAnchor read(FriendlyByteBuf in) {
			return new SwitchAnchor(in.readVarInt());
		}

		@Override
		public Type<SwitchAnchor> type() {
			return TYPE;
		}
	}

	/** @param mark what the pole is to have, one of the {@link Marks} */
	public record Mark(int id, int mark) implements CustomPacketPayload {
		public static final Type<Mark> TYPE = versioned("mark");

		void write(FriendlyByteBuf out) {
			out.writeVarInt(id);
			out.writeByte(mark);
		}

		static Mark read(FriendlyByteBuf in) {
			return new Mark(in.readVarInt(), readMark(in));
		}

		@Override
		public Type<Mark> type() {
			return TYPE;
		}
	}

	/**
	 * The tethers this player has in a file of their own for this dimension.
	 *
	 * @param tethers in the format of {@link TetherNbt}, not yet checked: that is for whoever handles it to do, who can
	 *                answer
	 */
	public record Upload(CompoundTag tethers) implements CustomPacketPayload {
		public static final Type<Upload> TYPE = versioned("upload");

		void write(FriendlyByteBuf out) {
			out.writeNbt(tethers);
		}

		static Upload read(FriendlyByteBuf in) {
			return new Upload(readCompound(in));
		}

		@Override
		public Type<Upload> type() {
			return TYPE;
		}
	}

	private static void writePosition(FriendlyByteBuf out, PolePosition position) {
		out.writeInt(position.blockX());
		out.writeInt(position.ySixteenths());
		out.writeInt(position.blockZ());
		out.writeByte(position.packedMount());
	}

	private static PolePosition readPosition(FriendlyByteBuf in) {
		try {
			return PolePosition.of(in.readInt(), in.readInt(), in.readInt(), in.readByte());
		} catch (IllegalArgumentException e) {
			throw new DecoderException(e);
		}
	}

	/** Whether a pole's coming or going can be told with these other changes, or only by sending the whole set. */
	public static boolean canTell(LinkChanges others) {
		return Math.max(others.removed().size(), others.added().size()) <= MAX_CHANGED_IDS;
	}

	private static void writeChanges(FriendlyByteBuf out, LinkChanges changes) {
		out.writeVarIntArray(changes.removed().toIntArray());
		out.writeVarIntArray(changes.added().toIntArray());
	}

	private static LinkChanges readChanges(FriendlyByteBuf in) {
		try {
			return new LinkChanges(IntArrayList.wrap(in.readVarIntArray(MAX_CHANGED_IDS)),
					IntArrayList.wrap(in.readVarIntArray(MAX_CHANGED_IDS)));
		} catch (IllegalArgumentException e) {
			throw new DecoderException(e);
		}
	}

	private static void writeEnum(FriendlyByteBuf out, Enum<?> value) {
		out.writeVarInt(value.ordinal());
	}

	private static <E extends Enum<E>> E readEnum(FriendlyByteBuf in, E[] values) {
		int ordinal = in.readVarInt();
		if (ordinal < 0 || ordinal >= values.length) {
			throw new DecoderException("Not one of " + values.length + " values: " + ordinal);
		}
		return values[ordinal];
	}

	private static int readKind(FriendlyByteBuf in) {
		int kind = in.readByte();
		if (!PoleKinds.isKind(kind)) {
			throw new DecoderException("Not a kind of pole: " + kind);
		}
		return kind;
	}

	private static int readMark(FriendlyByteBuf in) {
		int mark = in.readByte();
		if (!Marks.isMark(mark)) {
			throw new DecoderException("Not a mark: " + mark);
		}
		return mark;
	}

	private static CompoundTag readCompound(FriendlyByteBuf in) {
		if (in.readNbt(NbtAccounter.uncompressedQuota()) instanceof CompoundTag tag) {
			return tag;
		}
		throw new DecoderException("Not a compound tag");
	}
}
