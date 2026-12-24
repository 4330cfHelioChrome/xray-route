package io.github.heliochrome.xrayroute;

import io.github.heliochrome.xrayroute.core.Cell;
import io.github.heliochrome.xrayroute.core.OreType;
import io.github.heliochrome.xrayroute.core.Pos;
import io.github.heliochrome.xrayroute.core.Snapshot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;

/** Copies the area around the player a slice per tick, so large radii do not freeze the game. */
final class Scanner {
	record Found(Pos pos, OreType ore) {
	}

	record Result(Snapshot snapshot, List<Found> ores) {
	}

	private static final int CELLS_PER_TICK = 100_000;
	private static final int MAX_HIGHLIGHTS = 512;

	private Snapshot pending;
	private int cursor;

	void reset() {
		pending = null;
		cursor = 0;
	}

	boolean isRunning() {
		return pending != null;
	}

	void start(Pos center, int radius) {
		pending = new Snapshot(center, radius);
		cursor = 0;
	}

	/** Returns the result on the tick the scan finishes, otherwise null. */
	Result tick(ClientLevel level, Set<OreType> wanted) {
		if (pending == null) {
			return null;
		}
		LiveGrid live = new LiveGrid(level);
		int end = Math.min(cursor + CELLS_PER_TICK, pending.volume());
		for (; cursor < end; cursor++) {
			Pos p = pending.position(cursor);
			pending.set(p, live.at(p));
		}
		if (cursor < pending.volume()) {
			return null;
		}
		Snapshot done = pending;
		pending = null;
		List<Found> ores = new ArrayList<>();
		for (int i = 0; i < done.volume(); i++) {
			byte cell = done.get(i);
			if (Cell.isOre(cell) && wanted.contains(Cell.oreOf(cell))) {
				ores.add(new Found(done.position(i), Cell.oreOf(cell)));
			}
		}
		ores.sort(Comparator.comparingLong(f -> distanceSquared(f.pos(), done.center)));
		if (ores.size() > MAX_HIGHLIGHTS) {
			ores = new ArrayList<>(ores.subList(0, MAX_HIGHLIGHTS));
		}
		return new Result(done, ores);
	}

	private static long distanceSquared(Pos a, Pos b) {
		long dx = a.x() - b.x();
		long dy = a.y() - b.y();
		long dz = a.z() - b.z();
		return dx * dx + dy * dy + dz * dz;
	}
}
