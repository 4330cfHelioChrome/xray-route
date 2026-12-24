package io.github.heliochrome.xrayroute.core;

/** A cube of cells copied from the world, so planning can run off the game thread. */
public final class Snapshot implements BlockGrid {
	public final Pos center;
	public final int radius;
	public final int size;
	private final byte[] cells;

	public Snapshot(Pos center, int radius) {
		this.center = center;
		this.radius = radius;
		this.size = radius * 2 + 1;
		this.cells = new byte[size * size * size];
	}

	private Snapshot(Snapshot other) {
		this.center = other.center;
		this.radius = other.radius;
		this.size = other.size;
		this.cells = other.cells.clone();
	}

	public Snapshot copy() {
		return new Snapshot(this);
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

	public void set(Pos pos, byte cell) {
		int i = index(pos.x(), pos.y(), pos.z());
		if (i >= 0) {
			cells[i] = cell;
		}
	}
}
