package io.github.heliochrome.xrayroute.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A cube of cells copied from the world, so planning can run off the game thread. */
public final class Snapshot implements BlockGrid {
	public final Pos center;
	public final int radius;
	public final int size;
	private final byte[] cells;
	/** 1 + index into {@code goals} for each cell, 0 for no goal; created with the first goal. */
	private short[] goalAt;
	private final List<Goal> goals = new ArrayList<>();
	private final Map<Goal, Short> goalIds = new HashMap<>();

	public Snapshot(Pos center, int radius) {
		this.center = center;
		this.radius = radius;
		this.size = radius * 2 + 1;
		this.cells = new byte[size * size * size];
	}

	public int volume() {
		return cells.length;
	}

	/** Index of a world position, or -1 when it is outside the cube. */
	public int index(int x, int y, int z) {
		int lx = x - center.x() + radius;
		int ly = y - center.y() + radius;
		int lz = z - center.z() + radius;
		if (lx < 0 || ly < 0 || lz < 0 || lx >= size || ly >= size || lz >= size) {
			return -1;
		}
		return (ly * size + lz) * size + lx;
	}

	public Pos position(int index) {
		int lx = index % size;
		int lz = index / size % size;
		int ly = index / size / size;
		return center.add(lx - radius, ly - radius, lz - radius);
	}

	@Override
	public byte at(int x, int y, int z) {
		int i = index(x, y, z);
		return i < 0 ? Cell.UNBREAKABLE : cells[i];
	}

	public byte get(int index) {
		return cells[index];
	}

	/** What a route may lead to at this cell, or null. */
	public Goal goal(int index) {
		return goalAt == null || goalAt[index] == 0 ? null : goals.get(goalAt[index] - 1);
	}

	public void setGoal(int index, Goal goal) {
		if (goalAt == null) {
			goalAt = new short[cells.length];
		}
		goalAt[index] = goalIds.computeIfAbsent(goal, g -> {
			goals.add(g);
			return (short) goals.size();
		});
	}

	public void clearGoal(Pos pos) {
		int i = index(pos.x(), pos.y(), pos.z());
		if (goalAt != null && i >= 0) {
			goalAt[i] = 0;
		}
	}

	public void set(int index, byte cell) {
		cells[index] = cell;
	}

	public void set(Pos pos, byte cell) {
		int i = index(pos.x(), pos.y(), pos.z());
		if (i >= 0) {
			cells[i] = cell;
		}
	}
}
