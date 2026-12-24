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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Copies the area around the player a slice per tick, so large radii do not freeze the game. */
final class Scanner {
	record Found(Pos pos, OreType ore) {
	}

	record Target(Pos pos, Block block) {
	}

	record Result(Snapshot snapshot, List<Found> ores, List<Target> blocks) {
	}

	private static final int CELLS_PER_TICK = 100_000;
	private static final int MAX_HIGHLIGHTS = 512;

	private Snapshot pending;
	private int cursor;
	private Set<Block> wantedBlocks = Set.of();
	private List<Target> targets = new ArrayList<>();

	void reset() {
		pending = null;
		cursor = 0;
	}

	boolean isRunning() {
		return pending != null;
	}

	void start(Pos center, int radius, Set<Block> blocks) {
		wantedBlocks = blocks;
		targets = new ArrayList<>();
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
			BlockState state = live.state(p.x(), p.y(), p.z());
			if (state == null) {
				pending.set(p, Cell.UNBREAKABLE);
				continue;
			}
			pending.set(p, io.github.heliochrome.xrayroute.Blocks.classify(level, state));
			if (wantedBlocks.contains(state.getBlock())) {
				targets.add(new Target(p, state.getBlock()));
			}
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
		targets.sort(Comparator.comparingLong(t -> distanceSquared(t.pos(), done.center)));
		return new Result(done, nearest(ores), nearest(targets));
	}

	private static <T> List<T> nearest(List<T> sorted) {
		return sorted.size() > MAX_HIGHLIGHTS ? new ArrayList<>(sorted.subList(0, MAX_HIGHLIGHTS)) : sorted;
	}

	private static long distanceSquared(Pos a, Pos b) {
		long dx = a.x() - b.x();
		long dy = a.y() - b.y();
		long dz = a.z() - b.z();
		return dx * dx + dy * dy + dz * dz;
	}
}
