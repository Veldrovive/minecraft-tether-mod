package com.aidandevelops.tethercrumbs.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.LongConsumer;

import it.unimi.dsi.fastutil.bytes.ByteArrays;
import it.unimi.dsi.fastutil.doubles.DoubleArrays;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.jspecify.annotations.Nullable;

/**
 * The tethers of one dimension: poles, the links between them, and each pole's distance along the links to its
 * nearest anchor, in blocks and in links. Built for hundreds of thousands of poles: they live in primitive arrays, not
 * objects, and changes and queries cost only what is near them.
 *
 * <p>A pole is known by an id that is never reused, and stands at a {@link PolePosition}. Links are undirected, and
 * always reported with the lower id first. A pole can have an owner, the player who placed it on a server; in a set that
 * is one player's own, poles have none.
 *
 * <p>Distances are kept current when links and anchors are added. Removing a pole, a link or an anchor can
 * raise distances far away; the old values then stay in place and {@link #distancesStale()} is true until a full
 * recomputation is applied.
 *
 * <p>Not thread-safe: use a set from one thread and hand {@link #snapshot()} to others.
 */
public final class TetherSet {
	public static final int NO_POLE = -1;
	/** The distance of a pole with no path to an anchor. */
	public static final double UNREACHABLE = Double.POSITIVE_INFINITY;

	private static final byte REMOVED = 0;
	private static final byte PLAIN = 1;
	private static final byte ANCHOR = 2;
	/** How many links a pole can have to poles with lower ids: what the file format can count. */
	public static final int MAX_LINKS_TO_LOWER = Byte.MAX_VALUE;
	/** For searches whose result is gone through with {@link #squaredLength}, which rounds in another way. */
	private static final double ROUNDING = 1e-3;
	/** Numbers that are the same as floats, the order of a {@link SlotQueue}, are not farther apart than by this factor. */
	private static final double SAME_FLOAT = 1 + 1e-6;
	/** The bases of two poles in one cell of the block grid are nearer to each other than this, in blocks. */
	private static final double ACROSS_A_CELL = 1.5;
	/** For {@link #relink}, in blocks: as far as anyone sees. */
	public static final int MAX_RELINK_RADIUS = 256;
	/** A chunk is 16 blocks wide. */
	private static final int CHUNK_BITS = 4;
	/** Below this many slots, removed ones are not worth clearing out. */
	private static final int MIN_SLOTS_TO_COMPACT = 256;

	private TetherListener listener = new TetherListener() { };
	private long version;
	private int nextId;
	private int poleCount;
	private boolean distancesStale;

	// One element per slot. Slots are given out in order and removed ones stay empty until compact(), so ids ascend
	// with slots: an id is found by binary search, and comparing slots compares ids.
	private int slotEnd;
	private int[] ids;
	private int[] x;
	private int[] y;
	private int[] z;
	/** As {@link PolePosition#packedMount}. */
	private byte[] mount;
	/** How many poles are not on a floor. */
	private int turnedPoles;
	/** One of the {@link PoleKinds}. */
	private byte[] kind;
	/** How many poles are blocks. */
	private int blockPoles;
	private byte[] state;
	/** One of the {@link Marks}. */
	private byte[] mark;
	private double[] distance;
	/** Kept with the distance, always of the same way. */
	private int[] hops;
	/** An index into {@link #owners}, or {@link TetherSnapshot#NO_OWNER}. */
	private int[] owner;
	private LinkTable links;
	private PoleGrid grid;

	/** Everyone who ever placed a pole in this set, each once: players are few, and an index is short. */
	private List<UUID> owners;

	/** Reused by every query. */
	private final SlotQueue near = new SlotQueue();
	private final LinkRule.Scratch linkScratch = new LinkRule.Scratch();

	/** Called with the ids of a link's two poles. */
	@FunctionalInterface
	public interface LinkConsumer {
		void accept(int lowerId, int higherId);
	}

	public TetherSet() {
		this(TetherSnapshot.EMPTY);
	}

	/**
	 * Restores a set. Its distances are not known yet: apply {@link PathDistances#compute} of the same snapshot, or
	 * call {@link #recomputeDistances()}.
	 */
	public TetherSet(TetherSnapshot snapshot) {
		version = snapshot.version;
		nextId = snapshot.nextId;
		load(snapshot);
		for (int slot = 0; slot < slotEnd; slot++) {
			distance[slot] = state[slot] == ANCHOR ? 0 : UNREACHABLE;
		}
		distancesStale = poleCount > 0;
	}

	/**
	 * A new set without poles, to take the place of this one. It goes on with the ids of this one, so that whoever still
	 * holds the id of a pole that is gone never means another with it.
	 */
	public TetherSet emptied() {
		return new TetherSet(TetherSnapshot.empty(nextId));
	}

	/** Fills the slots from a snapshot, all but the distances. */
	private void load(TetherSnapshot snapshot) {
		poleCount = snapshot.poleCount();
		slotEnd = poleCount;
		ids = snapshot.ids.clone();
		x = snapshot.x.clone();
		y = snapshot.y.clone();
		z = snapshot.z.clone();
		mount = snapshot.mount.clone();
		kind = snapshot.kind.clone();
		mark = snapshot.mark.clone();
		turnedPoles = 0;
		blockPoles = 0;
		state = new byte[slotEnd];
		distance = new double[slotEnd];
		hops = new int[slotEnd];
		owner = snapshot.owner.clone();
		owners = new ArrayList<>(snapshot.owners);
		links = snapshot.linkTable();
		grid = new PoleGrid();
		for (int slot = 0; slot < slotEnd; slot++) {
			state[slot] = snapshot.anchor[slot] ? ANCHOR : PLAIN;
			countSpecial(slot, 1);
			grid.add(slot, cellOfSlot(slot));
		}
	}

