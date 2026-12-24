package io.github.heliochrome.xrayroute.core;

final class TestWorld {
	static final Pos ORIGIN = new Pos(0, 0, 0);

	/** A cube of solid stone with a 2-high air pocket for the player at the origin. */
	static Snapshot stone() {
		Snapshot s = new Snapshot(ORIGIN, 8);
		fill(s, -8, -8, -8, 8, 8, 8, Cell.SOLID);
		fill(s, 0, 0, 0, 0, 1, 0, Cell.AIR);
		return s;
	}

	static void fill(Snapshot s, int x1, int y1, int z1, int x2, int y2, int z2, byte cell) {
		for (int x = x1; x <= x2; x++) {
			for (int y = y1; y <= y2; y++) {
				for (int z = z1; z <= z2; z++) {
					s.set(new Pos(x, y, z), cell);
				}
			}
		}
	}
}
