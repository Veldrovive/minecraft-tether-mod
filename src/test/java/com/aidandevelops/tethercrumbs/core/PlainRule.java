package com.aidandevelops.tethercrumbs.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;

/** The rule for links written down as plainly as can be, for whole sets: what {@link LinkRule} is held against. */
final class PlainRule {
	record Link(int lower, int higher) implements Comparable<Link> {
		static Link of(int a, int b) {
			return new Link(Math.min(a, b), Math.max(a, b));
		}

		@Override
		public int compareTo(Link other) {
			return Comparator.comparingInt(Link::lower).thenComparingInt(Link::higher).compare(this, other);
		}
	}

	private static final Comparator<PolePosition> POSITIONS = Comparator.comparingInt(PolePosition::blockX)
			.thenComparingInt(PolePosition::ySixteenths).thenComparingInt(PolePosition::blockZ)
			.thenComparingInt(PolePosition::packedMount);

	private PlainRule() {
	}

	private static List<PolePosition> ends(TetherSet set, Link link) {
		return Stream.of(set.position(link.lower), set.position(link.higher)).sorted(POSITIONS).toList();
	}

	/** All links that the poles of a set should have. */
	static Set<Link> links(TetherSet set, TetherRules rules, SightTest sight) {
		Set<Link> possible = possible(set, rules, sight);
		Comparator<Link> order = Comparator.comparingDouble((Link link) -> squaredLength(set, link))
				.thenComparing(link -> ends(set, link).getFirst(), POSITIONS).thenComparing(link -> ends(set, link).getLast(), POSITIONS);
		Set<Link> links = new TreeSet<>();
		for (Link link : possible) {
			boolean witness = false;
			for (int pole : TestSets.ids(set)) {
				if (pole != link.lower && pole != link.higher) {
					Link one = Link.of(pole, link.lower);
					Link other = Link.of(pole, link.higher);
					// What is nearer is within the link distance too.
					witness |= possible.contains(one) && possible.contains(other) && order.compare(one, link) < 0
							&& order.compare(other, link) < 0;
				}
			}
			if (!witness) {
				links.add(link);
			}
		}
		return links;
	}

	/** Every two poles within the link distance and in sight of each other. */
	static Set<Link> possible(TetherSet set, TetherRules rules, SightTest sight) {
		Set<Link> pairs = new TreeSet<>();
		IntList ids = TestSets.ids(set);
		for (int a : ids) {
			for (int b : ids) {
				Link pair = Link.of(a, b);
				if (a < b && squaredLength(set, pair) <= rules.linkDistance() * rules.linkDistance() && inSight(set, pair, sight)) {
					pairs.add(pair);
				}
			}
		}
		return pairs;
	}

	static double squaredLength(TetherSet set, Link link) {
		PolePosition a = set.position(link.lower);
		PolePosition b = set.position(link.higher);
		return PathDistances.squaredLength(a.blockX(), a.ySixteenths(), a.blockZ(), a.packedMount(), b.blockX(),
				b.ySixteenths(), b.blockZ(), b.packedMount());
	}

	private static boolean inSight(TetherSet set, Link link, SightTest sight) {
		PolePosition a = ends(set, link).getFirst();
		PolePosition b = ends(set, link).getLast();
		return sight.clear(a.headX(), a.headY(), a.headZ(), b.headX(), b.headY(), b.headZ());
	}

	/** The same poles with links by the mod's first rule: each to the four nearest in sight that were there before. */
	static TetherSet linkedToFourNearest(TetherSet set, TetherRules rules, SightTest sight) {
		TetherSet old = new TetherSet();
		Set<Link> possible = possible(set, rules, sight);
		List<Integer> ids = new ArrayList<>(TestSets.ids(set));
		ids.sort(null);
		for (int id : ids) {
			IntList nearest = new IntArrayList();
			possible.stream().filter(link -> link.higher == id)
					.sorted(Comparator.comparingDouble(link -> squaredLength(set, link))).limit(4)
					.forEach(link -> nearest.add(link.lower));
			old.add(id, set.position(id), false, null, nearest);
		}
		return old;
	}

	// Looking at what is there

	static Set<Link> linksOf(TetherSet set) {
		Set<Link> links = new TreeSet<>();
		set.forEachCell(cell -> set.forEachLinkIn(cell, (lower, higher) -> links.add(new Link(lower, higher))));
		return links;
	}

	private static Map<Integer, Set<Integer>> graph(TetherSet set, Set<Link> links) {
		Map<Integer, Set<Integer>> graph = new HashMap<>();
		TestSets.ids(set).forEach(id -> graph.put(id, new HashSet<>()));
		for (Link link : links) {
			graph.get(link.lower).add(link.higher);
			graph.get(link.higher).add(link.lower);
		}
		return graph;
	}

	static boolean hasTriangle(TetherSet set) {
		Set<Link> links = linksOf(set);
		Map<Integer, Set<Integer>> graph = graph(set, links);
		return links.stream().anyMatch(link -> graph.get(link.lower).stream().anyMatch(graph.get(link.higher)::contains));
	}

	static int mostInReach(TetherSet set, TetherRules rules) {
		return graph(set, possible(set, rules, TestSets.CLEAR)).values().stream().mapToInt(Set::size).max().orElse(0);
	}

	/** Into how many separate parts these links join the poles of a set. */
	static int parts(TetherSet set, Set<Link> links) {
		Map<Integer, Set<Integer>> graph = graph(set, links);
		Set<Integer> left = new HashSet<>(graph.keySet());
		int parts = 0;
		while (!left.isEmpty()) {
			ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(left.iterator().next()));
			left.remove(queue.peek());
			while (!queue.isEmpty()) {
				for (int other : graph.get(queue.remove())) {
					if (left.remove(other)) {
						queue.add(other);
					}
				}
			}
			parts++;
		}
		return parts;
	}
}