	private void countSpecial(int slot, int change) {
		if (mount[slot] != 0) {
			turnedPoles += change;
		}
		if (PoleKinds.isBlock(kind[slot])) {
			blockPoles += change;
		}
	}

	public void setListener(TetherListener listener) {
		this.listener = listener;
	}

	/** Goes up with every change to poles, links, anchors or marks, but not when distances are recomputed. */
	public long version() {
		return version;
	}

	public int poleCount() {
		return poleCount;
	}

	public int linkCount() {
		return links.linkCount();
	}

	// Changes

	/** As the other {@code place}, for a pole that is only drawn and has no owner. */
	public Placement place(PolePosition position, boolean anchor, TetherRules rules, SightTest sight) {
		return place(position, PoleKinds.DRAWN, anchor, null, rules, sight);
	}

	/**
	 * Adds a pole, unless one stands too close, with its links, and removes those it takes over, as {@link LinkRule}
	 * says. It is linked at least to the nearest pole in sight. Links that go away on a shortest path to an anchor leave
	 * distances stale, as {@link #remove} does.
	 *
	 * @param kind one of the {@link PoleKinds}
	 */
	public Placement place(PolePosition position, int kind, boolean anchor, @Nullable UUID placedBy, TetherRules rules,
			SightTest sight) {
		int inTheWay = poleInTheWay(position, rules);
		return inTheWay == NO_POLE ? placeAnyway(position, kind, anchor, placedBy, rules, sight)
				: new Placement.TooClose(inTheWay);
	}

	/**
	 * The same whatever stands near, for a pole that is there already as a block. Those that {@link #poleGivingWay} names must
	 * be gone.
	 */
	public Placement.Placed placeAnyway(PolePosition position, int kind, boolean anchor, @Nullable UUID placedBy,
			TetherRules rules, SightTest sight) {
		int id = nextId;
		int slot = addPole(id, position, kind, anchor, ownerIndex(placedBy));
		LinkRule rule = new LinkRule(this, links, rules.linkDistance(), sight, linkScratch);
		rule.poleAdded(slot);
		IntArrayList linkedTo = new IntArrayList();
		for (int i = 0; i < rule.added.size(); i += 2) {
			linkedTo.add(ids[rule.added.getInt(i)]);
		}
		LinkChanges others = changes(idsOf(rule.removed), new IntArrayList());
		change(slot, rule.removed, rule.added);
		return new Placement.Placed(id, linkedTo, others);
	}

	/**
	 * The nearest pole because of which none can be placed at a position, or {@link #NO_POLE}: it stands nearer than the
	 * minimum spacing or in the same cell of the block grid.
	 */
	public int poleInTheWay(PolePosition position, TetherRules rules) {
		return poleInTheWay(position, rules, false);
	}

	/**
	 * The nearest pole that cannot stand beside a block at a position, or {@link #NO_POLE}: any in the same cell of the block
	 * grid, where the block now is, and one that is only drawn also if it stands nearer than the minimum spacing.
	 */
	public int poleGivingWay(PolePosition position, TetherRules rules) {
		return poleInTheWay(position, rules, true);
	}

	/** @param besideBlocks whether poles that are blocks may stand nearer than the minimum spacing */
	private int poleInTheWay(PolePosition position, TetherRules rules, boolean besideBlocks) {
		double px = position.baseX();
		double py = position.baseY();
		double pz = position.baseZ();
		findNear(px, py, pz, Math.max(rules.minSpacing(), ACROSS_A_CELL));
		while (!near.isEmpty()) {
			int slot = SlotQueue.slot(near.pop());
			boolean spaced = !besideBlocks || !PoleKinds.isBlock(kind[slot]);
			if (spaced && distanceSquared(px, py, pz, slot, PolePoints.BASES) < rules.minSpacing() * rules.minSpacing()
					|| positionOfSlot(slot).isInCell(position.cellX(), position.cellY(), position.cellZ())) {
				return ids[slot];
			}
		}
		return NO_POLE;
	}

	// What LinkRule asks for

	/**
	 * Fills a list with the poles whose head is within a radius of that of a pole, nearest first and of those equally far
	 * away in the order of positions, without that pole and those where nothing is known about the blocks.
	 */
	void findKnownPolesAround(int slot, double radius, SightTest sight, IntArrayList found) {
		findHeadsNear(positionOfSlot(slot), radius);
		found.clear();
		while (!near.isEmpty()) {
			int other = SlotQueue.slot(near.pop());
			if (other != slot && isWithin(slot, other, radius) && isKnown(other, sight)) {
				// The queue goes by a float and then by the slot, so a few may have to change places.
				double length = squaredLength(slot, other);
				int place = found.size();
				while (place > 0 && isBefore(length, other, squaredLength(slot, found.getInt(place - 1)), found.getInt(place - 1))) {
					place--;
				}
				found.add(place, other);
			}
		}
	}

	/** Whether of two poles, whose squared distances from a third are given, the first is nearer or its position comes first. */
	boolean isBefore(double length, int slot, double otherLength, int other) {
		return length < otherLength || length == otherLength && comparePositions(slot, other) < 0;
	}

