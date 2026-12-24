package io.github.heliochrome.xrayroute.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Plans a walkable mining route through ore veins. From the current position it repeatedly picks
 * the vein with the best "ore blocks per mining cost" ratio (Dijkstra over the block grid).
 */
public final class RoutePlanner {
	/** Feet positions from the previous stop to this vein, and the vein's ore blocks. */
	public record Leg(List<Pos> path, List<Pos> vein, OreType ore) {
	}

	private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
	private static final Pos[] NEIGHBORS = {
			new Pos(1, 0, 0), new Pos(-1, 0, 0), new Pos(0, 1, 0),
			new Pos(0, -1, 0), new Pos(0, 0, 1), new Pos(0, 0, -1)};
	private static final int MINE_COST = 2;
	private static final int WATER_COST = 3;
	/** Added to the leg cost so that a single adjacent block does not always beat a big vein. */
	private static final int SCORE_BIAS = 4;

	private RoutePlanner() {
	}

	public static List<Leg> plan(Snapshot world, Pos start, Set<OreType> wanted, int maxVeins) {
		Snapshot grid = world.copy();
		List<List<Pos>> veins = findVeins(grid, wanted);
		List<Leg> legs = new ArrayList<>();
		Pos from = start;
		while (legs.size() < maxVeins && !veins.isEmpty()) {
			Leg leg = bestLeg(grid, from, veins);
			if (leg == null) {
				break;
			}
			legs.add(leg);
			veins.remove(leg.vein());
			// Everything on the way is now mined, which makes later legs cheaper.
			for (Pos p : leg.path()) {
				grid.set(p, Cell.AIR);
				grid.set(p.up(), Cell.AIR);
			}
			leg.vein().forEach(p -> grid.set(p, Cell.AIR));
			from = leg.path().get(leg.path().size() - 1);
		}
		return legs;
	}

	/** Groups touching (including diagonally) blocks of the same ore. */
	static List<List<Pos>> findVeins(Snapshot grid, Set<OreType> wanted) {
		List<List<Pos>> veins = new ArrayList<>();
		boolean[] seen = new boolean[grid.volume()];
		for (int i = 0; i < grid.volume(); i++) {
			byte cell = grid.get(i);
			if (seen[i] || !Cell.isOre(cell) || !wanted.contains(Cell.oreOf(cell))) {
				continue;
			}
			seen[i] = true;
			List<Pos> vein = new ArrayList<>();
			ArrayDeque<Pos> queue = new ArrayDeque<>(List.of(grid.position(i)));
			while (!queue.isEmpty()) {
				Pos p = queue.poll();
				vein.add(p);
				for (int dx = -1; dx <= 1; dx++) {
					for (int dy = -1; dy <= 1; dy++) {
						for (int dz = -1; dz <= 1; dz++) {
							Pos n = p.add(dx, dy, dz);
							int j = grid.index(n.x(), n.y(), n.z());
							if (j >= 0 && !seen[j] && grid.get(j) == cell) {
								seen[j] = true;
								queue.add(n);
							}
						}
					}
				}
			}
			veins.add(vein);
		}
		return veins;
	}

	private static Leg bestLeg(Snapshot grid, Pos start, List<List<Pos>> veins) {
		int startIndex = grid.index(start.x(), start.y(), start.z());
		if (startIndex < 0) {
			return null;
		}
		// veinAt[i] = 1 + number of the vein that can be mined while standing at i.
		int[] veinAt = new int[grid.volume()];
		int largest = 0;
		for (int v = 0; v < veins.size(); v++) {
			List<Pos> vein = veins.get(v);
			largest = Math.max(largest, vein.size());
			for (Pos ore : vein) {
				if (touchesLava(grid, ore)) {
					continue;
				}
				for (Pos n : NEIGHBORS) {
					Pos side = ore.add(n.x(), n.y(), n.z());
					mark(grid, veinAt, side, v);
					mark(grid, veinAt, side.down(), v); // ore next to the head
				}
			}
		}

		int[] cost = new int[grid.volume()];
		int[] previous = new int[grid.volume()];
		Arrays.fill(cost, Integer.MAX_VALUE);
		cost[startIndex] = 0;
		previous[startIndex] = -1;
		PriorityQueue<long[]> queue = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
		queue.add(new long[] {0, startIndex});
		double bestScore = 0;
		int bestEnd = -1;
		int bestVein = -1;

		while (!queue.isEmpty()) {
			long[] head = queue.poll();
			int c = (int) head[0];
			int i = (int) head[1];
			if (c > cost[i]) {
				continue;
			}
			// No vein further away can beat the best one found.
			if ((double) largest / (c + SCORE_BIAS) <= bestScore) {
				break;
			}
			if (veinAt[i] > 0) {
				double score = (double) veins.get(veinAt[i] - 1).size() / (c + SCORE_BIAS);
				if (score > bestScore) {
					bestScore = score;
					bestEnd = i;
					bestVein = veinAt[i] - 1;
				}
			}
			Pos p = grid.position(i);
			for (int[] d : DIRS) {
				for (int dy = -1; dy <= 1; dy++) {
					Pos q = p.add(d[0], dy, d[1]);
					int step = stepCost(grid, p, q);
					if (step < 0) {
						continue;
					}
					int j = grid.index(q.x(), q.y(), q.z());
					if (j >= 0 && c + step < cost[j]) {
						cost[j] = c + step;
						previous[j] = i;
						queue.add(new long[] {c + step, j});
					}
				}
			}
		}
		if (bestEnd < 0) {
			return null;
		}
		List<Pos> path = new ArrayList<>();
		for (int i = bestEnd; i >= 0; i = previous[i]) {
			path.add(grid.position(i));
		}
		Collections.reverse(path);
		List<Pos> vein = veins.get(bestVein);
		return new Leg(path, vein, Cell.oreOf(grid.at(vein.get(0))));
	}

	private static void mark(Snapshot grid, int[] veinAt, Pos pos, int vein) {
		int i = grid.index(pos.x(), pos.y(), pos.z());
		if (i >= 0 && veinAt[i] == 0) {
			veinAt[i] = vein + 1;
		}
	}

	private static boolean touchesLava(BlockGrid grid, Pos pos) {
		for (Pos n : NEIGHBORS) {
			if (grid.at(pos.x() + n.x(), pos.y() + n.y(), pos.z() + n.z()) == Cell.LAVA) {
				return true;
			}
		}
		return false;
	}

	/** Cost of walking from p to the horizontally adjacent q (at most 1 up or down), or -1. */
	private static int stepCost(Snapshot grid, Pos p, Pos q) {
		// Outside the scanned cube nothing is known, so it cannot be stood on.
		if (grid.index(q.x(), q.y() - 1, q.z()) < 0) {
			return -1;
		}
		byte floor = grid.at(q.down());
		byte feet = grid.at(q);
		if (!Cell.supports(floor) && feet != Cell.WATER) {
			return -1;
		}
		int cost = 1;
		// Cells the player has to pass through; stairs need one more block of head room.
		Pos extra = q.y() > p.y() ? p.add(0, 2, 0) : q.y() < p.y() ? q.add(0, 2, 0) : null;
		for (Pos cell : new Pos[] {q, q.up(), extra}) {
			if (cell == null) {
				continue;
			}
			byte type = grid.at(cell);
			if (type == Cell.UNBREAKABLE || type == Cell.LAVA || touchesLava(grid, cell)) {
				return -1;
			}
			if (type == Cell.WATER) {
				cost += WATER_COST;
			} else if (type != Cell.AIR) {
				cost += MINE_COST;
			}
		}
		return cost;
	}
}
