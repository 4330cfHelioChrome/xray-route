package io.github.heliochrome.xrayroute.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Plans a walkable mining route through the goals marked in a snapshot. From the current position it repeatedly picks
 * the vein with the best "blocks per effort" ratio (Dijkstra over the block grid).
 *
 * <p>Works on cell indices and reuses its arrays, because a radius of 64 means two million cells.
 */
public final class RoutePlanner {
	/** Feet positions from the previous stop to this vein, and the vein's blocks. */
	public record Leg(List<Pos> path, List<Pos> vein, Goal goal) {
	}

	private static final int MINE_COST = 2;
	private static final int WATER_COST = 3;
	/** Extra cost of a level change, so ore on the same level is preferred over climbing. */
	private static final int UP_COST = 2;
	private static final int DOWN_COST = 1;
	/** How many steps back a route is checked for having mined the floor it now wants to use. */
	private static final int FLOOR_CHECK_STEPS = 32;
	/** Longer stacks of falling blocks are not counted further, which bounds the cost of a step. */
	private static final int MAX_FALLING = 6;
	private static final int BLOCKED = -1;
	/** Power of two above the highest step cost: 1 + 3 cells * MINE_COST * (1 + MAX_FALLING) + UP_COST = 45. */
	private static final int BUCKETS = 64;
	/** Added to the leg cost so that a single adjacent block does not always beat a big vein. */
	private static final int SCORE_BIAS = 4;
	/** Larger groups are split, so common blocks such as stone stay manageable. */
	private static final int MAX_VEIN = 128;

	private final Snapshot world;
	private final int size;
	/** Index distance to the block one up. */
	private final int up;
	/** Effort to empty each cell, or {@link #BLOCKED}. Cells become 0 once the route mines them. */
	private final byte[] effort;
	/** Whether a cell can be stood on; cleared once the route mines it. */
	private final boolean[] solid;
	private final int[] cost;
	private final int[] previous;
	private final int[] veinAt;
	private final IntQueue[] buckets = new IntQueue[BUCKETS];

	private RoutePlanner(Snapshot world) {
		this.world = world;
		size = world.size;
		up = size * size;
		int volume = world.volume();
		effort = new byte[volume];
		solid = new boolean[volume];
		cost = new int[volume];
		previous = new int[volume];
		veinAt = new int[volume];
		for (int i = 0; i < BUCKETS; i++) {
			buckets[i] = new IntQueue();
		}
		computeEffort();
	}

	public static List<Leg> plan(Snapshot world, Pos start, int maxVeins) {
		int from = world.index(start.x(), start.y(), start.z());
		List<int[]> veins = findVeins(world);
		if (from < 0 || veins.isEmpty()) {
			return List.of();
		}
		return new RoutePlanner(world).run(from, veins, maxVeins);
	}

	private List<Leg> run(int start, List<int[]> veins, int maxVeins) {
		List<Leg> legs = new ArrayList<>();
		int from = land(start); // the player may be jumping or flying
		while (legs.size() < maxVeins && !veins.isEmpty()) {
			int end = search(from, veins);
			if (end < 0) {
				break;
			}
			int[] vein = veins.remove(veinAt[end] - 1);
			List<Pos> path = new ArrayList<>();
			for (int i = end; i >= 0; i = previous[i]) {
				path.add(world.position(i));
				// Everything on the way is now mined, which makes later legs cheaper.
				mine(i);
				mine(i + up);
				if (previous[i] >= 0) {
					int height = heightChange(previous[i], i);
					if (height != 0) {
						mine((height > 0 ? previous[i] : i) + 2 * up); // head room for the stair
					}
				}
			}
			Collections.reverse(path);
			List<Pos> blocks = new ArrayList<>();
			for (int i : vein) {
				blocks.add(world.position(i));
				mine(i);
			}
			legs.add(new Leg(path, blocks, world.goal(vein[0])));
			// Mining the vein may have removed the floor: continue from where the player lands.
			from = land(end);
		}
		return legs;
	}

	/** Where someone at this position ends up after falling. */
	private int land(int i) {
		while (i - up >= 0 && !solid[i - up] && effort[i - up] == 0) {
			i -= up;
		}
		return i;
	}

	/** -1, 0 or 1 for a step from i to its horizontal neighbour j. */
	private int heightChange(int i, int j) {
		return Integer.compare(j / up, i / up);
	}

	/**
	 * Whether walking to i already mined the block below j. Without this check a route would climb
	 * back and forth between two columns, standing on blocks it removed for head room.
	 */
	private boolean minedFloor(int i, int j) {
		int next = j;
		for (int n = 0; n < FLOOR_CHECK_STEPS && i >= 0; n++) {
			int above = j - i;
			if (above > 0 && above % up == 0) {
				int height = above / up;
				boolean stair = heightChange(i, next) > 0 || (previous[i] >= 0 && heightChange(previous[i], i) < 0);
				if (height <= (stair ? 3 : 2)) {
					return true;
				}
			}
			next = i;
			i = previous[i];
		}
		return false;
	}

