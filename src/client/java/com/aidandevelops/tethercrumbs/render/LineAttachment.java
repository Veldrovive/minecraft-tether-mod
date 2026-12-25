package com.aidandevelops.tethercrumbs.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.aidandevelops.tethercrumbs.core.PolePosition;
import com.aidandevelops.tethercrumbs.core.SightTest;
import com.aidandevelops.tethercrumbs.core.TetherSet;

/**
 * Where the ribbon to the player ends: not at the pole the player is connected to, but at the nearest point of the lines
 * that leave it, so that it slides along beside a player who follows them. When the connection changes from one end of a
 * line to the other, that line is still among those looked at and the nearest point on it is the same: nothing jumps.
 *
 * <p>{@link #connect} takes in the lines and looks which are in sight, a few times a second; {@link #follow} finds the
 * point in every frame. Where the point has to leave a line for another, or for the head of the pole because no line is in
 * sight, it goes there within a moment.
 */
final class LineAttachment {
	/** By how many blocks another line must be nearer to take over, so that the ribbon does not go to and fro between two. */
	static final double MARGIN = 0.4;
	static final long EASE_NANOS = 250_000_000L;
	/** So many checks in a row must find a line hidden, or in sight again, before that counts. */
	static final int CHECKS_TO_CHANGE_SIGHT = 2;

	/** A line that leaves the connected pole, from head to head, and the point of it that was last looked for. */
	private static final class Line {
		final int lowerId;
		final int higherId;
		final double fromX;
		final double fromY;
		final double fromZ;
		final double toX;
		final double toY;
		final double toZ;
		final double length;
		final double fromDistance;
		final double toDistance;
		final int fromHops;
		final int toHops;
		final double fold;
		boolean hidden;
		boolean sightTested;
		int contraryChecks;

		/** The nearest point, on the straight line between the heads, and how far it was from what it was looked for. */
		double place;
		double distance;

		Line(TetherSet set, int lowerId, int higherId) {
			this.lowerId = lowerId;
			this.higherId = higherId;
			PolePosition lower = set.position(lowerId);
			fromX = lower.headX();
			fromY = lower.headY();
			fromZ = lower.headZ();
			PolePosition higher = set.position(higherId);
			toX = higher.headX();
			toY = higher.headY();
			toZ = higher.headZ();
			length = set.length(lowerId, higherId);
			fromDistance = set.distance(lowerId);
			toDistance = set.distance(higherId);
			fromHops = set.hops(lowerId);
			toHops = set.hops(higherId);
			fold = RibbonWaves.fold(fromDistance, toDistance, length);
		}

		boolean isSameAs(@Nullable Line other) {
			return other != null && lowerId == other.lowerId && higherId == other.higherId;
		}

		void findNearest(double x, double y, double z) {
			double along = (x - fromX) * (toX - fromX) + (y - fromY) * (toY - fromY) + (z - fromZ) * (toZ - fromZ);
			place = length > 0.0 ? Math.clamp(along / (length * length), 0.0, 1.0) : 0.0;
			double dx = x - x();
			double dy = y - straightY();
			double dz = z - z();
			distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
		}

		double x() {
			return fromX + (toX - fromX) * place;
		}

		double straightY() {
			return fromY + (toY - fromY) * place;
		}

		double z() {
			return fromZ + (toZ - fromZ) * place;
		}

		boolean isPointAt(int pole) {
			return place == (pole == lowerId ? 0.0 : 1.0);
		}

		double hopDistance(double atPlace) {
			return RibbonWaves.hopDistance(fromHops, toHops, fold, atPlace);
		}

		/** {@code UNREACHABLE} if no anchor can be reached. */
		double pathDistance() {
			return Math.min(fromDistance + length * place, toDistance + length * (1.0 - place));
		}

		/** How far the line as it is drawn, in straight pieces, is above the straight line between the heads. */
		double rise(int droopPercent, double wiggleHeight, double wiggleLength, double wigglePhase) {
			double sag = RibbonCurve.sag(length, droopPercent);
			double height = pathDistance() == TetherSet.UNREACHABLE ? 0.0 : wiggleHeight;
			int segments = RibbonCurve.segments(length);
			int segment = Math.min((int) (place * segments), segments - 1);
			double before = riseAt((double) segment / segments, sag, height, wiggleLength, wigglePhase);
			double after = riseAt((segment + 1.0) / segments, sag, height, wiggleLength, wigglePhase);
			return before + (after - before) * (place * segments - segment);
		}

		private double riseAt(double joint, double sag, double wiggleHeight, double wiggleLength, double wigglePhase) {
			return RibbonCurve.offset(sag, joint)
					+ RibbonWaves.lift(joint, length, hopDistance(joint), wiggleHeight, wiggleLength, wigglePhase);
		}

		void noteSight(boolean clear) {
			contraryChecks = clear == hidden ? contraryChecks + 1 : 0;
			if (!sightTested || contraryChecks >= CHECKS_TO_CHANGE_SIGHT) {
				hidden = !clear;
				contraryChecks = 0;
			}
			sightTested = true;
		}

		void takeSightFrom(Line before) {
			hidden = before.hidden;
			sightTested = before.sightTested;
			contraryChecks = before.contraryChecks;
		}
	}

	/** The end of the ribbon in this frame, in the world. */
	double x;
	double y;
	double z;
	/** Those of the line at that point, from which the waves of the ribbon go on toward the player. */
	double pathDistance;
	double hopDistance;

	private int pole = TetherSet.NO_POLE;
	private double poleX;
	private double poleY;
	private double poleZ;
	private double poleDistance;
	private int poleHops;
	private List<Line> lines = List.of();