	int comparePositions(int slot, int other) {
		return PolePosition.compare(x[slot], y[slot], z[slot], mount[slot], x[other], y[other], z[other], mount[other]);
	}

	double squaredLength(int slot, int other) {
		return PathDistances.squaredLength(x, y, z, mount, slot, other);
	}

	boolean isWithin(int slot, int other, double linkDistance) {
		return squaredLength(slot, other) <= linkDistance * linkDistance;
	}

	boolean isInSight(int slot, int other, SightTest sight) {
		return isInSight(comparePositions(slot, other), headX(slot), headY(slot), headZ(slot), headX(other), headY(other),
				headZ(other), sight);
	}

	/**
	 * Asks in the same direction whichever comes first here: along the edges of blocks the answers can differ.
	 *
	 * @param order how the positions of the two compare
	 */
	private static boolean isInSight(int order, double ax, double ay, double az, double bx, double by, double bz,
			SightTest sight) {
		return order < 0 ? sight.clear(ax, ay, az, bx, by, bz) : sight.clear(bx, by, bz, ax, ay, az);
	}

	private double headX(int slot) {
		return x[slot] + PolePoints.HEADS.x[mount[slot]];
	}

	private double headY(int slot) {
		return y[slot] / 16.0 + PolePoints.HEADS.y[mount[slot]] + PolePosition.HEAD_HEIGHT;
	}

	private double headZ(int slot) {
		return z[slot] + PolePoints.HEADS.z[mount[slot]];
	}

	boolean isKnown(int slot, SightTest sight) {
		return sight.isKnown(headX(slot), headZ(slot));
	}

	private IntArrayList idsOf(IntArrayList slots) {
		IntArrayList found = new IntArrayList(slots.size());
		for (int i = 0; i < slots.size(); i++) {
			found.add(ids[slots.getInt(i)]);
		}
		return found;
	}

	private static LinkChanges changes(IntArrayList removed, IntArrayList added) {
		return removed.isEmpty() && added.isEmpty() ? LinkChanges.NONE : new LinkChanges(removed, added);
	}

	/** The id the next pole placed will get, and the lowest that {@link #add} takes. */
	public int nextId() {
		return nextId;
	}

	/** As the other {@code add}, for a pole that is only drawn and changes no links but its own. */
	public void add(int id, PolePosition position, boolean anchor, @Nullable UUID placedBy, IntList linkedTo) {
		add(id, position, PoleKinds.DRAWN, anchor, placedBy, linkedTo, LinkChanges.NONE);
	}

	/**
	 * Adds a pole as someone else decided it, such as a server: none of the rules is looked at.
	 *
	 * @param id       not lower than {@link #nextId()}
	 * @param kind     one of the {@link PoleKinds}
	 * @param linkedTo ids of poles that stand, each once
	 * @param others   what changes between poles that stand
	 * @throws IllegalArgumentException, with nothing changed, if the id is too low, a link leads nowhere, or one of the others
	 *                                   to be removed is not there or one to be added is
	 */
	public void add(int id, PolePosition position, int kind, boolean anchor, @Nullable UUID placedBy, IntList linkedTo,
			LinkChanges others) {
		if (id < nextId) {
			throw new IllegalArgumentException("The id " + id + " may have been used before");
		}
		if (new IntOpenHashSet(linkedTo).size() != linkedTo.size()) {
			throw new IllegalArgumentException("A link is repeated");
		}
		IntArrayList added = new IntArrayList();
		for (int i = 0; i < linkedTo.size(); i++) {
			added.add(slotOf(linkedTo.getInt(i)));
			added.add(slotEnd);
		}
		IntArrayList removed = slotsOfLinks(others.removed(), true, NO_POLE);
		added.addAll(slotsOfLinks(others.added(), false, NO_POLE));
		change(addPole(id, position, kind, anchor, ownerIndex(placedBy)), removed, added);
	}

	/**
	 * @param linked whether these pairs of poles must be linked, or must not be
	 * @param gone   a slot that must not be among them
	 */
	private IntArrayList slotsOfLinks(IntList pairs, boolean linked, int gone) {
		IntArrayList slots = new IntArrayList(pairs.size());
		for (int i = 0; i < pairs.size(); i += 2) {
			int lower = slotOf(pairs.getInt(i));
			int higher = slotOf(pairs.getInt(i + 1));
			if (lower == gone || higher == gone || links.areLinked(lower, higher) != linked) {
				throw new IllegalArgumentException("The link from " + pairs.getInt(i) + " to " + pairs.getInt(i + 1)
						+ " cannot be " + (linked ? "removed" : "added"));
			}
			slots.add(lower);
			slots.add(higher);
		}
		return slots;
	}

