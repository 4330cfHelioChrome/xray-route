package io.github.heliochrome.xrayroute.core;

import io.github.heliochrome.xrayroute.core.RoutePlanner.Leg;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/** Follows the player along a planned route. */
public final class RouteTracker {
	/** The furthest from its vein that a route ends. */
	private static final int ARRIVAL_DISTANCE = 2;

	private final List<Leg> legs;
	/** Index in the first leg's path that the player is closest to. */
	private int step;

	public RouteTracker(List<Leg> legs) {
		this.legs = new ArrayList<>(legs);
	}

	/**
	 * @param present whether an ore block is still there; must be true for unloaded positions
	 * @return legs that are done because the player arrived, with their blocks still in place
	 */
	public List<Leg> update(Pos feet, BiPredicate<Pos, Goal> present) {
		legs.removeIf(leg -> leg.vein().stream().noneMatch(p -> present.test(p, leg.goal())));
		List<Leg> visited = legs.stream().filter(leg -> leg.goal().doneOnArrival()
				&& leg.vein().stream().anyMatch(p -> distance(p, feet) <= ARRIVAL_DISTANCE)).toList();
		legs.removeAll(visited);
		step = 0;
		if (legs.isEmpty()) {
			return visited;
		}
		List<Pos> path = legs.get(0).path();
		for (int i = 1; i < path.size(); i++) {
			// On a tie prefer the later step, which is closer to the ore.
			if (distance(path.get(i), feet) <= distance(path.get(step), feet)) {
				step = i;
			}
		}
		return visited;
	}

	public List<Leg> legs() {
		return legs;
	}

	/** Drops the vein the player is heading for. */
	public void skip() {
		legs.remove(0);
		step = 0;
	}

	public boolean isFinished() {
		return legs.isEmpty();
	}

	/** The part of the current leg that is still ahead of the player. */
	public List<Pos> pathAhead() {
		List<Pos> path = legs.get(0).path();
		return path.subList(step, path.size());
	}

	/** Whether the player is further than {@code limit} blocks from both the current path and its vein. */
	public boolean hasStrayed(Pos feet, int limit) {
		return !legs.isEmpty()
				&& distance(legs.get(0).path().get(step), feet) > limit
				&& legs.get(0).vein().stream().allMatch(p -> distance(p, feet) > limit);
	}

	private static int distance(Pos a, Pos b) {
		return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()) + Math.abs(a.z() - b.z());
	}
}
