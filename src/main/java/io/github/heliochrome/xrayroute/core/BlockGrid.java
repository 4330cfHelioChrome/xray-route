package io.github.heliochrome.xrayroute.core;

/** Read access to block categories, see {@link Cell}. */
public interface BlockGrid {
	byte at(int x, int y, int z);

	default byte at(Pos pos) {
		return at(pos.x(), pos.y(), pos.z());
	}
}