	/**
	 * Carries out a change of links, and tells of it and of a pole that was added with it.
	 *
	 * @param newSlot the pole that was added, or {@link #NO_POLE}
	 * @param removed pairs of slots
	 * @param added   the same, the lower one first
	 */
	private void change(int newSlot, IntArrayList removed, IntArrayList added) {
		for (int i = 0; i < removed.size(); i += 2) {
			int a = removed.getInt(i);
			int b = removed.getInt(i + 1);
			listener.linkRemoved(ids[a], ids[b]);
			if (isOnShortestPath(a, b) || isOnShortestPath(b, a)) {
				distancesStale = true;
			}
			links.unlink(a, b);
		}
		SlotQueue queue = new SlotQueue();
		for (int i = 0; i < added.size(); i += 2) {
			links.link(added.getInt(i), added.getInt(i + 1));
		}
		for (int i = 0; i < added.size(); i++) {
			int slot = added.getInt(i);
			if (distance[slot] != UNREACHABLE) {
				queue.push(distance[slot], slot);
			}
		}
		IntOpenHashSet lowered = new IntOpenHashSet();
		lowerFrom(queue, lowered);
		version++;

		if (newSlot != NO_POLE) {
			lowered.remove(ids[newSlot]);
			listener.poleAdded(ids[newSlot]);
		}
		for (int i = 0; i < added.size(); i += 2) {
			listener.linkAdded(ids[added.getInt(i)], ids[added.getInt(i + 1)]);
		}
		reportDistances(lowered);
	}

	/** Whether a pole's distance is that by way of a neighbour. Exact, because it is stored as the very sum. */
	private boolean isOnShortestPath(int neighbour, int slot) {
		return distance[neighbour] != UNREACHABLE && distance[slot] == distance[neighbour] + lengthOfSlots(neighbour, slot);
	}

	private int ownerIndex(@Nullable UUID player) {
		if (player == null) {
			return TetherSnapshot.NO_OWNER;
		}
		int known = owners.indexOf(player);
		if (known >= 0) {
			return known;
		}
		owners.add(player);
		return owners.size() - 1;
	}

	private int addPole(int id, PolePosition position, int newKind, boolean anchor, int ownerIndex) {
		if (!PoleKinds.isKind(newKind)) {
			throw new IllegalArgumentException("Not a kind of pole: " + newKind);
		}
		int slot = slotEnd++;
		ids = IntArrays.grow(ids, slotEnd, slot);
		x = IntArrays.grow(x, slotEnd, slot);
		y = IntArrays.grow(y, slotEnd, slot);
		z = IntArrays.grow(z, slotEnd, slot);
		mount = ByteArrays.grow(mount, slotEnd, slot);
		kind = ByteArrays.grow(kind, slotEnd, slot);
		state = ByteArrays.grow(state, slotEnd, slot);
		mark = ByteArrays.grow(mark, slotEnd, slot);
		distance = DoubleArrays.grow(distance, slotEnd, slot);
		hops = IntArrays.grow(hops, slotEnd, slot);
		owner = IntArrays.grow(owner, slotEnd, slot);
		ids[slot] = id;
		nextId = id + 1;
		x[slot] = position.blockX();
		y[slot] = position.ySixteenths();
		z[slot] = position.blockZ();
		mount[slot] = position.packedMount();
		kind[slot] = (byte) newKind;
		countSpecial(slot, 1);
		state[slot] = anchor ? ANCHOR : PLAIN;
		mark[slot] = Marks.NONE;
		distance[slot] = anchor ? 0 : UNREACHABLE;
		hops[slot] = 0;
		owner[slot] = ownerIndex;
		links.addPole(slot);
		grid.add(slot, cellOfSlot(slot));
		poleCount++;
		return slot;
	}

	/**
	 * Removes a pole and its links, and nothing else. Distances become stale only if a neighbour's shortest path went
	 * through it, so taking away the end of a trail leaves them current.
	 *
	 * @return false if there is no such pole
	 */
	public boolean remove(int id) {
		return remove(id, LinkChanges.NONE);
	}

	/**
	 * Removes a pole as someone else decided it, such as a server.
	 *
	 * @param others what changes between poles that stay
	 * @return false, with nothing changed, if there is no such pole
	 * @throws IllegalArgumentException, with nothing changed, if one of the others to be removed is not there, one to be added is,
	 *                                   or one ends at the pole that goes
	 */
	public boolean remove(int id, LinkChanges others) {
		int slot = findSlot(id);
		if (slot == NO_POLE) {
			return false;
		}
		IntArrayList removed = slotsOfLinks(others.removed(), true, slot);
		IntArrayList added = slotsOfLinks(others.added(), false, slot);
		takeAway(slot);
		change(NO_POLE, removed, added);
		compactIfEmpty();
		return true;
	}

	/**
	 * Removes a pole and its links, and links those around it that it was between, as {@link LinkRule} says.
	 *
	 * @return the other links that changed, or null if there is no such pole
	 */
	public @Nullable LinkChanges remove(int id, TetherRules rules, SightTest sight) {
		int slot = findSlot(id);
		if (slot == NO_POLE) {
			return null;
		}
		takeAway(slot);
		LinkRule rule = new LinkRule(this, links, rules.linkDistance(), sight, linkScratch);
		rule.poleRemoved(slot);
		LinkChanges others = carryOut(rule);
		compactIfEmpty();
		return others;
	}

	private LinkChanges carryOut(LinkRule rule) {
		LinkChanges changes = changes(idsOf(rule.removed), idsOf(rule.added));
		change(NO_POLE, rule.removed, rule.added);
		return changes;
	}

	/**
	 * Decides anew about all links with an end whose base is within a radius of a point, for links that were made by other
	 * limits. Those of poles where nothing is known about the blocks stay as they are.
	 */
	public LinkChanges relink(double px, double py, double pz, double radius, TetherRules rules, SightTest sight) {
		IntArrayList poles = slotsNear(px, py, pz, radius);
		poles.removeIf((int slot) -> !isKnown(slot, sight));
		// Lists of its own, because they can become large and this is rare.
		LinkRule rule = new LinkRule(this, links, rules.linkDistance(), sight, new LinkRule.Scratch());
		rule.relink(poles);
		return carryOut(rule);
	}

