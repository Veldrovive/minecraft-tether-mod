package com.aidandevelops.tetherline.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import it.unimi.dsi.fastutil.ints.IntList;

/** The rules for links written down as plainly as can be, for whole sets: what {@link LinkSolver} is held against. */
final class PlainSolver {
	record Link(int lower, int higher) implements Comparable<Link> {
		@Override
		public int compareTo(Link other) {
			return Comparator.comparingInt(Link::lower).thenComparingInt(Link::higher).compare(this, other);
		}
	}

	private final TetherSet set;
	private final Map<Integer, Set<Integer>> graph = new HashMap<>();
	private final Set<Link> links = new TreeSet<>();

	private PlainSolver(TetherSet set) {
		this.set = set;
	}

	/** All links that a set would have if they were all chosen at once. */
	static Set<Link> solve(TetherSet set, TetherRules rules, SightTest sight) {
		PlainSolver solver = new PlainSolver(set);
		IntList ids = TestSets.ids(set);
		List<Link> candidates = new ArrayList<>();
		for (int a : ids) {
			solver.graph.put(a, new HashSet<>());
			for (int b : ids) {
				if (a < b && set.length(a, b) <= rules.linkDistance()) {
					candidates.add(new Link(a, b));
				}
			}
		}
		candidates.sort(Comparator.comparingDouble((Link link) -> solver.length(link)).thenComparing(Comparator.naturalOrder()));
		for (Link link : candidates) {
			int hops = solver.hops(link.lower, link.higher);
			boolean closesSmallLoop = hops <= rules.smallestLoop() - 2;
			boolean connected = hops < Integer.MAX_VALUE;
			boolean enough = solver.shorterLinks(link.lower, link) >= rules.maxLinksPerPole()
					|| solver.shorterLinks(link.higher, link) >= rules.maxLinksPerPole();
			if (!closesSmallLoop && !(connected && enough) && inSight(set, link, sight)) {
				solver.links.add(link);
				solver.graph.get(link.lower).add(link.higher);
				solver.graph.get(link.higher).add(link.lower);
			}
		}
		return solver.links;
	}

	private double length(Link link) {
		return set.length(link.lower, link.higher);
	}

	private int shorterLinks(int pole, Link than) {
		return (int) graph.get(pole).stream().filter(other -> set.length(pole, other) < length(than)).count();
	}

	static boolean inSight(TetherSet set, Link link, SightTest sight) {
		PolePosition a = set.position(link.higher);
		PolePosition b = set.position(link.lower);
		return sight.clear(a.headX(), a.headY(), a.headZ(), b.headX(), b.headY(), b.headZ());
	}

	private int hops(int from, int to) {
		return hops(graph, from).getOrDefault(to, Integer.MAX_VALUE);
	}

	private static Map<Integer, Integer> hops(Map<Integer, Set<Integer>> graph, int from) {
		Map<Integer, Integer> hops = new HashMap<>(Map.of(from, 0));
		ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(from));
		while (!queue.isEmpty()) {
			int pole = queue.remove();
			for (int other : graph.get(pole)) {
				if (hops.putIfAbsent(other, hops.get(pole) + 1) == null) {
					queue.add(other);
				}
			}
		}
		return hops;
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

	/** How many poles the smallest loop has, or the largest number if there is none. */
	static int smallestLoop(TetherSet set) {
		int smallest = Integer.MAX_VALUE;
		Map<Integer, Set<Integer>> graph = graph(set, linksOf(set));
		for (Link link : linksOf(set)) {
			graph.get(link.lower).remove(link.higher);
			graph.get(link.higher).remove(link.lower);
			int hops = hops(graph, link.lower).getOrDefault(link.higher, Integer.MAX_VALUE);
			smallest = Math.min(smallest, hops == Integer.MAX_VALUE ? hops : hops + 1);
			graph.get(link.lower).add(link.higher);
			graph.get(link.higher).add(link.lower);
		}
		return smallest;
	}

	/** Into how many separate parts these links join the poles of a set. */
	static int parts(TetherSet set, Set<Link> links) {
		Map<Integer, Set<Integer>> graph = graph(set, links);
		Set<Integer> left = new HashSet<>(graph.keySet());
		int parts = 0;
		while (!left.isEmpty()) {
			left.removeAll(hops(graph, left.iterator().next()).keySet());
			parts++;
		}
		return parts;
	}
}