	/** What the ribbon was on in the last frame, if there was one: a line, or with none the head of a pole. */
	private boolean attached;
	private @Nullable Line line;
	private int lastPole;

	/** How far the end was from where it should be when it last had to leave for another place, and when that was. */
	private double offX;
	private double offY;
	private double offZ;
	private double offPathDistance;
	private double offHopDistance;
	private long leftAt;

	/**
	 * Takes in the lines of a pole as they are now, and tests whether the points of them that are nearest to the player's
	 * end of the ribbon are in sight from there.
	 *
	 * @param rays the most sight tests to make; the nearest lines come first, and at most one is made for each
	 * @return whether a line may change from hidden to in sight or back at the next check, though nothing else changes
	 */
	boolean connect(TetherSet set, int poleId, double playerX, double playerY, double playerZ, SightTest sight, int rays) {
		pole = poleId;
		PolePosition position = set.position(poleId);
		poleX = position.headX();
		poleY = position.headY();
		poleZ = position.headZ();
		poleDistance = set.distance(poleId);
		poleHops = set.hops(poleId);

		List<Line> before = lines;
		lines = new ArrayList<>();
		set.forEachNeighbour(poleId, neighbour -> {
			Line now = new Line(set, Math.min(poleId, neighbour), Math.max(poleId, neighbour));
			for (Line known : before) {
				if (now.isSameAs(known)) {
					now.takeSightFrom(known);
				}
			}
			now.findNearest(playerX, playerY, playerZ);
			lines.add(now);
		});
		lines.sort(Comparator.comparingDouble(candidate -> candidate.distance));
		int left = rays;
		boolean undecided = false;
		for (Line candidate : lines) {
			if (candidate.isPointAt(poleId)) {
				// The head of the connected pole is in sight, or there would be no connection.
				continue;
			}
			if (left > 0) {
				left--;
				candidate.noteSight(sight.clear(playerX, playerY, playerZ, candidate.x(), candidate.straightY(), candidate.z()));
				undecided |= candidate.contraryChecks > 0;
			} else if (!candidate.sightTested) {
				candidate.hidden = true;
			}
		}
		return undecided;
	}

	void disconnect() {
		attached = false;
		line = null;
		lines = List.of();
	}

	/**
	 * Works out the end of the ribbon for a frame.
	 *
	 * @param playerX the player's end of it
	 * @param droopPercent as in the settings
	 * @param wiggleHeight in blocks, 0 while the lines do not wiggle; this and the next two as in {@code frame.glsl}
	 * @param now in nanoseconds, by any clock
	 */
	void follow(double playerX, double playerY, double playerZ, int droopPercent, double wiggleHeight,
			double wiggleLength, double wigglePhase, long now) {
		Line nearest = nearestLine(playerX, playerY, playerZ);
		boolean stays = nearest == null ? line == null && lastPole == pole : nearest.isSameAs(line);
		line = nearest;
		lastPole = pole;

		double lastX = x;
		double lastY = y;
		double lastZ = z;
		double lastPathDistance = pathDistance;
		double lastHopDistance = hopDistance;
		if (nearest == null) {
			x = poleX;
			y = poleY;
			z = poleZ;
			pathDistance = poleDistance;
			hopDistance = poleHops;
		} else {
			x = nearest.x();
			y = nearest.straightY() + nearest.rise(droopPercent, wiggleHeight, wiggleLength, wigglePhase);
			z = nearest.z();
			pathDistance = nearest.pathDistance();
			hopDistance = nearest.hopDistance(nearest.place);
		}

		if (!attached) {
			attached = true;
			leftAt = now - EASE_NANOS;
		} else if (!stays) {
			offX = lastX - x;
			offY = lastY - y;
			offZ = lastZ - z;
			// Infinite or not a number where one of the two reaches no anchor: then there is no way between them.
			double off = lastPathDistance - pathDistance;
			offPathDistance = Double.isFinite(off) ? off : 0.0;
			offHopDistance = lastHopDistance - hopDistance;
			leftAt = now;
		}
		double gone = (double) (now - leftAt) / EASE_NANOS;
		if (gone < 1.0) {
			double left = 1.0 - gone * gone * (3.0 - 2.0 * gone);
			x += offX * left;
			y += offY * left;
			z += offZ * left;
			pathDistance += offPathDistance * left;
			hopDistance += offHopDistance * left;
		}
	}

	/** The line to be on, or null for the head of the pole. */
	private @Nullable Line nearestLine(double playerX, double playerY, double playerZ) {
		Line nearest = null;
		Line current = null;
		for (int i = 0; i < lines.size(); i++) {
			Line candidate = lines.get(i);
			if (candidate.hidden) {
				continue;
			}
			candidate.findNearest(playerX, playerY, playerZ);
			if (nearest == null || candidate.distance < nearest.distance) {
				nearest = candidate;
			}
			if (candidate.isSameAs(line)) {
				current = candidate;
			}
		}
		// At the pole all lines meet: there the ribbon goes over to the next at once, and without a jump.
		if (current != null && !current.isPointAt(pole) && current.distance <= nearest.distance + MARGIN) {
			return current;
		}
		return nearest;
	}

	/** The light where the ribbon ends for a player at this place. */
	int light(LightSource light, double playerX, double playerY, double playerZ) {
		Line nearest = nearestLine(playerX, playerY, playerZ);
		// On the straight line, as for the line itself.
		return nearest == null ? light.at(poleX, poleY, poleZ) : light.at(nearest.x(), nearest.straightY(), nearest.z());
	}
}