	/**
	 * Removes all poles whose base is within a radius of a point, and then decides anew about the links around them, as
	 * {@link #relink} does within the link distance of that radius: what is left is linked as if the others had never stood.
	 *
	 * @return how many poles were removed
	 */
	public int clear(double px, double py, double pz, double radius, TetherRules rules, SightTest sight) {
		IntArrayList poles = slotsNear(px, py, pz, radius);
		if (poles.isEmpty()) {
			return 0;
		}
		// Links go by the heads, and the bases of poles that are not on a floor can be farther apart than those.
		double around = radius + rules.linkDistance() + (turnedPoles == 0 ? 0.0 : PolePoints.HEADS.reach);
		poles.forEach((int slot) -> takeAway(slot));
		relink(px, py, pz, around, rules, sight);
		compactIfEmpty();
		return poles.size();
	}

	/** The poles whose base is within a radius of a point, nearest first. */
	private IntArrayList slotsNear(double px, double py, double pz, double radius) {
		findNear(px, py, pz, radius);
		IntArrayList slots = new IntArrayList();
		while (!near.isEmpty()) {
			slots.add(SlotQueue.slot(near.pop()));
		}
		return slots;
	}

	/** Leaves an empty slot, where the position can still be read. */
	private void takeAway(int slot) {
		int id = ids[slot];
		for (int edge = links.first(slot); edge != LinkTable.END; edge = links.next(edge)) {
			int neighbour = links.target(edge);
			listener.linkRemoved(Math.min(id, ids[neighbour]), Math.max(id, ids[neighbour]));
			if (isOnShortestPath(slot, neighbour)) {
				distancesStale = true;
			}
		}
		listener.poleRemoved(id);

		links.removeLinksOf(slot);
		grid.remove(slot, cellOfSlot(slot));
		state[slot] = REMOVED;
		countSpecial(slot, -1);
		poleCount--;
	}

	private void compactIfEmpty() {
		if (slotEnd >= MIN_SLOTS_TO_COMPACT && poleCount < slotEnd / 2) {
			compact();
		}
	}

	/** Drops the empty slots. O(poles), but only after as many removals. */
	private void compact() {
		double[] keptDistance = new double[poleCount];
		int[] keptHops = new int[poleCount];
		int end = 0;
		for (int slot = 0; slot < slotEnd; slot++) {
			if (state[slot] != REMOVED) {
				keptDistance[end] = distance[slot];
				keptHops[end++] = hops[slot];
			}
		}
		load(snapshot());
		distance = keptDistance;
		hops = keptHops;
	}

	/**
	 * Switches a pole between plain and anchor. A new anchor lowers the distances around it at once, at a cost in
	 * proportion to the poles that change; taking an anchor away leaves distances stale.
	 *
	 * @return false if there is no such pole or it already is what was asked for
	 */
	public boolean setAnchor(int id, boolean anchor) {
		int slot = findSlot(id);
		if (slot == NO_POLE || (state[slot] == ANCHOR) == anchor) {
			return false;
		}
		state[slot] = anchor ? ANCHOR : PLAIN;
		version++;
		IntOpenHashSet changed = new IntOpenHashSet();
		if (anchor) {
			distance[slot] = 0;
			hops[slot] = 0;
			changed.add(id);
			SlotQueue queue = new SlotQueue();
			queue.push(0, slot);
			lowerFrom(queue, changed);
		} else if (links.first(slot) == LinkTable.END) {
			distance[slot] = UNREACHABLE;
			hops[slot] = 0;
			changed.add(id);
		} else {
			distancesStale = true;
		}
		listener.anchorChanged(id, anchor);
		reportDistances(changed);
		return true;
	}

	/**
	 * Marks a pole, or takes its mark away.
	 *
	 * @param newMark one of the {@link Marks}
	 * @return false if there is no such pole or it already has this mark
	 */
	public boolean setMark(int id, int newMark) {
		if (!Marks.isMark(newMark)) {
			throw new IllegalArgumentException("Not a mark: " + newMark);
		}
		int slot = findSlot(id);
		if (slot == NO_POLE || mark[slot] == newMark) {
			return false;
		}
		mark[slot] = (byte) newMark;
		version++;
		listener.markChanged(id);
		return true;
	}

	// Distances

	/** Passes the distances of the queued poles on to every pole they are a shorter way for, and collects their ids. */
	private void lowerFrom(SlotQueue queue, IntOpenHashSet loweredIds) {
		PathDistances.relax(queue, links, x, y, z, mount, distance, hops, lowered -> loweredIds.add(ids[lowered]));
	}

	private void reportDistances(IntOpenHashSet changedIds) {
		if (!changedIds.isEmpty()) {
			listener.distancesChanged(changedIds);
		}
	}

	/** Whether some distances may be too low since a removal, until a recomputation is applied. */
	public boolean distancesStale() {
		return distancesStale;
	}

