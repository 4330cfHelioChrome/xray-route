package io.github.heliochrome.xrayroute.core;

public record Pos(int x, int y, int z) {
	public Pos add(int dx, int dy, int dz) {
		return new Pos(x + dx, y + dy, z + dz);
	}

	public Pos up() {
		return add(0, 1, 0);
	}

	public Pos down() {
		return add(0, -1, 0);
	}
}
