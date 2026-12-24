package com.aidandevelops.tetherline.core;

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
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.jspecify.annotations.Nullable;

/**
 * The tethers of one dimension: poles, the links between them, and each pole's distance along the links to its
 * nearest anchor, in blocks and in links. Built for hundreds of thousands of poles: they live in primitive arrays, not
 * objects, and changes and queries cost only what is near them.
 *
 * <p>A pole is known by an id that is never reused. It stands at the centre of a block column, at a height in
 * sixteenths of a block. Links are undirected, and always reported with the lower id first. A pole can have an owner,
 * the player who placed it on a server; in a set that is one player's own, poles have none.
 *
 * <p>Distances are kept current by {@link #place} and by making a pole an anchor. Removing a pole or an anchor can
 * raise distances far away; the old values then stay in place and {@link #distancesStale()} is true until a full
 * recomputation is applied.
 *
 * <p>Not thread-safe: use a set from one thread and hand {@link #snapshot()} to others.
 */
public final class TetherSet {
	public static final int NO_POLE = -1;
	/** The distance of a pole with no path to an anchor. */
	public static final double UNREACHABLE = Double.POSITIVE_INFINITY;
	/**
	 * Ribbons attach this far above a pole's base, in blocks, on anchors too: the middle of the drawn pole's bright band.
	 * Lines of sight and link lengths are measured between these points.
	 */
	public static final double HEAD_HEIGHT = 0.86;

	private static final byte REMOVED = 0;
	private static final byte PLAIN = 1;
	private static final byte ANCHOR = 2;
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
	private byte[] state;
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

	/** Fills the slots from a snapshot, all but the distances. */
	private void load(TetherSnapshot snapshot) {
		poleCount = snapshot.poleCount();
		slotEnd = poleCount;
		ids = snapshot.ids.clone();
		x = snapshot.x.clone();
		y = snapshot.y.clone();
		z = snapshot.z.clone();
		state = new byte[slotEnd];
		distance = new double[slotEnd];
		hops = new int[slotEnd];
		owner = snapshot.owner.clone();
		owners = new ArrayList<>(snapshot.owners);
		links = snapshot.linkTable();
		grid = new PoleGrid();
		for (int slot = 0; slot < slotEnd; slot++) {
			state[slot] = snapshot.anchor[slot] ? ANCHOR : PLAIN;
			grid.add(slot, cellOfSlot(slot));
		}
	}

	public void setListener(TetherListener listener) {
		this.listener = listener;
	}

	/** Goes up with every change to poles, links or anchors, but not when distances are recomputed. */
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

	/** As the other {@code place}, for a pole without an owner. */
	public Placement place(int blockX, int ySixteenths, int blockZ, boolean anchor, TetherRules rules,
			SightTest sight) {
		return place(blockX, ySixteenths, blockZ, anchor, null, rules, sight);
	}

	/**
	 * Adds a pole and links it to the nearest poles within the link distance and in sight, unless one stands too
	 * close. Costs a look at the poles in the surrounding cells and at most {@link TetherRules#sightTests} sight
	 * tests; other poles' distances cost nothing unless the new pole is a shortcut for them.
	 */
	public Placement place(int blockX, int ySixteenths, int blockZ, boolean anchor, @Nullable UUID placedBy,
			TetherRules rules, SightTest sight) {
		findNear(blockX + 0.5, ySixteenths / 16.0, blockZ + 0.5, rules.minSpacing());
		if (!near.isEmpty()) {
			int nearest = SlotQueue.slot(near.pop());
			if (distanceSquared(blockX + 0.5, ySixteenths / 16.0, blockZ + 0.5, nearest)
					< rules.minSpacing() * rules.minSpacing()) {
				return new Placement.TooClose(ids[nearest]);
			}
		}

		findNear(blockX + 0.5, ySixteenths / 16.0, blockZ + 0.5, rules.linkDistance());
		IntArrayList chosen = new IntArrayList(rules.maxLinksPerPole());
		for (int tests = 0; tests < rules.sightTests() && chosen.size() < rules.maxLinksPerPole() && !near.isEmpty();
				tests++) {
			int candidate = SlotQueue.slot(near.pop());
			if (inSight(blockX, ySixteenths, blockZ, candidate, sight)) {
				chosen.add(candidate);
			}
		}

		int id = nextId;
		insert(id, blockX, ySixteenths, blockZ, anchor, placedBy, chosen);
		chosen.replaceAll((int neighbour) -> ids[neighbour]);
		return new Placement.Placed(id, chosen);
	}