	/**
	 * Takes over distances computed from a snapshot of this set.
	 *
	 * @return false, with nothing changed, if the set has changed since that snapshot
	 */
	public boolean applyDistances(PathDistances computed) {
		if (computed.version != version) {
			return false;
		}
		IntArrayList changed = new IntArrayList();
		int pole = 0;
		for (int slot = 0; slot < slotEnd; slot++) {
			if (state[slot] == REMOVED) {
				continue;
			}
			if (distance[slot] != computed.distance[pole] || hops[slot] != computed.hops[pole]) {
				distance[slot] = computed.distance[pole];
				hops[slot] = computed.hops[pole];
				changed.add(ids[slot]);
			}
			pole++;
		}
		distancesStale = false;
		if (!changed.isEmpty()) {
			listener.distancesChanged(changed);
		}
		return true;
	}

	/** Recomputes all distances on the spot, for sets small enough not to need another thread. */
	public void recomputeDistances() {
		applyDistances(PathDistances.compute(snapshot()));
	}

	// Queries

	/**
	 * What a pole placed at this position would connect to. It tests only the nearest poles, up to {@link
	 * TetherRules#sightTests}. If the result is CONNECTED, {@link #place} with the same rules and sight test makes at least
	 * one link, and the pole reported is the first of {@link Placement.Placed#linkedTo}, or as near as that if the tests
	 * did not reach it; otherwise it makes one only if the first pole in sight comes after those tested. The minimum
	 * spacing is not looked at: standing at a pole is being connected to it, though no other can be placed there.
	 */
	public ConnectionProbe probe(PolePosition position, TetherRules rules, SightTest sight) {
		findHeadsNear(position, rules.linkDistance());
		int nearest = NO_POLE;
		int seen = NO_POLE;
		double seenLength = 0;
		for (int tests = 0; tests < rules.sightTests() && !near.isEmpty(); ) {
			int candidate = SlotQueue.slot(near.pop());
			double length = squaredLength(position, candidate);
			if (seen != NO_POLE && length > seenLength * SAME_FLOAT) {
				break;
			}
			if (length > rules.linkDistance() * rules.linkDistance()
					|| seen != NO_POLE && !isBefore(length, candidate, seenLength, seen)) {
				continue;
			}
			tests++;
			if (isInSight(position, candidate, sight)) {
				seen = candidate;
				seenLength = length;
			} else if (nearest == NO_POLE) {
				nearest = candidate;
			}
		}
		if (seen != NO_POLE) {
			return probeResult(ConnectionProbe.State.CONNECTED, position, seen);
		}
		return nearest == NO_POLE ? ConnectionProbe.NONE : probeResult(ConnectionProbe.State.BLOCKED, position, nearest);
	}

	private double squaredLength(PolePosition position, int slot) {
		return PathDistances.squaredLength(position.blockX(), position.ySixteenths(), position.blockZ(), position.packedMount(),
				x[slot], y[slot], z[slot], mount[slot]);
	}

	private ConnectionProbe probeResult(ConnectionProbe.State result, PolePosition position, int slot) {
		return new ConnectionProbe(result, ids[slot], Math.sqrt(squaredLength(position, slot)));
	}

	/**
	 * The poles whose base is within a radius of a point, nearest first.
	 *
	 * @param limit the most poles to return
	 */
	public IntList nearestPoles(double px, double py, double pz, double radius, int limit) {
		findNear(px, py, pz, radius);
		if (near.isEmpty()) {
			return IntLists.EMPTY_LIST;
		}
		IntArrayList found = new IntArrayList();
		while (!near.isEmpty() && found.size() < limit) {
			found.add(ids[SlotQueue.slot(near.pop())]);
		}
		return found;
	}

	/**
	 * The pole in a cell of the block grid, or {@link #NO_POLE}. Of poles from before there was one to a cell, that nearest to
	 * the middle.
	 */
	public int poleInCell(int cellX, int cellY, int cellZ) {
		findNear(cellX + 0.5, cellY + 0.5, cellZ + 0.5, 1.0);
		while (!near.isEmpty()) {
			int slot = SlotQueue.slot(near.pop());
			if (positionOfSlot(slot).isInCell(cellX, cellY, cellZ)) {
				return ids[slot];
			}
		}
		return NO_POLE;
	}

	/**
	 * The poles that are blocks and stand in a chunk or, sideways, within so many blocks of it, at any height. Looks at the
	 * key of every {@link TetherCell}, if any pole is a block, which is little beside the loading of a chunk.
	 */
	public IntList blockPolesInChunk(int chunkX, int chunkZ, int around) {
		if (blockPoles == 0) {
			return IntLists.EMPTY_LIST;
		}
		int minX = (chunkX << CHUNK_BITS) - around;
		int minZ = (chunkZ << CHUNK_BITS) - around;
		int maxX = ((chunkX + 1) << CHUNK_BITS) - 1 + around;
		int maxZ = ((chunkZ + 1) << CHUNK_BITS) - 1 + around;
		// The block a pole is fixed to, by which it is found, can be one outside.
		long low = TetherCell.containing(minX - 1, 0, minZ - 1);
		long high = TetherCell.containing(maxX + 1, 0, maxZ + 1);
		IntArrayList found = new IntArrayList();
		grid.forEachCell(cell -> {
			if (TetherCell.x(cell) < TetherCell.x(low) || TetherCell.x(cell) > TetherCell.x(high)
					|| TetherCell.z(cell) < TetherCell.z(low) || TetherCell.z(cell) > TetherCell.z(high)) {
				return;
			}
			for (int slot = grid.first(cell); slot != PoleGrid.END; slot = grid.next(slot)) {
				if (PoleKinds.isBlock(kind[slot])) {
					PolePosition position = positionOfSlot(slot);
					if (position.cellX() >= minX && position.cellX() <= maxX && position.cellZ() >= minZ
							&& position.cellZ() <= maxZ) {
						found.add(ids[slot]);
					}
				}
			}
		});
		return found;
	}