	/** Groups touching (including diagonally) blocks with the same goal. */
	private static List<int[]> findVeins(Snapshot grid) {
		List<int[]> veins = new ArrayList<>();
		boolean[] seen = new boolean[grid.volume()];
		for (int start = 0; start < grid.volume(); start++) {
			Goal goal = grid.goal(start);
			if (goal == null || seen[start]) {
				continue;
			}
			seen[start] = true;
			List<Integer> vein = new ArrayList<>();
			ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(start));
			vein.add(start);
			while (!queue.isEmpty()) {
				int i = queue.poll();
				Pos p = grid.position(i);
				for (int dx = -1; dx <= 1; dx++) {
					for (int dy = -1; dy <= 1; dy++) {
						for (int dz = -1; dz <= 1; dz++) {
							int j = grid.index(p.x() + dx, p.y() + dy, p.z() + dz);
							if (j >= 0 && !seen[j] && vein.size() < MAX_VEIN && grid.goal(j) == goal) {
								seen[j] = true;
								vein.add(j);
								queue.add(j);
							}
						}
					}
				}
			}
			veins.add(vein.stream().mapToInt(Integer::intValue).toArray());
		}
		return veins;
	}

	private void computeEffort() {
		// From the top down, so the stack of falling blocks above each cell is known.
		int[] falling = new int[up];
		for (int i = world.volume() - 1; i >= 0; i--) {
			byte cell = world.get(i);
			int column = i % up;
			solid[i] = Cell.supports(cell);
			// The outermost layer is off limits: what lies behind it is unknown.
			if (onBorder(i) || cell == Cell.UNBREAKABLE || cell == Cell.LAVA || touchesLava(i)) {
				effort[i] = BLOCKED;
			} else if (cell == Cell.AIR) {
				effort[i] = 0;
			} else if (cell == Cell.WATER) {
				effort[i] = WATER_COST;
			} else {
				effort[i] = (byte) (MINE_COST * (1 + falling[column]));
			}
			falling[column] = cell == Cell.FALLING ? Math.min(falling[column] + 1, MAX_FALLING) : 0;
		}
	}

	private boolean onBorder(int i) {
		int x = i % size;
		int z = i / size % size;
		int y = i / up;
		return x == 0 || y == 0 || z == 0 || x == size - 1 || y == size - 1 || z == size - 1;
	}

	private boolean touchesLava(int i) {
		return world.get(i + 1) == Cell.LAVA || world.get(i - 1) == Cell.LAVA
				|| world.get(i + size) == Cell.LAVA || world.get(i - size) == Cell.LAVA
				|| world.get(i + up) == Cell.LAVA || world.get(i - up) == Cell.LAVA;
	}

	private void mine(int i) {
		if (effort[i] > 0 && world.get(i) != Cell.WATER) {
			effort[i] = 0;
			solid[i] = false;
		}
	}

	/** Returns where to stand for the best vein, with {@code previous} leading back, or -1. */
	private int search(int start, List<int[]> veins) {
		int largest = markVeins(veins);
		Arrays.fill(cost, Integer.MAX_VALUE);
		for (IntQueue bucket : buckets) {
			bucket.clear();
		}
		cost[start] = 0;
		previous[start] = -1;
		buckets[0].add(start);
		int queued = 1;
		double bestScore = 0;
		int best = -1;
		int[] directions = {1, -1, size, -size};

		// Step costs are small integers, so buckets of equal cost replace a priority queue.
		// Stop once no vein further away can beat the best one found.
		for (int c = 0; queued > 0 && (double) largest / (c + SCORE_BIAS) > bestScore; c++) {
			IntQueue bucket = buckets[c % BUCKETS];
			for (int n = 0; n < bucket.length; n++) {
				int i = bucket.items[n];
				queued--;
				if (cost[i] != c) {
					continue; // reached more cheaply in the meantime
				}
				if (veinAt[i] > 0) {
					double score = (double) veins.get(veinAt[i] - 1).length / (c + SCORE_BIAS);
					if (score > bestScore) {
						bestScore = score;
						best = i;
					}
				}
				for (int direction : directions) {
					for (int dy = -up; dy <= up; dy += up) {
						int j = i + direction + dy;
						int step = stepCost(i, j, dy);
						if (step > 0 && c + step < cost[j] && !minedFloor(i, j)) {
							cost[j] = c + step;
							previous[j] = i;
							buckets[(c + step) % BUCKETS].add(j);
							queued++;
						}
					}
				}
			}
			bucket.clear();
		}
		return best;
	}

	/** Fills {@code veinAt} with 1 + the vein in reach of each standing position; returns the largest size. */
	private int markVeins(List<int[]> veins) {
		Arrays.fill(veinAt, 0);
		int largest = 0;
		for (int v = 0; v < veins.size(); v++) {
			largest = Math.max(largest, veins.get(v).length);
			for (int ore : veins.get(v)) {
				if (onBorder(ore) || (effort[ore] == BLOCKED && world.get(ore) != Cell.UNBREAKABLE)) {
					continue; // at the edge of the scan or next to lava
				}
				for (int side : new int[] {1, -1, size, -size, up, -up}) {
					mark(ore + side, v);
					mark(ore + side - up, v); // ore next to the head
				}
			}
		}
		return largest;
	}

	private void mark(int i, int vein) {
		if (i >= 0 && veinAt[i] == 0) {
			veinAt[i] = vein + 1;
		}
	}

	/** Cost of walking from i to the horizontally adjacent j (dy blocks up or down), or -1. */
	private int stepCost(int i, int j, int dy) {
		// Border cells are blocked, so once j is known to be free its neighbours are inside the cube.
		if (j < 0 || j >= effort.length || effort[j] == BLOCKED || effort[j + up] == BLOCKED) {
			return -1;
		}
		if (!solid[j - up] && world.get(j) != Cell.WATER) {
			return -1;
		}
		int total = 1 + effort[j] + effort[j + up];
		if (dy != 0) {
			// Stairs need one more block of head room.
			int extra = effort[(dy > 0 ? i : j) + 2 * up];
			if (extra == BLOCKED) {
				return -1;
			}
			total += extra + (dy > 0 ? UP_COST : DOWN_COST);
		}
		return total;
	}

	private static final class IntQueue {
		private int[] items = new int[256];
		private int length;

		void add(int value) {
			if (length == items.length) {
				items = Arrays.copyOf(items, length * 2);
			}
			items[length++] = value;
		}

		void clear() {
			length = 0;
		}
	}
}