	/** The id the next pole placed will get, and the lowest that {@link #add} takes. */
	public int nextId() {
		return nextId;
	}

	/**
	 * Adds a pole as someone else decided it, such as a server: none of the rules is looked at.
	 *
	 * @param id       not lower than {@link #nextId()}
	 * @param linkedTo ids of poles that stand, each once
	 * @throws IllegalArgumentException, with nothing changed, if the id is too low or a link leads nowhere
	 */
	public void add(int id, int blockX, int ySixteenths, int blockZ, boolean anchor, @Nullable UUID placedBy,
			IntList linkedTo) {
		if (id < nextId) {
			throw new IllegalArgumentException("The id " + id + " may have been used before");
		}
		if (new IntOpenHashSet(linkedTo).size() != linkedTo.size()) {
			throw new IllegalArgumentException("A link is repeated");
		}
		IntArrayList neighbours = new IntArrayList(linkedTo.size());
		for (int i = 0; i < linkedTo.size(); i++) {
			neighbours.add(slotOf(linkedTo.getInt(i)));
		}
		insert(id, blockX, ySixteenths, blockZ, anchor, placedBy, neighbours);
	}

	/** @param neighbours the slots to link to */
	private void insert(int id, int blockX, int ySixteenths, int blockZ, boolean anchor, @Nullable UUID placedBy,
			IntList neighbours) {
		int slot = addPole(id, blockX, ySixteenths, blockZ, anchor, ownerIndex(placedBy));
		for (int i = 0; i < neighbours.size(); i++) {
			int neighbour = neighbours.getInt(i);
			links.link(slot, neighbour);
			double through = distance[neighbour] + lengthOfSlots(slot, neighbour);
			if (through != UNREACHABLE && PathDistances.isBetter(through, hops[neighbour] + 1, distance[slot], hops[slot])) {
				distance[slot] = through;
				hops[slot] = hops[neighbour] + 1;
			}
		}
		IntOpenHashSet lowered = new IntOpenHashSet();
		lowerFrom(slot, lowered);
		version++;

		listener.poleAdded(id);
		for (int i = 0; i < neighbours.size(); i++) {
			listener.linkAdded(ids[neighbours.getInt(i)], id);
		}
		reportDistances(lowered);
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

	private int addPole(int id, int blockX, int ySixteenths, int blockZ, boolean anchor, int ownerIndex) {
		int slot = slotEnd++;
		ids = IntArrays.grow(ids, slotEnd, slot);
		x = IntArrays.grow(x, slotEnd, slot);
		y = IntArrays.grow(y, slotEnd, slot);
		z = IntArrays.grow(z, slotEnd, slot);
		state = ByteArrays.grow(state, slotEnd, slot);
		distance = DoubleArrays.grow(distance, slotEnd, slot);
		hops = IntArrays.grow(hops, slotEnd, slot);
		owner = IntArrays.grow(owner, slotEnd, slot);
		ids[slot] = id;
		nextId = id + 1;
		x[slot] = blockX;
		y[slot] = ySixteenths;
		z[slot] = blockZ;
		state[slot] = anchor ? ANCHOR : PLAIN;
		distance[slot] = anchor ? 0 : UNREACHABLE;
		hops[slot] = 0;
		owner[slot] = ownerIndex;
		links.addPole(slot);
		grid.add(slot, cellOfSlot(slot));
		poleCount++;
		return slot;
	}

	/**
	 * Removes a pole and its links. Distances become stale only if a neighbour's shortest path went through it, so
	 * taking away the end of a trail leaves them current.
	 *
	 * @return false if there is no such pole
	 */
	public boolean remove(int id) {
		int slot = findSlot(id);
		if (slot == NO_POLE) {
			return false;
		}
		for (int edge = links.first(slot); edge != LinkTable.END; edge = links.next(edge)) {
			int neighbour = links.target(edge);
			listener.linkRemoved(Math.min(id, ids[neighbour]), Math.max(id, ids[neighbour]));
			// Exact, because a distance is stored as the very sum that is computed here.
			if (distance[slot] != UNREACHABLE && distance[neighbour] == distance[slot] + lengthOfSlots(slot, neighbour)) {
				distancesStale = true;
			}
		}
		listener.poleRemoved(id);

		links.removeLinksOf(slot);
		grid.remove(slot, cellOfSlot(slot));
		state[slot] = REMOVED;
		poleCount--;
		version++;
		if (slotEnd >= MIN_SLOTS_TO_COMPACT && poleCount < slotEnd / 2) {
			compact();
		}
		return true;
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
			lowerFrom(slot, changed);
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

	// Distances

	/** Passes a pole's new, lower distance on to every pole it is a shorter way for, and collects their ids. */
	private void lowerFrom(int slot, IntOpenHashSet loweredIds) {
		if (distance[slot] == UNREACHABLE) {
			return;
		}
		SlotQueue queue = new SlotQueue();
		queue.push(distance[slot], slot);
		PathDistances.relax(queue, links, x, y, z, distance, hops, lowered -> loweredIds.add(ids[lowered]));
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
	 * What a pole placed at this position would connect to. It tests the same poles in the same order as
	 * {@link #place}, so with the same rules and sight test the result is CONNECTED exactly when placing would make at
	 * least one link, and the pole reported is the first of {@link Placement.Placed#linkedTo}. The minimum spacing is
	 * not looked at: standing at a pole is being connected to it, though no other can be placed there.
	 */
	public ConnectionProbe probe(int blockX, int ySixteenths, int blockZ, TetherRules rules, SightTest sight) {
		findNear(blockX + 0.5, ySixteenths / 16.0, blockZ + 0.5, rules.linkDistance());
		if (near.isEmpty()) {
			return ConnectionProbe.NONE;
		}
		int nearest = NO_POLE;
		for (int tests = 0; tests < rules.sightTests() && !near.isEmpty(); tests++) {
			int candidate = SlotQueue.slot(near.pop());
			if (inSight(blockX, ySixteenths, blockZ, candidate, sight)) {
				return probeResult(ConnectionProbe.State.CONNECTED, blockX, ySixteenths, blockZ, candidate);
			}
			if (nearest == NO_POLE) {
				nearest = candidate;
			}
		}
		return probeResult(ConnectionProbe.State.BLOCKED, blockX, ySixteenths, blockZ, nearest);
	}

	private ConnectionProbe probeResult(ConnectionProbe.State result, int blockX, int ySixteenths, int blockZ,
			int slot) {
		double distanceSquared = distanceSquared(blockX + 0.5, ySixteenths / 16.0, blockZ + 0.5, slot);
		return new ConnectionProbe(result, ids[slot], Math.sqrt(distanceSquared));
	}

	/**
	 * The poles whose base is within a radius of a point, nearest first.
	 *
	 * @param limit the most poles to return
	 */
	public IntList nearestPoles(double px, double py, double pz, double radius, int limit) {
		findNear(px, py, pz, radius);
		IntArrayList found = new IntArrayList();
		while (!near.isEmpty() && found.size() < limit) {
			found.add(ids[SlotQueue.slot(near.pop())]);
		}
		return found;
	}

	/** Fills {@link #near} with the poles whose base is within a radius of a point, keyed by squared distance. */
	private void findNear(double px, double py, double pz, double radius) {
		near.clear();
		// A block of slack on the low side, because a pole's cell is that of its block's corner, not its centre.
		int minX = cellCoordinate(px - radius - 1);
		int minY = cellCoordinate(py - radius - 1);
		int minZ = cellCoordinate(pz - radius - 1);
		int maxX = cellCoordinate(px + radius);
		int maxY = cellCoordinate(py + radius);
		int maxZ = cellCoordinate(pz + radius);
		if ((1.0 + maxX - minX) * (1.0 + maxY - minY) * (1.0 + maxZ - minZ) > slotEnd) {
			// Looking at every pole is less work than looking at every cell.
			for (int slot = 0; slot < slotEnd; slot++) {
				if (state[slot] != REMOVED) {
					addIfNear(px, py, pz, radius, slot);
				}
			}
			return;
		}
		for (int cellX = minX; cellX <= maxX; cellX++) {
			for (int cellY = minY; cellY <= maxY; cellY++) {
				for (int cellZ = minZ; cellZ <= maxZ; cellZ++) {
					long cell = TetherCell.key(cellX, cellY, cellZ);
					for (int slot = grid.first(cell); slot != PoleGrid.END; slot = grid.next(slot)) {
						addIfNear(px, py, pz, radius, slot);
					}
				}
			}
		}
	}

	private static int cellCoordinate(double coordinate) {
		return (int) Math.floor(coordinate / TetherCell.SIZE);
	}

	private void addIfNear(double px, double py, double pz, double radius, int slot) {
		double distanceSquared = distanceSquared(px, py, pz, slot);
		if (distanceSquared <= radius * radius) {
			near.push(distanceSquared, slot);
		}
	}

	private double distanceSquared(double px, double py, double pz, int slot) {
		double dx = x[slot] + 0.5 - px;
		double dy = y[slot] / 16.0 - py;
		double dz = z[slot] + 0.5 - pz;
		return dx * dx + dy * dy + dz * dz;
	}

	private boolean inSight(int blockX, int ySixteenths, int blockZ, int slot, SightTest sight) {
		return sight.clear(blockX + 0.5, ySixteenths / 16.0 + HEAD_HEIGHT, blockZ + 0.5,
				x[slot] + 0.5, y[slot] / 16.0 + HEAD_HEIGHT, z[slot] + 0.5);
	}

	private double lengthOfSlots(int a, int b) {
		return PathDistances.length(x, y, z, a, b);
	}

	// Reading

	public boolean contains(int id) {
		return findSlot(id) != NO_POLE;
	}

	public int blockX(int id) {
		return x[slotOf(id)];
	}

	/** Height of the base, in sixteenths of a block. */
	public int ySixteenths(int id) {
		return y[slotOf(id)];
	}

	public int blockZ(int id) {
		return z[slotOf(id)];
	}

	public boolean isAnchor(int id) {
		return state[slotOf(id)] == ANCHOR;
	}

	/** Who placed a pole, or null if that is not known. */
	public @Nullable UUID owner(int id) {
		int index = owner[slotOf(id)];
		return index == TetherSnapshot.NO_OWNER ? null : owners.get(index);
	}

	/** How many poles someone has here. Looks at every pole. */
	public int countOwnedBy(UUID player) {
		int index = owners.indexOf(player);
		int count = 0;
		for (int slot = 0; index >= 0 && slot < slotEnd; slot++) {
			if (state[slot] != REMOVED && owner[slot] == index) {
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
		boolean[] anchor = new boolean[poleCount];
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
			anchor[pole] = state[slot] == ANCHOR;
			snapshotOwner[pole] = owner[slot];
			for (int edge = links.first(slot); edge != LinkTable.END; edge = links.next(edge)) {
				if (links.target(edge) < slot) {
					lowerPoles[link++] = poleOfSlot[links.target(edge)];
				}
			}
			Arrays.sort(lowerPoles, linkStart[pole], link);
			linkStart[++pole] = link;
		}
		return new TetherSnapshot(version, nextId, snapshotIds, snapshotX, snapshotY, snapshotZ, anchor,
				snapshotOwner, List.copyOf(owners), linkStart, lowerPoles);
	}
}