	/** Fills {@link #near} with the poles whose base is within a radius of a point, keyed by squared distance. */
	private void findNear(double px, double py, double pz, double radius) {
		findNear(px, py, pz, radius, PolePoints.BASES);
	}

	/** The same with those whose head is within a radius of the head of a pole at this position, or a hair farther. */
	private void findHeadsNear(PolePosition position, double radius) {
		int packed = position.packedMount();
		findNear(position.blockX() + PolePoints.HEADS.x[packed], position.baseY() + PolePoints.HEADS.y[packed],
				position.blockZ() + PolePoints.HEADS.z[packed], radius + ROUNDING, PolePoints.HEADS);
	}

	/** @param points which point of the poles is meant, and the given one is measured the same way */
	private void findNear(double px, double py, double pz, double radius, PolePoints points) {
		near.clear();
		// Cells go by the bases. While all poles are on floors, those are as far apart as the points are.
		double around = radius + (turnedPoles == 0 ? 0.0 : points.reach);
		// A block of slack on the low side, because a pole's cell is that of its block's corner, not its centre.
		int minX = cellCoordinate(px - around - 1);
		int minY = cellCoordinate(py - around - 1);
		int minZ = cellCoordinate(pz - around - 1);
		int maxX = cellCoordinate(px + around);
		int maxY = cellCoordinate(py + around);
		int maxZ = cellCoordinate(pz + around);
		if ((1.0 + maxX - minX) * (1.0 + maxY - minY) * (1.0 + maxZ - minZ) > slotEnd) {
			// Looking at every pole is less work than looking at every cell.
			for (int slot = 0; slot < slotEnd; slot++) {
				if (state[slot] != REMOVED) {
					addIfNear(px, py, pz, radius, slot, points);
				}
			}
			return;
		}
		for (int cellX = minX; cellX <= maxX; cellX++) {
			for (int cellY = minY; cellY <= maxY; cellY++) {
				for (int cellZ = minZ; cellZ <= maxZ; cellZ++) {
					long cell = TetherCell.key(cellX, cellY, cellZ);
					for (int slot = grid.first(cell); slot != PoleGrid.END; slot = grid.next(slot)) {
						addIfNear(px, py, pz, radius, slot, points);
					}
				}
			}
		}
	}

	private static int cellCoordinate(double coordinate) {
		return (int) Math.floor(coordinate / TetherCell.SIZE);
	}

	private void addIfNear(double px, double py, double pz, double radius, int slot, PolePoints points) {
		double distanceSquared = distanceSquared(px, py, pz, slot, points);
		if (distanceSquared <= radius * radius) {
			near.push(distanceSquared, slot);
		}
	}

	private double distanceSquared(double px, double py, double pz, int slot, PolePoints points) {
		int packed = mount[slot];
		double dx = x[slot] + points.x[packed] - px;
		double dy = y[slot] / 16.0 + points.y[packed] - py;
		double dz = z[slot] + points.z[packed] - pz;
		return dx * dx + dy * dy + dz * dz;
	}

	private boolean isInSight(PolePosition position, int slot, SightTest sight) {
		int order = PolePosition.compare(position.blockX(), position.ySixteenths(), position.blockZ(), position.packedMount(),
				x[slot], y[slot], z[slot], mount[slot]);
		return isInSight(order, position.headX(), position.headY(), position.headZ(), headX(slot), headY(slot), headZ(slot),
				sight);
	}

	private double lengthOfSlots(int a, int b) {
		return PathDistances.length(x, y, z, mount, a, b);
	}

	// Reading

	public boolean contains(int id) {
		return findSlot(id) != NO_POLE;
	}

	public PolePosition position(int id) {
		return positionOfSlot(slotOf(id));
	}

	private PolePosition positionOfSlot(int slot) {
		return PolePosition.of(x[slot], y[slot], z[slot], mount[slot]);
	}

	public boolean isAnchor(int id) {
		return state[slotOf(id)] == ANCHOR;
	}

	/** One of the {@link PoleKinds}. */
	public int kind(int id) {
		return kind[slotOf(id)];
	}

	/** One of the {@link Marks}. */
	public int mark(int id) {
		return mark[slotOf(id)];
	}

	/** Who placed a pole, or null if that is not known. */
	public @Nullable UUID owner(int id) {
		int index = owner[slotOf(id)];
		return index == TetherSnapshot.NO_OWNER ? null : owners.get(index);
	}

	/** How many poles someone has here that are only drawn. Looks at every pole. */
	public int countOwnedBy(UUID player) {
		int index = owners.indexOf(player);
		int count = 0;
		for (int slot = 0; index >= 0 && slot < slotEnd; slot++) {
			if (state[slot] != REMOVED && owner[slot] == index && !PoleKinds.isBlock(kind[slot])) {
				count++;
			}
		}
		return count;
	}

	/** Blocks along the links to the nearest anchor, or {@link #UNREACHABLE}. Never negative or NaN. */
	public double distance(int id) {
		return distance[slotOf(id)];
	}

	/**
	 * How many links there are on the way that {@link #distance} measures, or the fewest if several ways are equally long;
	 * 0 for an anchor, and also where none can be reached.
	 */
	public int hops(int id) {
		return hops[slotOf(id)];
	}

	/** Whether both poles are there and linked. */
	public boolean areLinked(int a, int b) {
		int slot = findSlot(a);
		int other = findSlot(b);
		return slot != NO_POLE && other != NO_POLE && links.areLinked(slot, other);
	}

	/** Blocks between the heads of two poles, which is what a link between them adds to a path distance. */
	public double length(int a, int b) {
		return lengthOfSlots(slotOf(a), slotOf(b));
	}

	/** The {@link TetherCell} a pole is in, and with it the links to poles with higher ids. */
	public long cellOf(int id) {
		return cellOfSlot(slotOf(id));
	}

	public boolean hasPoles(long cell) {
		return grid.first(cell) != PoleGrid.END;
	}

	/** How many cells hold a pole. */
	public int cellCount() {
		return grid.cells();
	}

	/** Whether a pole is in a cell or one of those around it, up to so many cells away in every direction. */
	public boolean hasPolesAround(long cell, int cells) {
		int side = 2 * cells + 1;
		if (cellCount() < side * side * side) {
			return grid.anyCell(other -> Math.abs(TetherCell.x(other) - TetherCell.x(cell)) <= cells
					&& Math.abs(TetherCell.y(other) - TetherCell.y(cell)) <= cells
					&& Math.abs(TetherCell.z(other) - TetherCell.z(cell)) <= cells);
		}
		for (int x = -cells; x <= cells; x++) {
			for (int y = -cells; y <= cells; y++) {
				for (int z = -cells; z <= cells; z++) {
					if (hasPoles(TetherCell.key(TetherCell.x(cell) + x, TetherCell.y(cell) + y, TetherCell.z(cell) + z))) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Visits every cell that holds a pole. */
	public void forEachCell(LongConsumer action) {
		grid.forEachCell(action);
	}

	public void forEachPoleIn(long cell, IntConsumer action) {
		for (int slot = grid.first(cell); slot != PoleGrid.END; slot = grid.next(slot)) {
			action.accept(ids[slot]);
		}
	}

	/** Visits the links that belong to a cell, those whose lower-id pole is in it, so each link has one cell. */
	public void forEachLinkIn(long cell, LinkConsumer action) {
		for (int slot = grid.first(cell); slot != PoleGrid.END; slot = grid.next(slot)) {
			for (int edge = links.first(slot); edge != LinkTable.END; edge = links.next(edge)) {
				if (links.target(edge) > slot) {
					action.accept(ids[slot], ids[links.target(edge)]);
				}
			}
		}
	}

	/** Visits the poles linked to a pole. */
	public void forEachNeighbour(int id, IntConsumer action) {
		for (int edge = links.first(slotOf(id)); edge != LinkTable.END; edge = links.next(edge)) {
			action.accept(ids[links.target(edge)]);
		}
	}

	private long cellOfSlot(int slot) {
		return TetherCell.containing(x[slot], y[slot], z[slot]);
	}

	/** O(log poles). */
	private int findSlot(int id) {
		int slot = Arrays.binarySearch(ids, 0, slotEnd, id);
		return slot >= 0 && state[slot] != REMOVED ? slot : NO_POLE;
	}

	private int slotOf(int id) {
		int slot = findSlot(id);
		if (slot == NO_POLE) {
			throw new IllegalArgumentException("No pole with id " + id);
		}
		return slot;
	}

	/** Copies the poles and links. O(poles + links), a few plain array passes. */
	public TetherSnapshot snapshot() {
		int[] poleOfSlot = new int[slotEnd];
		int[] snapshotIds = new int[poleCount];
		int[] snapshotX = new int[poleCount];
		int[] snapshotY = new int[poleCount];
		int[] snapshotZ = new int[poleCount];
		byte[] snapshotMount = new byte[poleCount];
		byte[] snapshotKind = new byte[poleCount];
		boolean[] anchor = new boolean[poleCount];
		byte[] snapshotMark = new byte[poleCount];
		int[] snapshotOwner = new int[poleCount];
		int[] linkStart = new int[poleCount + 1];
		int[] lowerPoles = new int[links.linkCount()];
		int pole = 0;
		int link = 0;
		for (int slot = 0; slot < slotEnd; slot++) {
			if (state[slot] == REMOVED) {
				continue;
			}
			poleOfSlot[slot] = pole;
			snapshotIds[pole] = ids[slot];
			snapshotX[pole] = x[slot];
			snapshotY[pole] = y[slot];
			snapshotZ[pole] = z[slot];
			snapshotMount[pole] = mount[slot];
			snapshotKind[pole] = kind[slot];
			anchor[pole] = state[slot] == ANCHOR;
			snapshotMark[pole] = mark[slot];
			snapshotOwner[pole] = owner[slot];
			for (int edge = links.first(slot); edge != LinkTable.END; edge = links.next(edge)) {
				if (links.target(edge) < slot) {
					lowerPoles[link++] = poleOfSlot[links.target(edge)];
				}
			}
			Arrays.sort(lowerPoles, linkStart[pole], link);
			linkStart[++pole] = link;
		}
		return new TetherSnapshot(version, nextId, snapshotIds, snapshotX, snapshotY, snapshotZ, snapshotMount,
				snapshotKind, anchor, snapshotMark, snapshotOwner, List.copyOf(owners), linkStart, lowerPoles);
	}
}
